package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine.SuggestionCacheKey.namespace
import java.security.MessageDigest
import java.util.*

/**
 * Cache key of a suggestion: the SHA-256 (hex) of everything that decides the model's answer.
 *
 * - The namespace: provider, model and prompt version (see [namespace]). A new model or prompt
 *   therefore never serves answers cached for the old one.
 * - The menu content, in order: id, name, description and price of every item. Any menu change
 *   produces a new key, independently of the menu cache's TTL.
 * - The preferences, normalised: trimmed, lower-cased, blanks and duplicates dropped, sorted. So
 *   `["Vegan", "spicy "]` and `["spicy", "vegan"]` share an entry. The prompt itself keeps the
 *   user's original wording; only the key is normalised.
 *
 * - The previously liked items, in order (id and name, as the prompt renders them). They are the
 *   only per-user data in the prompt, so two users with the same preferences but different
 *   histories get different keys and never share a cached answer.
 *
 * The user id and the restaurant id are deliberately left out: the menu content already says what
 * is being asked, and the liked items cover everything user-specific the prompt carries. Any other
 * per-user data added to the prompt must be added here too.
 *
 * Every field is written as `<length>:<value>`, so no choice of values can make two different
 * requests encode to the same bytes.
 */
object SuggestionCacheKey {

  /** The model-side part of the key: which provider, which model, which prompt. */
  fun namespace(provider: String, model: String, promptVersion: String): String =
    listOf(provider, model, promptVersion).joinToString("|")

  fun of(namespace: String, request: SuggestionRequest): String {
    val digest = MessageDigest.getInstance("SHA-256")
    fun field(value: String) {
      digest.update("${value.length}:$value".toByteArray(Charsets.UTF_8))
    }

    field(namespace)
    field("menu=${request.menu.size}")
    request.menu.forEach {
      field(it.id.value)
      field(it.name)
      field(it.description)
      field(it.price.toString())
    }
    val preferences = normalise(request.userPreferences.map { it.preference })
    field("preferences=${preferences.size}")
    preferences.forEach(::field)
    field("liked=${request.previouslyLiked.size}")
    request.previouslyLiked.forEach {
      field(it.id.value)
      field(it.name)
    }

    return HexFormat.of().formatHex(digest.digest())
  }

  private fun normalise(preferences: List<String>): List<String> = preferences
    .map { it.trim().lowercase(Locale.ROOT) }
    .filter { it.isNotEmpty() }
    .distinct()
    .sorted()
}
