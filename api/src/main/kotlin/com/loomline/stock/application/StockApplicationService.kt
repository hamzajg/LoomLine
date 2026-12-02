package com.loomline.stock.application

import com.loomline.stock.domain.MaterialInput
import com.loomline.stock.domain.MaterialListResult
import com.loomline.stock.domain.MaterialWriteResult
import com.loomline.stock.domain.MovementInput
import com.loomline.stock.domain.MovementPagePosition
import com.loomline.stock.domain.MovementWriteResult
import com.loomline.stock.domain.StockInventory
import com.loomline.stock.domain.StockLevel
import com.loomline.stock.domain.StockMovement
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional

@ApplicationScoped
class StockApplicationService(
    private val inventory: StockInventory,
) {
    @Transactional
    fun createMaterial(input: MaterialInput): MaterialWriteResult =
        inventory.createMaterial(input)

    @Transactional
    fun listMaterials(kind: String?, query: String?): MaterialListResult =
        inventory.listMaterials(kind, query)

    @Transactional
    fun postMovement(actorId: String, key: String?, input: MovementInput): MovementWriteResult =
        inventory.postMovement(actorId, key, input)

    @Transactional
    fun listMovements(
        materialCode: String?,
        before: MovementPagePosition?,
        limit: Int,
    ): List<StockMovement> =
        inventory.movements(materialCode, before, limit)

    @Transactional
    fun listLevels(materialCode: String?): List<StockLevel> =
        inventory.levels(materialCode)
}
