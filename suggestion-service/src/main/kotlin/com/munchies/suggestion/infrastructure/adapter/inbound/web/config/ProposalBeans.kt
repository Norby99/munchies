package com.munchies.suggestion.infrastructure.adapter.inbound.web.config

import com.munchies.suggestion.application.port.inbound.ConfirmProposal
import com.munchies.suggestion.application.port.inbound.DiscardProposal
import com.munchies.suggestion.application.port.inbound.GetProposal
import com.munchies.suggestion.application.port.inbound.ProposeOrder
import com.munchies.suggestion.application.usecase.ConfirmProposalUseCase
import com.munchies.suggestion.application.usecase.DiscardProposalUseCase
import com.munchies.suggestion.application.usecase.GetProposalUseCase
import com.munchies.suggestion.application.usecase.ProposeOrderUseCase
import com.munchies.suggestion.domain.port.OrderPlacer
import com.munchies.suggestion.domain.port.OrderProposalRepository
import com.munchies.suggestion.domain.port.ProposalEngine
import com.munchies.suggestion.domain.port.RestaurantFinder
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import io.micronaut.context.annotation.Factory
import io.micronaut.context.annotation.Value
import io.micronaut.scheduling.TaskExecutors
import jakarta.inject.Named
import jakarta.inject.Singleton
import java.time.Clock
import java.time.ZoneId
import java.util.concurrent.ExecutorService

/**
 * Wires the order proposal use cases.
 *
 * @param timeZone The restaurants' time zone, in which the opening hours of menus are written. It is
 * a setting because containers run in UTC, where "12:00" would be another moment.
 */
@Factory
class ProposalBeans(@Value("\${suggestion.time-zone:Europe/Rome}") timeZone: String) {
  internal val clock: Clock = Clock.system(ZoneId.of(timeZone))

  @Singleton
  fun getProposeOrder(
    finder: RestaurantFinder,
    menuProvider: RestaurantMenuProvider,
    engine: ProposalEngine,
    repository: OrderProposalRepository,
  ): ProposeOrder = ProposeOrderUseCase(finder, menuProvider, engine, repository, clock)

  @Singleton
  fun getGetProposal(repository: OrderProposalRepository): GetProposal =
    GetProposalUseCase(repository)

  @Singleton
  fun getDiscardProposal(repository: OrderProposalRepository): DiscardProposal =
    DiscardProposalUseCase(repository, clock)

  @Singleton
  fun getConfirmProposal(
    repository: OrderProposalRepository,
    placer: OrderPlacer,
    @Named(TaskExecutors.BLOCKING) executor: ExecutorService,
  ): ConfirmProposal = ConfirmProposalUseCase(repository, placer, executor, clock)
}
