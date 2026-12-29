package com.munchies.suggestion.infrastructure.adapter.outbound.scheduler

import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderDetails
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.domain.model.proposal.ProposedOrder
import com.munchies.suggestion.domain.port.OrderPlacer
import com.munchies.suggestion.infrastructure.adapter.outbound.scheduler.client.ScheduleOrderAnswer
import com.munchies.suggestion.infrastructure.adapter.outbound.scheduler.client.ScheduleOrderBody
import com.munchies.suggestion.infrastructure.adapter.outbound.scheduler.client.SchedulerClient
import com.munchies.suggestion.infrastructure.adapter.outbound.scheduler.client.SchedulerError
import io.micronaut.http.HttpResponse
import io.micronaut.http.client.exceptions.HttpClientResponseException
import java.net.ConnectException
import java.net.UnknownHostException
import org.slf4j.LoggerFactory

/**
 * Places orders through scheduler-service, which books the time slot first.
 *
 * Only two things prove that there is no order: an error of the 4xx kind, and a connection that was
 * never made. A 5xx does not: scheduler-service also answers 502 when order-service took too long,
 * and by then the order may exist.
 */
class OrderPlacerAdapter(private val client: SchedulerClient) : OrderPlacer {

  override fun place(customer: UserId, order: ProposedOrder, details: OrderDetails): Placement {
    val restaurantId = order.restaurantId.value
    return try {
      client.scheduleOrder(restaurantId, bodyOf(customer, order, details)).toPlacement(restaurantId)
    } catch (e: HttpClientResponseException) {
      e.response.toPlacement(restaurantId)
    } catch (
      @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
      // Type only: the message could quote the request, which holds personal data.
      logger.warn("No answer to the order at {}: {}", restaurantId, e.javaClass.simpleName)
      if (e.isNeverConnected()) Placement.Refused(NOT_REACHED) else Placement.Unknown
    }
  }

  private fun HttpResponse<*>.toPlacement(restaurantId: String): Placement {
    val order = if (code() in SUCCESS) read(ScheduleOrderAnswer::class.java)?.result else null
    if (order?.orderId != null && order.totalCents != null) {
      return Placement.Placed(order.orderId, order.totalCents)
    }

    logger.warn("The order at {} was not confirmed: status {}", restaurantId, code())
    return if (code() in CLIENT_ERROR) Placement.Refused(refusalReason()) else Placement.Unknown
  }

  private fun HttpResponse<*>.refusalReason(): String =
    read(SchedulerError::class.java)?.result?.take(MAX_REASON_LENGTH)?.ifBlank { null } ?: NO_REASON

  /** The body, or null if there is none or it is something else. */
  private fun <T : Any> HttpResponse<*>.read(type: Class<T>): T? =
    runCatching { getBody(type).orElse(null) }.getOrNull()

  private fun Throwable.isNeverConnected(): Boolean =
    generateSequence(this) { it.cause }.any { it is ConnectException || it is UnknownHostException }

  private fun bodyOf(customer: UserId, order: ProposedOrder, details: OrderDetails) =
    when (details) {
      is OrderDetails.Delivery -> ScheduleOrderBody(
        customerId = customer.value,
        items = order.toItems(),
        orderType = "DELIVERY",
        slotStartEpochMs = details.slotStart.toEpochMilli(),
        deliveryAddress = details.address,
        deliveryLocation = ScheduleOrderBody.Location(details.lat, details.lng),
        bellName = details.bellName,
        customerPhone = details.phone,
      )
      is OrderDetails.Takeaway -> ScheduleOrderBody(
        customerId = customer.value,
        items = order.toItems(),
        orderType = "TAKEAWAY",
        slotStartEpochMs = details.slotStart.toEpochMilli(),
        customerName = details.customerName,
      )
    }

  private fun ProposedOrder.toItems() =
    lines.map { ScheduleOrderBody.Item(it.itemId.value, it.quantity) }

  private companion object {
    private val SUCCESS = 200..299
    private val CLIENT_ERROR = 400..499
    private const val MAX_REASON_LENGTH = 200
    private const val NO_REASON = "The order was refused"
    private const val NOT_REACHED = "Orders cannot be placed right now"
    private val logger = LoggerFactory.getLogger(OrderPlacerAdapter::class.java)
  }
}
