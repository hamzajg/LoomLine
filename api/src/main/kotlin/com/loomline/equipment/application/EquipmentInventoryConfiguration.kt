package com.loomline.equipment.application

import com.loomline.equipment.domain.EquipmentInventory
import com.loomline.equipment.domain.EquipmentStore
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton
import java.time.Instant
import java.util.UUID

@ApplicationScoped
class EquipmentInventoryConfiguration {

    @Produces
    @Singleton
    fun equipmentInventory(store: EquipmentStore): EquipmentInventory =
        EquipmentInventory(store, UUID::randomUUID, Instant::now)
}
