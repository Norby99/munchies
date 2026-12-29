package com.munchies.user.infrastructure.adapter.outbound.mail

import com.munchies.user.domain.port.Mailer
import jakarta.inject.Singleton
import org.slf4j.LoggerFactory

/**
 * Development-only implementation of [Mailer] that simulates sending email.
 *
 * The message is written to the log, which stands in for the user's inbox: it is the only place
 * where a verification key can be read. A real mailer must not do this.
 *
 * This fake mailer allows local testing of flows that trigger email sending
 * without requiring an external SMTP service. It performs simple validation
 * of input arguments and returns an appropriate [Mailer.MailerResult].
 */
@Singleton
class FakeMailer : Mailer {
  override fun sendMail(destination: String, contents: String): Mailer.Companion.MailerResult {
    return when (destination) {
      "" -> Mailer.Companion.MailerResult.DestinationNotFound
      else -> when (contents) {
        "" -> Mailer.Companion.MailerResult.UnreadableContents
        else -> {
          logger.info("Simulated email to {}: {}", destination, contents)
          Mailer.Companion.MailerResult.MailSent
        }
      }
    }
  }

  private companion object {
    val logger = LoggerFactory.getLogger(FakeMailer::class.java)
  }
}
