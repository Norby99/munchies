package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.github.benmanes.caffeine.cache.Cache
import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.infrastructure.adapter.outbound.cache.CacheCounters

/**
 * Serves repeated suggestion requests from memory instead of calling the model again.
 *
 * The key is [SuggestionCacheKey.of] with [namespace] (provider, model and prompt version). Only
 * [SuggestionSuccess] is cached: empty, malformed and timed-out answers always reach [delegate], so
 * the retries of [com.munchies.suggestion.application.usecase.MultipleAttemptSuggestMenuItemUseCase]
 * still get a fresh attempt.
 */
class CachingSuggestionEngine(
  private val delegate: SuggestionEngine,
  val namespace: String,
  private val cache: Cache<String, SuggestionResponse>,
  private val counters: CacheCounters,
) : SuggestionEngine {

  /** The cache answers exactly what [delegate] would: it reports the delegate's engine. */
  override val descriptor: EngineDescriptor
    get() = delegate.descriptor

  override fun suggest(request: SuggestionRequest): SuggestionResult {
    val key = SuggestionCacheKey.of(namespace, request)
    cache.getIfPresent(key)?.let {
      counters.hit()
      return SuggestionSuccess(it)
    }
    counters.miss()
    return delegate.suggest(request).also {
      if (it is SuggestionSuccess) cache.put(key, it.result)
    }
  }

  companion object {
    const val CACHE_NAME = "response"
  }
}
