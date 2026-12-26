package com.munchies.suggestion.infrastructure.adapter.outbound.scheduler.client

import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.Post
import io.micronaut.http.client.annotation.Client
import io.micronaut.serde.annotation.Serdeable

/**
 * Declarative HTTP client for scheduler-service, which has no shared module: its bodies are written
 * down here. Unknown fields in an answer are ignored.
 */
@Client(id = "scheduler-service", path = "/schedule")
interface SchedulerClient {

  /**
   * Books the slot and places the order. A 404 is returned, any other error is thrown: with the body
   * alone, a 404 and an empty answer would both be null.
   */
  @Post("/{restaurantId}/orders")
  fun scheduleOrder(
    @PathVariable restaurantId: String,
    @Body request: ScheduleOrderBody,
  ): HttpResponse<ScheduleOrderAnswer>
}

/**
 * Which fields are set depends on [orderType]. It holds personal data, which `toString` leaves out.
 *
 * @property orderType `DELIVERY` or `TAKEAWAY`.
 */
@Serdeable
data class ScheduleOrderBody(
  val customerId: String,
  val items: List<Item>,
  val orderType: String,
  val slotStartEpochMs: Long,
  val deliveryAddress: String? = null,
  val deliveryLocation: Location? = null,
  val bellName: String? = null,
  val customerPhone: String? = null,
  val customerName: String? = null,
) {
  override fun toString() = "ScheduleOrderBody(orderType=$orderType)"

  @Serdeable
  data class Item(val menuItemId: String, val quantity: Int)

  @Serdeable
  data class Location(val lat: Double, val lng: Double)
}

@Serdeable
data class ScheduleOrderAnswer(val result: ScheduledOrder?) {
  /** Nullable, because a missing number would otherwise be read as 0. */
  @Serdeable
  data class ScheduledOrder(val orderId: String?, val totalCents: Int?)
}

/** The body of an error, whose [result] is a message. */
@Serdeable
data class SchedulerError(val result: String?)
