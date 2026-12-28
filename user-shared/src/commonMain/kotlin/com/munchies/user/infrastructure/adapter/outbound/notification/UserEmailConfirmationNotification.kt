package com.munchies.user.infrastructure.adapter.outbound.notification

import com.munchies.commons.domain.port.Notification
import com.munchies.commons.infrastructure.adapter.wireJson
import kotlin.js.JsExport
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Asks notification-service to email a verification key to the address it verifies.
 *
 * The key proves that whoever sends it back reads that address: never log this event.
 */
@JsExport
@Serializable
data class UserEmailConfirmationNotification(
  val user_id_key: String,
  val user_confirmation_key: String,
  val user_email_key: String,
) : Notification {
  fun toJson(): String = wireJson.encodeToString(this)
}

@JsExport
fun userEmailConfirmationNotificationFromJson(json: String): UserEmailConfirmationNotification =
  Json.decodeFromString(json)
