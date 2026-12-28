package com.munchies.user.infrastructure.adapter.outbound.kafka

import com.munchies.user.domain.model.EmailVerificationKey
import com.munchies.user.domain.model.UserId
import com.munchies.user.domain.port.Mailer
import com.munchies.user.infrastructure.adapter.outbound.notification.UserEmailConfirmationNotification
import io.micronaut.context.annotation.Requires
import jakarta.inject.Singleton
import org.slf4j.LoggerFactory

/**
 * Implementation of [Mailer] that leaves writing and sending the email to notification-service,
 * through a Kafka event.
 *
 * Publishing is best-effort: the key is already stored, so a broker failure must not turn a
 * completed registration into an error for the caller. The key itself is never logged.
 */
@Singleton
@Requires(env = ["prod"])
class KafkaMailer(private val client: EmailConfirmationClient) : Mailer {

  override fun sendVerificationKey(userId: UserId, key: EmailVerificationKey) {
    runCatching {
      client.sendKey(
        UserEmailConfirmationNotification(
          user_id_key = userId.value,
          user_confirmation_key = key.value,
          user_email_key = key.address,
        ).toJson(),
      ).whenComplete { _, error -> error?.let { logFailure(userId, it) } }
    }.onFailure { logFailure(userId, it) }
  }

  private fun logFailure(userId: UserId, error: Throwable) =
    logger.error("Could not publish the verification key of user {}", userId.value, error)

  private companion object {
    val logger = LoggerFactory.getLogger(KafkaMailer::class.java)
  }
}
