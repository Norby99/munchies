package com.munchies.suggestion.domain.model

import java.security.MessageDigest
import java.util.HexFormat

/**
 * Fingerprint of a menu as given to the engine: the SHA-256 (hex) of the id, name, description and
 * price of every item, in order. Two records with the same hash were answered over the same menu.
 *
 * Every field is written as `<length>:<value>`, so no choice of values can make two different
 * menus encode to the same bytes.
 */
object MenuHash {
  fun of(menu: List<MenuItem>): String {
    val digest = MessageDigest.getInstance("SHA-256")
    fun field(value: String) {
      digest.update("${value.length}:$value".toByteArray(Charsets.UTF_8))
    }

    field("items=${menu.size}")
    menu.forEach {
      field(it.id.value)
      field(it.name)
      field(it.description)
      field(it.price.toString())
    }
    return HexFormat.of().formatHex(digest.digest())
  }
}
