package com.munchies.suggestion.infrastructure.adapter.outbound.scheduler.config

import com.munchies.suggestion.domain.port.OrderPlacer
import com.munchies.suggestion.infrastructure.adapter.outbound.scheduler.OrderPlacerAdapter
import com.munchies.suggestion.infrastructure.adapter.outbound.scheduler.client.SchedulerClient
import io.micronaut.context.annotation.Factory
import jakarta.inject.Singleton

/** Wires the scheduler-service adapter. */
@Factory
class SchedulerClientBeans {
  @Singleton
  fun getOrderPlacer(client: SchedulerClient): OrderPlacer = OrderPlacerAdapter(client)
}
