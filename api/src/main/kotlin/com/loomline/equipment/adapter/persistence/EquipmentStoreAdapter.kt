package com.loomline.equipment.adapter.persistence

import com.loomline.equipment.domain.Equipment
import com.loomline.equipment.domain.EquipmentStore
import com.loomline.equipment.domain.EquipmentSummary
import com.loomline.equipment.domain.EquipmentType
import com.loomline.equipment.domain.EquipmentStatus
import io.quarkus.hibernate.orm.panache.kotlin.PanacheCompanion
import io.quarkus.hibernate.orm.panache.kotlin.PanacheEntityBase
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "equipment")
class EquipmentEntity : PanacheEntityBase {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    lateinit var id: UUID

    @Column(name = "reference_code", nullable = false, length = 64)
    lateinit var referenceCode: String

    @Column(name = "label", nullable = false)
    lateinit var label: String

    @Column(name = "type", nullable = false)
    lateinit var type: String

    @Column(name = "status", nullable = false)
    lateinit var status: String

    @Column(name = "location_note")
    var locationNote: String? = null

    @Column(name = "created_at", nullable = false, updatable = false)
    lateinit var createdAt: Instant

    companion object : PanacheCompanion<EquipmentEntity>
}

internal fun EquipmentEntity.toDomain() = Equipment(
    id = id,
    referenceCode = referenceCode,
    label = label,
    type = EquipmentType.valueOf(type),
    status = EquipmentStatus.valueOf(status),
    locationNote = locationNote,
    createdAt = createdAt,
)

@ApplicationScoped
class EquipmentStoreAdapter : EquipmentStore {

    @Inject
    lateinit var entityManager: jakarta.persistence.EntityManager

    override fun createEquipment(equipment: Equipment): Boolean =
        entityManager.createNativeQuery(
            """
            insert into equipment (id, reference_code, label, type, status, location_note, created_at)
            values (?1, ?2, ?3, ?4, ?5, ?6, ?7)
            on conflict (lower(reference_code)) do nothing
            """.trimIndent(),
        )
            .setParameter(1, equipment.id)
            .setParameter(2, equipment.referenceCode)
            .setParameter(3, equipment.label)
            .setParameter(4, equipment.type.name)
            .setParameter(5, equipment.status.name)
            .setParameter(6, equipment.locationNote)
            .setParameter(7, equipment.createdAt)
            .executeUpdate() == 1

    override fun listEquipmentRaw(): List<EquipmentSummary> =
        EquipmentEntity.list("order by lower(reference_code)")
            .map { EquipmentSummary(it.toDomain()) }

    override fun listEquipment(
        type: EquipmentType?,
        status: EquipmentStatus?,
        query: String?,
    ): List<EquipmentSummary> {
        val search = query?.lowercase()?.let { "%$it%" }
        val rows = when {
            type != null && status != null && search != null ->
                EquipmentEntity.find(
                    "type = ?1 and status = ?2 and (lower(referenceCode) like ?3 or lower(label) like ?3)",
                    type.name,
                    status.name,
                    search,
                ).list()
            type != null && status != null ->
                EquipmentEntity.find(
                    "type = ?1 and status = ?2",
                    type.name,
                    status.name,
                ).list()
            type != null && search != null ->
                EquipmentEntity.find(
                    "type = ?1 and (lower(referenceCode) like ?2 or lower(label) like ?2)",
                    type.name,
                    search,
                ).list()
            type != null ->
                EquipmentEntity.find("type = ?1", type.name).list()
            status != null && search != null ->
                EquipmentEntity.find(
                    "status = ?1 and (lower(referenceCode) like ?2 or lower(label) like ?2)",
                    status.name,
                    search,
                ).list()
            status != null ->
                EquipmentEntity.find("status = ?1", status.name).list()
            search != null ->
                EquipmentEntity.list(
                    "lower(referenceCode) like ?1 or lower(label) like ?1",
                    search,
                )
            else -> EquipmentEntity.findAll().list()
        }
        return rows.map { EquipmentSummary(it.toDomain()) }
            .sortedBy { it.equipment.referenceCode.lowercase() }
    }

    override fun findEquipmentByReferenceCode(referenceCode: String): Equipment? =
        EquipmentEntity.find("lower(referenceCode) = ?1", referenceCode.lowercase())
            .firstResult()?.toDomain()

    override fun deactivateEquipment(referenceCode: String): Equipment? {
        val updated = entityManager.createNativeQuery(
            """
            update equipment
            set status = 'INACTIVE'
            where lower(reference_code) = lower(?1) and status != 'INACTIVE'
            """.trimIndent(),
        )
            .setParameter(1, referenceCode)
            .executeUpdate()
        return if (updated == 1) {
            findEquipmentByReferenceCode(referenceCode)
        } else {
            null
        }
    }

    override fun reactivateEquipment(referenceCode: String): Equipment? {
        val updated = entityManager.createNativeQuery(
            """
            update equipment
            set status = 'ACTIVE'
            where lower(reference_code) = lower(?1) and status != 'ACTIVE'
            """.trimIndent(),
        )
            .setParameter(1, referenceCode)
            .executeUpdate()
        return if (updated == 1) {
            findEquipmentByReferenceCode(referenceCode)
        } else {
            null
        }
    }
}
