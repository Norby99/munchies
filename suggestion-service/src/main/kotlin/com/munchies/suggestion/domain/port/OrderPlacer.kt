package com.munchies.suggestion.domain.port

import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderDetails
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.domain.model.proposal.ProposedOrder

/** Outbound port turning a proposed order into a real one. Implemented by calling scheduler-service. */
interface OrderPlacer {
  /**
   * Places [order] for [customer]. It is tried only once: nothing recognises a repeated order.
   *
   * @return [Placement.Placed], [Placement.Refused] only if the order certainly does not exist, or
   * [Placement.Unknown]. It never throws because of the service it calls.
   */
  fun place(customer: UserId, order: ProposedOrder, details: OrderDetails): Placement
}
