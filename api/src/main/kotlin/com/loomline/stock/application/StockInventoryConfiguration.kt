package com.loomline.stock.application

import com.loomline.stock.domain.StockInventory
import com.loomline.stock.domain.StockStore
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton
import java.time.Instant
import java.util.UUID

@ApplicationScoped
class StockInventoryConfiguration {

    @Produces
    @Singleton
    fun stockInventory(store: StockStore): StockInventory =
        StockInventory(store, UUID::randomUUID, Instant::now)
}
