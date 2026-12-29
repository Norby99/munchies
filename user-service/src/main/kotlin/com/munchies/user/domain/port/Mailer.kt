package com.munchies.user.domain.port

import com.munchies.user.domain.model.EmailVerificationKey

/**
 * Abstraction for sending notification emails from the user domain.
 */
interface Mailer {
  fun sendMail(destination: String, contents: String): MailerResult

  companion object {
    sealed interface MailerResult {
      data object MailSent : MailerResult
      data object DestinationNotFound : MailerResult
      data object UnreadableContents : MailerResult
    }
  }
}

/** Mails [key] to the address it verifies. */
fun Mailer.sendVerificationKey(key: EmailVerificationKey): Mailer.Companion.MailerResult =
  sendMail(key.address, "Your verification otk is the following: ${key.value}")
