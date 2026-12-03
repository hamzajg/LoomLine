package com.loomline.stock.domain

import java.math.BigDecimal
import java.time.Instant
import java.util.Locale
import java.util.UUID

enum class MaterialKind {
    THREAD,
    SUPPLY,
    FABRIC,
}

enum class MovementType {
    RECEIPT,
    ISSUE,
    ADJUSTMENT,
}

data class Material(
    val id: UUID,
    val code: String,
    val label: String,
    val kind: MaterialKind,
    val unit: String,
    val supplierRef: String?,
    val active: Boolean,
    val createdAt: Instant,
)

data class MaterialSummary(
    val material: Material,
    val hasMovements: Boolean,
)

data class StockMovement(
    val id: UUID,
    val materialId: UUID,
    val materialCode: String,
    val locationCode: String,
    val type: MovementType,
    val quantity: BigDecimal,
    val reason: String?,
    val actorId: String,
    val idempotencyKey: String,
    val createdAt: Instant,
)

data class StockLevel(
    val materialId: UUID,
    val materialCode: String,
    val materialLabel: String,
    val locationCode: String,
    val unit: String,
    val quantity: BigDecimal,
)

data class MovementPagePosition(
    val createdAt: Instant,
    val id: UUID,
)

data class MaterialInput(
    val code: String?,
    val label: String?,
    val kind: String?,
    val unit: String?,
    val supplierRef: String?,
)

data class MovementInput(
    val materialCode: String?,
    val locationCode: String?,
    val type: String?,
    val quantity: BigDecimal?,
    val reason: String?,
)

sealed interface MaterialWriteResult {
    data class Saved(val material: Material) : MaterialWriteResult

    data class Invalid(val fieldErrors: Map<String, String>) : MaterialWriteResult

    data object Duplicate : MaterialWriteResult
}

sealed interface MaterialListResult {
    data class Found(val materials: List<MaterialSummary>) : MaterialListResult

    data class Invalid(val fieldErrors: Map<String, String>) : MaterialListResult
}

sealed interface MaterialDeactivateResult {
    data class Deactivated(val summary: MaterialSummary) : MaterialDeactivateResult

    data object NotFound : MaterialDeactivateResult
}

sealed interface MaterialDeleteResult {
    data object Deleted : MaterialDeleteResult

    data object NotFound : MaterialDeleteResult

    data object HasMovements : MaterialDeleteResult
}

sealed interface MovementWriteResult {
    data class Saved(val movement: StockMovement, val replayed: Boolean) : MovementWriteResult

    data class Invalid(val fieldErrors: Map<String, String>) : MovementWriteResult

    data object IdempotencyKeyReused : MovementWriteResult

    data object InactiveMaterial : MovementWriteResult

    data object InsufficientStock : MovementWriteResult
}

interface StockStore {
    /** Atomically inserts a material, returning false if its case-insensitive code already exists. */
    fun createMaterial(material: Material): Boolean

    fun listMaterials(kind: MaterialKind?, query: String?): List<MaterialSummary>

    fun findMaterialByCode(code: String): Material?

    fun hasMovements(materialId: UUID): Boolean

    fun deactivateMaterial(id: UUID): Material?

    fun deleteMaterial(id: UUID): Boolean

    fun locationIsActive(code: String): Boolean

    /** Serializes requests with the same actor/key until the surrounding transaction ends. */
    fun lockIdempotencyRequest(actorId: String, key: String)

    fun findMovement(actorId: String, key: String): StockMovement?

    /** Locks the material row and returns its current state. */
    fun lockMaterial(id: UUID): Material?

    /** Locks and reads the material row by code, returning null if it no longer exists. */
    fun lockMaterialByCode(code: String): Material?

    fun balance(materialId: UUID, locationCode: String): BigDecimal

    fun saveMovement(movement: StockMovement): StockMovement

    fun listMovements(
        materialCode: String?,
        before: MovementPagePosition?,
        limit: Int,
    ): List<StockMovement>

    fun levels(materialCode: String?): List<StockLevel>
}

/** Framework-free inventory rules; transactions and persistence are supplied by the adapter. */
class StockInventory(
    private val store: StockStore,
    private val newId: () -> UUID,
    private val now: () -> Instant,
) {
    fun createMaterial(input: MaterialInput): MaterialWriteResult {
        val errors = linkedMapOf<String, String>()

        val code = input.code?.trim().orEmpty()
        if (code.isEmpty()) errors["code"] = "Code is required."
        if (code.length > MAX_CODE_LENGTH) errors["code"] = "Code must be at most $MAX_CODE_LENGTH characters."

        val label = input.label?.trim().orEmpty()
        if (label.isEmpty()) errors["label"] = "Label is required."

        val kind = input.kind?.trim()?.uppercase(Locale.ROOT)?.let { value ->
            MaterialKind.entries.firstOrNull { it.name == value }
        }
        if (kind == null) errors["kind"] = "Kind must be THREAD, SUPPLY, or FABRIC."

        val unit = input.unit?.trim().orEmpty()
        if (unit.isEmpty()) errors["unit"] = "Unit is required."

        val supplierRef = input.supplierRef?.trim()?.takeIf { it.isNotEmpty() }
        if (errors.isNotEmpty()) return MaterialWriteResult.Invalid(errors)

        val material = Material(
            id = newId(),
            code = code,
            label = label,
            kind = requireNotNull(kind),
            unit = unit,
            supplierRef = supplierRef,
            active = true,
            createdAt = now(),
        )
        return if (store.createMaterial(material)) {
            MaterialWriteResult.Saved(material)
        } else {
            MaterialWriteResult.Duplicate
        }
    }

    fun listMaterials(kind: String?, query: String?): MaterialListResult {
        val cleanKind = kind?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(Locale.ROOT)
        val parsedKind = cleanKind?.let { value ->
            MaterialKind.entries.firstOrNull { it.name == value }
        }
        if (cleanKind != null && parsedKind == null) {
            return MaterialListResult.Invalid(mapOf("kind" to "Unknown material kind."))
        }
        return MaterialListResult.Found(
            store.listMaterials(parsedKind, query?.trim()?.takeIf { it.isNotEmpty() }),
        )
    }

    fun deactivateMaterial(id: UUID): MaterialDeactivateResult {
        val current = store.lockMaterial(id) ?: return MaterialDeactivateResult.NotFound
        val material = if (current.active) {
            store.deactivateMaterial(id) ?: return MaterialDeactivateResult.NotFound
        } else {
            current
        }
        return MaterialDeactivateResult.Deactivated(
            MaterialSummary(material, store.hasMovements(id)),
        )
    }

    fun deleteMaterial(id: UUID): MaterialDeleteResult {
        if (store.lockMaterial(id) == null) return MaterialDeleteResult.NotFound
        if (store.hasMovements(id)) return MaterialDeleteResult.HasMovements
        return if (store.deleteMaterial(id)) {
            MaterialDeleteResult.Deleted
        } else {
            MaterialDeleteResult.NotFound
        }
    }

    fun postMovement(
        actorId: String,
        idempotencyKey: String?,
        input: MovementInput,
    ): MovementWriteResult {
        val actor = actorId.trim()
        val key = idempotencyKey?.trim().orEmpty()
        val errors = linkedMapOf<String, String>()

        if (actor.isEmpty()) errors["actor"] = "Authenticated actor is required."
        if (key.isEmpty()) errors["idempotencyKey"] = "Idempotency-Key is required."
        if (key.length > MAX_IDEMPOTENCY_KEY_LENGTH) {
            errors["idempotencyKey"] = "Idempotency-Key must be at most $MAX_IDEMPOTENCY_KEY_LENGTH characters."
        }
        if (errors.isNotEmpty()) return MovementWriteResult.Invalid(errors)

        store.lockIdempotencyRequest(actor, key)

        val materialCode = input.materialCode?.trim().orEmpty()
        val locationCode = input.locationCode?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val type = input.type?.trim()?.uppercase(Locale.ROOT)?.let { value ->
            MovementType.entries.firstOrNull { it.name == value }
        }
        val quantity = input.quantity?.stripTrailingZeros()
        val reason = input.reason?.trim()?.takeIf { it.isNotEmpty() }
        val prior = store.findMovement(actor, key)

        if (prior != null) {
            val material = materialCode.takeIf { it.isNotEmpty() }?.let(store::findMaterialByCode)
            val isSameRequest = material?.id == prior.materialId &&
                locationCode == prior.locationCode &&
                type == prior.type &&
                quantity != null && quantity.compareTo(prior.quantity) == 0 &&
                reason == prior.reason
            return if (isSameRequest) {
                MovementWriteResult.Saved(prior, replayed = true)
            } else {
                MovementWriteResult.IdempotencyKeyReused
            }
        }

        if (materialCode.isEmpty()) errors["materialCode"] = "Material code is required."
        if (locationCode.isEmpty()) errors["locationCode"] = "Location code is required."
        if (type == null) errors["type"] = "Movement type must be RECEIPT, ISSUE, or ADJUSTMENT."
        if (quantity == null) {
            errors["quantity"] = "Quantity is required."
        } else {
            if (quantity.scale() > MAX_QUANTITY_SCALE) {
                errors["quantity"] = "Quantity supports at most $MAX_QUANTITY_SCALE decimal places."
            } else if (quantity.precision() - quantity.scale() > MAX_INTEGER_DIGITS) {
                errors["quantity"] = "Quantity is too large."
            }
            if (type == MovementType.RECEIPT || type == MovementType.ISSUE) {
                if (quantity.signum() <= 0) errors["quantity"] = "Quantity must be greater than zero."
            } else if (type == MovementType.ADJUSTMENT && quantity.signum() == 0) {
                errors["quantity"] = "Adjustment quantity must not be zero."
            }
        }
        if (type == MovementType.ADJUSTMENT && reason == null) {
            errors["reason"] = "A reason is required for adjustments."
        }

        val material = materialCode.takeIf { it.isNotEmpty() }?.let(store::findMaterialByCode)
        if (materialCode.isNotEmpty() && material == null) errors["materialCode"] = "Unknown material."
        val locationActive = locationCode.isNotEmpty() && store.locationIsActive(locationCode)
        if (locationCode.isNotEmpty() && !locationActive) errors["locationCode"] = "Unknown or inactive location."
        if (material != null && quantity != null && material.unit.equals("pcs", ignoreCase = true) &&
            quantity.scale() > 0
        ) {
            errors["quantity"] = "Whole-number quantities are required for pcs."
        }

        if (errors.isNotEmpty()) return MovementWriteResult.Invalid(errors)

        val requestedQuantity = requireNotNull(quantity)
        val currentMaterial = store.lockMaterialByCode(materialCode)
            ?: return MovementWriteResult.Invalid(mapOf("materialCode" to "Unknown material."))
        if (currentMaterial.unit.equals("pcs", ignoreCase = true) && requestedQuantity.scale() > 0) {
            return MovementWriteResult.Invalid(mapOf("quantity" to "Whole-number quantities are required for pcs."))
        }
        if (!currentMaterial.active) return MovementWriteResult.InactiveMaterial

        val normalizedQuantity = requestedQuantity.setScale(MAX_QUANTITY_SCALE)
        val movementType = requireNotNull(type)
        val delta = when (movementType) {
            MovementType.RECEIPT -> normalizedQuantity
            MovementType.ISSUE -> normalizedQuantity.negate()
            MovementType.ADJUSTMENT -> normalizedQuantity
        }
        if ((movementType == MovementType.ISSUE ||
                movementType == MovementType.ADJUSTMENT && normalizedQuantity.signum() < 0
            ) &&
            store.balance(currentMaterial.id, locationCode).add(delta).signum() < 0
        ) {
            return MovementWriteResult.InsufficientStock
        }

        val movement = StockMovement(
            id = newId(),
            materialId = currentMaterial.id,
            materialCode = currentMaterial.code,
            locationCode = locationCode,
            type = movementType,
            quantity = normalizedQuantity,
            reason = reason,
            actorId = actor,
            idempotencyKey = key,
            createdAt = now(),
        )
        return MovementWriteResult.Saved(store.saveMovement(movement), replayed = false)
    }

    fun movements(
        materialCode: String?,
        before: MovementPagePosition?,
        limit: Int,
    ): List<StockMovement> =
        store.listMovements(materialCode?.trim()?.takeIf { it.isNotEmpty() }, before, limit)

    fun levels(materialCode: String?): List<StockLevel> =
        store.levels(materialCode?.trim()?.takeIf { it.isNotEmpty() })

    private companion object {
        const val MAX_CODE_LENGTH = 128
        const val MAX_IDEMPOTENCY_KEY_LENGTH = 255
        const val MAX_QUANTITY_SCALE = 3
        const val MAX_INTEGER_DIGITS = 35
    }
}
