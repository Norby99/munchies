package com.munchies.user.application.usecase

import com.munchies.user.application.port.inbound.VerifyUserEmail
import com.munchies.user.application.port.inbound.VerifyUserEmail.Companion.VerifyUserEmailResult
import com.munchies.user.application.port.inbound.VerifyUserEmail.Companion.VerifyUserEmailResult.*
import com.munchies.user.domain.model.EmailVerificationKey
import com.munchies.user.domain.model.User
import com.munchies.user.domain.model.UserCredentials
import com.munchies.user.domain.model.UserId
import com.munchies.user.domain.port.*
import org.slf4j.LoggerFactory

/**
 * Verifies a user's email address by comparing the provided one-time key with the one mailed to it.
 *
 * On success, the user is marked as verified and the key is discarded. When the pending key can no
 * longer be used (it expired, or the user changed address), a new one is mailed, since there is no
 * other way to ask for it.
 */
class VerifyUserEmailUseCase(
  private val userRepository: UserRepository,
  private val credentialsRepository: UserCredentialsRepository,
  private val mailer: Mailer,
  private val timeProvider: TimeProvider,
  private val generateKey: VerificationKeyGenerator,
) : VerifyUserEmail {

  override fun execute(id: String, otk: String): VerifyUserEmailResult {
    val user = userRepository.findById(UserId(id))
    val credentials = user?.let { credentialsRepository.findById(it.id) }
    return if (credentials == null || user.profile.email.isVerified) {
      InvalidRequest
    } else {
      verify(user, credentials, otk)
    }
  }

  private fun verify(user: User, credentials: UserCredentials, otk: String): VerifyUserEmailResult {
    val key = credentials.emailKey
      ?.takeIf { it.isUsable(user.profile.email.address, timeProvider()) }
    return when {
      key == null -> {
        reissueKey(user, credentials)
        KeyReissued
      }
      key.value != otk -> {
        logger.warn("Email verification rejected for user {}: wrong one-time key", user.id.value)
        InvalidRequest
      }
      else -> {
        userRepository.update(user.updateEmailAsVerified())
        credentialsRepository.update(credentials.copy(emailKey = null))
        logger.info("User {} verified their email", user.id.value)
        ConfirmedEmail
      }
    }
  }

  private fun reissueKey(user: User, credentials: UserCredentials) {
    val address = user.profile.email.address
    val key = EmailVerificationKey.issue(generateKey(), address, timeProvider())
    credentialsRepository.update(credentials.copy(emailKey = key))
    mailer.sendVerificationKey(user.id, key)
    logger.info("New email verification key sent to user {}", user.id.value)
  }

  private companion object {
    val logger = LoggerFactory.getLogger(VerifyUserEmailUseCase::class.java)
  }
}
