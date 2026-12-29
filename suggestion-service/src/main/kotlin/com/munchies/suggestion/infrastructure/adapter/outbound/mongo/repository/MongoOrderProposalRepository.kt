package com.munchies.suggestion.infrastructure.adapter.outbound.mongo.repository

import com.munchies.suggestion.domain.model.proposal.OrderProposal
import com.munchies.suggestion.domain.model.proposal.ProposalId
import com.munchies.suggestion.domain.port.OrderProposalRepository
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.document.OrderProposalDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.OrderProposalDocumentFactory.toDocument
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.factory.OrderProposalDocumentFactory.toNullableDomain
import io.micronaut.context.annotation.Requires
import io.micronaut.data.exceptions.OptimisticLockException
import io.micronaut.data.mongodb.annotation.MongoRepository
import io.micronaut.data.repository.CrudRepository
import jakarta.inject.Singleton

/** Low-level CRUD operations on [OrderProposalDocument], used by [MongoOrderProposalRepository]. */
@MongoRepository
sealed interface MongoCrudOrderProposalRepository : CrudRepository<OrderProposalDocument, String>

/**
 * Production-only MongoDB implementation of [OrderProposalRepository]. A malformed document is
 * treated as missing.
 */
@Singleton
@Requires(env = ["prod"])
class MongoOrderProposalRepository(
  private val repository: MongoCrudOrderProposalRepository,
) : OrderProposalRepository {

  override fun findById(id: ProposalId): OrderProposal? =
    repository.findById(id.value).map { it.toNullableDomain() }.orElse(null)

  override fun save(entity: OrderProposal) {
    repository.save(entity.toDocument())
  }

  override fun replace(proposal: OrderProposal): OrderProposal? = try {
    repository.update(proposal.toDocument()).toNullableDomain()
  } catch (_: OptimisticLockException) {
    null
  }

  override fun update(entity: OrderProposal) {
    checkNotNull(replace(entity)) { "Proposal ${entity.id.value} was changed after it was read" }
  }

  override fun delete(entity: OrderProposal) {
    repository.deleteById(entity.id.value)
  }
}
