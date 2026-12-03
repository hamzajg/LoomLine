package com.loomline.stock.adapter.persistence

import com.loomline.stock.domain.Material
import com.loomline.stock.domain.MaterialKind
import com.loomline.stock.domain.MaterialSummary
import com.loomline.stock.domain.MovementPagePosition
import com.loomline.stock.domain.StockLevel
import com.loomline.stock.domain.StockMovement
import com.loomline.stock.domain.StockStore
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import jakarta.persistence.EntityManager
import jakarta.persistence.LockModeType
import java.math.BigDecimal
import java.sql.Timestamp
import java.time.Instant
import java.time.OffsetDateTime
import java.util.UUID

@ApplicationScoped
class StockStoreAdapter : StockStore {

    @Inject
    lateinit var entityManager: EntityManager

    override fun createMaterial(material: Material): Boolean =
        entityManager.createNativeQuery(
            """
            insert into material (id, code, label, kind, unit, supplier_ref, active, created_at)
            values (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8)
            on conflict (lower(code)) do nothing
            """.trimIndent(),
        )
            .setParameter(1, material.id)
            .setParameter(2, material.code)
            .setParameter(3, material.label)
            .setParameter(4, material.kind.name)
            .setParameter(5, material.unit)
            .setParameter(6, material.supplierRef)
            .setParameter(7, material.active)
            .setParameter(8, material.createdAt)
            .executeUpdate() == 1

    override fun listMaterials(kind: MaterialKind?, query: String?): List<MaterialSummary> {
        val search = query?.lowercase()?.let { "%$it%" }
        val rows = when {
            kind != null && search != null ->
                MaterialEntity.list(
                    "kind = ?1 and (lower(code) like ?2 or lower(label) like ?2 or lower(supplierRef) like ?2) order by lower(code)",
                    kind.name,
                    search,
                )
            kind != null ->
                MaterialEntity.list("kind = ?1 order by lower(code)", kind.name)
            search != null ->
                MaterialEntity.list(
                    "lower(code) like ?1 or lower(label) like ?1 or lower(supplierRef) like ?1 order by lower(code)",
                    search,
                )
            else -> MaterialEntity.list("order by lower(code)")
        }
        if (rows.isEmpty()) return emptyList()
        val materialIds = rows.map { it.id }
        val materialIdsWithMovements = entityManager.createQuery(
            """
            select distinct movement.materialId
            from StockMovementEntity movement
            where movement.materialId in :materialIds
            """.trimIndent(),
            UUID::class.java,
        )
            .setParameter("materialIds", materialIds)
            .resultList
            .toSet()
        return rows.map { material ->
            MaterialSummary(
                material = material.toDomain(),
                hasMovements = material.id in materialIdsWithMovements,
            )
        }
    }

    override fun findMaterialByCode(code: String): Material? =
        MaterialEntity.find("lower(code) = ?1", code.lowercase())
            .firstResult()?.toDomain()

    override fun hasMovements(materialId: UUID): Boolean =
        StockMovementEntity.count("materialId", materialId) > 0

    override fun lockMaterial(id: UUID): Material? =
        entityManager.find(MaterialEntity::class.java, id, LockModeType.PESSIMISTIC_WRITE)
            ?.toDomain()

    override fun deactivateMaterial(id: UUID): Material? {
        val material = entityManager.find(MaterialEntity::class.java, id) ?: return null
        material.active = false
        return material.toDomain()
    }

    override fun deleteMaterial(id: UUID): Boolean {
        val material = entityManager.find(MaterialEntity::class.java, id) ?: return false
        entityManager.remove(material)
        return true
    }

    override fun locationIsActive(code: String): Boolean =
        StockLocationEntity.count("code = ?1 and active = true", code) > 0

    override fun lockIdempotencyRequest(actorId: String, key: String) {
        entityManager.createNativeQuery(
            "select pg_advisory_xact_lock(hashtext(?1), hashtext(?2))",
        )
            .setParameter(1, actorId)
            .setParameter(2, key)
            .resultList
    }

    override fun findMovement(actorId: String, key: String): StockMovement? {
        val entity = StockMovementEntity.find(
            "actorId = ?1 and idempotencyKey = ?2",
            actorId,
            key,
        ).firstResult() ?: return null
        val material = MaterialEntity.find("id", entity.materialId).firstResult()
            ?: error("Stock movement ${entity.id} references missing material ${entity.materialId}.")
        return entity.toDomain(material.code)
    }

    override fun lockMaterialByCode(code: String): Material? =
        entityManager.createQuery(
            "select material from MaterialEntity material where lower(material.code) = :code",
            MaterialEntity::class.java,
        )
            .setParameter("code", code.lowercase())
            .setLockMode(LockModeType.PESSIMISTIC_WRITE)
            .resultList
            .firstOrNull()
            ?.toDomain()

    override fun balance(materialId: UUID, locationCode: String): BigDecimal =
        entityManager.createNativeQuery(
            """
            select coalesce(sum(
                case movement_type
                    when 'RECEIPT' then quantity
                    when 'ISSUE' then -quantity
                    else quantity
                end
            ), 0::numeric)
            from stock_movement
            where material_id = ?1 and location_code = ?2
            """.trimIndent(),
        )
            .setParameter(1, materialId)
            .setParameter(2, locationCode)
            .singleResult as BigDecimal

    override fun saveMovement(movement: StockMovement): StockMovement {
        StockMovementEntity().apply {
            id = movement.id
            materialId = movement.materialId
            locationCode = movement.locationCode
            movementType = movement.type.name
            quantity = movement.quantity
            reason = movement.reason
            actorId = movement.actorId
            idempotencyKey = movement.idempotencyKey
            createdAt = movement.createdAt
            persist()
        }
        return movement
    }

    override fun listMovements(
        materialCode: String?,
        before: MovementPagePosition?,
        limit: Int,
    ): List<StockMovement> {
        val conditions = mutableListOf<String>()
        var parameter = 1
        val materialParameter = if (materialCode == null) null else parameter++
        val createdAtParameter = if (before == null) null else parameter++
        val idParameter = if (before == null) null else parameter++
        val limitParameter = parameter

        if (materialParameter != null) conditions += "lower(m.code) = lower(?$materialParameter)"
        if (createdAtParameter != null && idParameter != null) {
            conditions += "(sm.created_at, sm.id) < (?$createdAtParameter, ?$idParameter)"
        }
        val where = if (conditions.isEmpty()) "" else "where ${conditions.joinToString(" and ")}"
        val query = entityManager.createNativeQuery(
            """
            select sm.id, sm.material_id, m.code, sm.location_code,
                   sm.movement_type, sm.quantity, sm.reason, sm.actor_id,
                   sm.idempotency_key, sm.created_at
            from stock_movement sm
            join material m on m.id = sm.material_id
            $where
            order by sm.created_at desc, sm.id desc
            limit ?$limitParameter
            """.trimIndent(),
        )
        materialParameter?.let { query.setParameter(it, materialCode) }
        if (before != null) {
            query.setParameter(requireNotNull(createdAtParameter), before.createdAt)
            query.setParameter(requireNotNull(idParameter), before.id)
        }
        query.setParameter(limitParameter, limit)
        @Suppress("UNCHECKED_CAST")
        val rows = query.resultList as List<Array<*>>
        return rows.map { row ->
            StockMovement(
                id = row[0] as UUID,
                materialId = row[1] as UUID,
                materialCode = row[2] as String,
                locationCode = row[3] as String,
                type = com.loomline.stock.domain.MovementType.valueOf(row[4] as String),
                quantity = row[5] as BigDecimal,
                reason = row[6] as String?,
                actorId = row[7] as String,
                idempotencyKey = row[8] as String,
                createdAt = row[9].toInstant(),
            )
        }
    }

    override fun levels(materialCode: String?): List<StockLevel> {
        val materialFilter = if (materialCode == null) "" else "and lower(m.code) = lower(?1)"
        val query = entityManager.createNativeQuery(
            """
            select m.id, m.code, m.label, l.code, m.unit,
                   coalesce(sum(
                       case sm.movement_type
                           when 'RECEIPT' then sm.quantity
                           when 'ISSUE' then -sm.quantity
                           when 'ADJUSTMENT' then sm.quantity
                       end
                   ), 0::numeric) as quantity
            from material m
            cross join stock_location l
            left join stock_movement sm
                on sm.material_id = m.id and sm.location_code = l.code
            where m.active = true and l.active = true
              $materialFilter
            group by m.id, m.code, m.label, l.code, m.unit
            order by lower(m.code), l.code
            """.trimIndent(),
        )
        if (materialCode != null) query.setParameter(1, materialCode)
        @Suppress("UNCHECKED_CAST")
        val rows = query.resultList as List<Array<*>>
        return rows.map { row ->
            StockLevel(
                materialId = row[0] as UUID,
                materialCode = row[1] as String,
                materialLabel = row[2] as String,
                locationCode = row[3] as String,
                unit = row[4] as String,
                quantity = row[5] as BigDecimal,
            )
        }
    }

    private fun Any?.toInstant(): Instant = when (this) {
        is Timestamp -> toInstant()
        is OffsetDateTime -> toInstant()
        is Instant -> this
        else -> error("Unexpected PostgreSQL timestamp type: ${this?.javaClass?.name}.")
    }
}
