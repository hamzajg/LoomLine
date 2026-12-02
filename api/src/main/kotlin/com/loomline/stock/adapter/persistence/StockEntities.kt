package com.loomline.stock.adapter.persistence

import com.loomline.stock.domain.Material
import com.loomline.stock.domain.MaterialKind
import com.loomline.stock.domain.MovementType
import com.loomline.stock.domain.StockMovement
import io.quarkus.hibernate.orm.panache.kotlin.PanacheCompanion
import io.quarkus.hibernate.orm.panache.kotlin.PanacheEntityBase
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "material")
class MaterialEntity : PanacheEntityBase {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    lateinit var id: UUID

    @Column(name = "code", nullable = false, length = 128)
    lateinit var code: String

    @Column(name = "label", nullable = false)
    lateinit var label: String

    @Column(name = "kind", nullable = false)
    lateinit var kind: String

    @Column(name = "unit", nullable = false)
    lateinit var unit: String

    @Column(name = "supplier_ref")
    var supplierRef: String? = null

    @Column(name = "active", nullable = false)
    var active: Boolean = true

    @Column(name = "created_at", nullable = false, updatable = false)
    lateinit var createdAt: Instant

    companion object : PanacheCompanion<MaterialEntity>
}

@Entity
@Table(name = "stock_location")
class StockLocationEntity : PanacheEntityBase {
    @Id
    @Column(name = "code", nullable = false, updatable = false)
    lateinit var code: String

    @Column(name = "label", nullable = false)
    lateinit var label: String

    @Column(name = "active", nullable = false)
    var active: Boolean = true

    companion object : PanacheCompanion<StockLocationEntity>
}

@Entity
@Table(name = "stock_movement")
class StockMovementEntity : PanacheEntityBase {
    @Id
    @Column(name = "id", nullable = false, updatable = false)
    lateinit var id: UUID

    @Column(name = "material_id", nullable = false, updatable = false)
    lateinit var materialId: UUID

    @Column(name = "location_code", nullable = false, updatable = false)
    lateinit var locationCode: String

    @Column(name = "movement_type", nullable = false, updatable = false)
    lateinit var movementType: String

    @Column(name = "quantity", nullable = false, precision = 38, scale = 3, updatable = false)
    lateinit var quantity: BigDecimal

    @Column(name = "reason", updatable = false)
    var reason: String? = null

    @Column(name = "actor_id", nullable = false, updatable = false, length = 255)
    lateinit var actorId: String

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 255)
    lateinit var idempotencyKey: String

    @Column(name = "created_at", nullable = false, updatable = false)
    lateinit var createdAt: Instant

    companion object : PanacheCompanion<StockMovementEntity>
}

internal fun MaterialEntity.toDomain() = Material(
    id = id,
    code = code,
    label = label,
    kind = MaterialKind.valueOf(kind),
    unit = unit,
    supplierRef = supplierRef,
    active = active,
    createdAt = createdAt,
)

internal fun StockMovementEntity.toDomain(materialCode: String) = StockMovement(
    id = id,
    materialId = materialId,
    materialCode = materialCode,
    locationCode = locationCode,
    type = MovementType.valueOf(movementType),
    quantity = quantity,
    reason = reason,
    actorId = actorId,
    idempotencyKey = idempotencyKey,
    createdAt = createdAt,
)
