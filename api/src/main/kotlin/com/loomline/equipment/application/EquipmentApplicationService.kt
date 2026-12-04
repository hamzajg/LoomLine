package com.loomline.equipment.application

import com.loomline.equipment.domain.Equipment
import com.loomline.equipment.domain.EquipmentInput
import com.loomline.equipment.domain.EquipmentInventory
import com.loomline.equipment.domain.EquipmentListResult
import com.loomline.equipment.domain.EquipmentSummary
import com.loomline.equipment.domain.EquipmentWriteResult
import jakarta.enterprise.context.ApplicationScoped
import jakarta.transaction.Transactional

@ApplicationScoped
class EquipmentApplicationService(
    private val inventory: EquipmentInventory,
) {
    @Transactional
    fun createEquipment(input: EquipmentInput): EquipmentWriteResult =
        inventory.createEquipment(input)

    fun listEquipmentRaw(
        type: String?,
        status: String?,
        query: String?,
    ): List<EquipmentSummary> =
        inventory.listEquipmentRaw(type, status, query)

    @Transactional
    fun deactivateEquipment(referenceCode: String): Equipment? =
        inventory.deactivateEquipment(referenceCode)

    @Transactional
    fun reactivateEquipment(referenceCode: String): Equipment? =
        inventory.reactivateEquipment(referenceCode)
}
