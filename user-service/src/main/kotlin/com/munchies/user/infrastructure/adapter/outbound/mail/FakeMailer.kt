package com.munchies.user.infrastructure.adapter.outbound.mail

import com.munchies.user.domain.model.EmailVerificationKey
import com.munchies.user.domain.model.UserId
import com.munchies.user.domain.port.Mailer
import io.micronaut.context.annotation.Requires
import jakarta.inject.Singleton
import org.slf4j.LoggerFactory

/**
 * Development-only implementation of [Mailer], for running the service without Kafka.
 *
 * The key is written to the log, which stands in for the user's inbox. A real mailer must not do
 * this.
 */
@Singleton
@Requires(notEnv = ["prod"])
class FakeMailer : Mailer {
  override fun sendVerificationKey(userId: UserId, key: EmailVerificationKey) {
    logger.info("Simulated email to {}: your verification key is {}", key.address, key.value)
  }

  private companion object {
    val logger = LoggerFactory.getLogger(FakeMailer::class.java)
  }
}
