package com.loomline.equipment.domain

import java.time.Instant
import java.util.UUID

enum class EquipmentType {
    LOOM,
    SEWING,
    CUTTING,
    FINISHING,
    OTHER,
}

enum class EquipmentStatus {
    ACTIVE,
    INACTIVE,
}

data class Equipment(
    val id: UUID,
    val referenceCode: String,
    val label: String,
    val type: EquipmentType,
    val status: EquipmentStatus,
    val locationNote: String?,
    val createdAt: Instant,
)

data class EquipmentSummary(
    val equipment: Equipment,
)

data class EquipmentInput(
    val referenceCode: String?,
    val label: String?,
    val type: String?,
    val status: String?,
    val locationNote: String?,
)

sealed interface EquipmentWriteResult {
    data class Saved(val equipment: Equipment) : EquipmentWriteResult

    data class Invalid(val fieldErrors: Map<String, String>) : EquipmentWriteResult

    data object Duplicate : EquipmentWriteResult
}

sealed interface EquipmentListResult {
    data class Found(val equipment: List<EquipmentSummary>) : EquipmentListResult

    data class Invalid(val fieldErrors: Map<String, String>) : EquipmentListResult
}

interface EquipmentStore {
    /** Atomically inserts equipment, returning false if its case-insensitive reference code already exists. */
    fun createEquipment(equipment: Equipment): Boolean

    fun listEquipment(type: EquipmentType?, status: EquipmentStatus?, query: String?): List<EquipmentSummary>

    fun findEquipmentByReferenceCode(referenceCode: String): Equipment?

    fun listEquipmentRaw(): List<EquipmentSummary>

    fun deactivateEquipment(referenceCode: String): Equipment?

    fun reactivateEquipment(referenceCode: String): Equipment?
}

/** Framework-free equipment rules; transactions and persistence are supplied by the adapter. */
class EquipmentInventory(
    private val store: EquipmentStore,
    private val newId: () -> UUID,
    private val now: () -> Instant,
) {
    fun createEquipment(input: EquipmentInput): EquipmentWriteResult {
        val errors = linkedMapOf<String, String>()

        val referenceCode = input.referenceCode?.trim().orEmpty()
        if (referenceCode.isEmpty()) errors["referenceCode"] = "Reference code is required."
        if (referenceCode.length > MAX_REFERENCE_CODE_LENGTH) {
            errors["referenceCode"] = "Reference code must be at most $MAX_REFERENCE_CODE_LENGTH characters."
        }

        val label = input.label?.trim().orEmpty()
        if (label.isEmpty()) errors["label"] = "Label is required."

        val type = input.type?.trim()?.uppercase(java.util.Locale.ROOT)?.let { value ->
            EquipmentType.entries.firstOrNull { it.name == value }
        }
        if (type == null) errors["type"] = "Type must be LOOM, SEWING, CUTTING, FINISHING, or OTHER."

        val status = input.status?.trim()?.uppercase(java.util.Locale.ROOT)?.let { value ->
            EquipmentStatus.entries.firstOrNull { it.name == value }
        }
        if (status == null) errors["status"] = "Status must be ACTIVE or INACTIVE."

        val locationNote = input.locationNote?.trim()?.takeIf { it.isNotEmpty() }
        if (errors.isNotEmpty()) return EquipmentWriteResult.Invalid(errors)

        val equipment = Equipment(
            id = newId(),
            referenceCode = referenceCode,
            label = label,
            type = requireNotNull(type),
            status = requireNotNull(status),
            locationNote = locationNote,
            createdAt = now(),
        )
        return if (store.createEquipment(equipment)) {
            EquipmentWriteResult.Saved(equipment)
        } else {
            EquipmentWriteResult.Duplicate
        }
    }

    fun listEquipment(
        type: String?,
        status: String?,
        query: String?,
    ): EquipmentListResult {
        val cleanType = type?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(java.util.Locale.ROOT)
        val parsedType = cleanType?.let { value ->
            EquipmentType.entries.firstOrNull { it.name == value }
        }
        if (cleanType != null && parsedType == null) {
            return EquipmentListResult.Invalid(mapOf("type" to "Unknown equipment type."))
        }
        val cleanStatus = status?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(java.util.Locale.ROOT)
        val parsedStatus = cleanStatus?.let { value ->
            EquipmentStatus.entries.firstOrNull { it.name == value }
        }
        if (cleanStatus != null && parsedStatus == null) {
            return EquipmentListResult.Invalid(mapOf("status" to "Status must be ACTIVE or INACTIVE."))
        }
        return EquipmentListResult.Found(
            store.listEquipment(parsedType, parsedStatus, query?.trim()?.takeIf { it.isNotEmpty() }),
        )
    }

    fun listEquipmentRaw(
        type: String?,
        status: String?,
        query: String?,
    ): List<EquipmentSummary> {
        val parsedType = type?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(java.util.Locale.ROOT)
            ?.let { value ->
                EquipmentType.entries.firstOrNull { it.name == value }
            }
        val parsedStatus = status?.trim()?.takeIf { it.isNotEmpty() }?.uppercase(java.util.Locale.ROOT)
            ?.let { value ->
                EquipmentStatus.entries.firstOrNull { it.name == value }
            }
        return store.listEquipment(parsedType, parsedStatus, query?.trim()?.takeIf { it.isNotEmpty() })
    }

    fun listEquipmentRaw(): List<EquipmentSummary> =
        listEquipmentRaw(null, null, null)

    fun deactivateEquipment(referenceCode: String): Equipment? =
        store.findEquipmentByReferenceCode(referenceCode)?.let { equipment ->
            if (equipment.status != EquipmentStatus.INACTIVE) {
                store.deactivateEquipment(referenceCode)
                equipment.copy(status = EquipmentStatus.INACTIVE)
            } else {
                equipment
            }
        }

    fun reactivateEquipment(referenceCode: String): Equipment? =
        store.findEquipmentByReferenceCode(referenceCode)?.let { equipment ->
            if (equipment.status != EquipmentStatus.ACTIVE) {
                store.reactivateEquipment(referenceCode)
                equipment.copy(status = EquipmentStatus.ACTIVE)
            } else {
                equipment
            }
        }

    private companion object {
        const val MAX_REFERENCE_CODE_LENGTH = 64
    }
}
