package com.munchies.user.application.usecase

import com.munchies.user.application.port.inbound.RegisterUser
import com.munchies.user.application.port.inbound.RegisterUser.Companion.RegisterUserResult
import com.munchies.user.domain.model.EmailVerificationKey
import com.munchies.user.domain.model.User
import com.munchies.user.domain.model.UserCredentials
import com.munchies.user.domain.port.*
import org.slf4j.LoggerFactory

/**
 * Use case for registering a new user in the system.
 *
 * This class implements the `RegisterUser` interface and provides the logic for registering
 * a user by saving their details and credentials into the respective repositories.
 *
 * @property userRepository Repository for managing user entities.
 * @property credentialsRepository Repository for managing user credentials.
 */
class RegisterUserUseCase(
  private val userRepository: UserRepository,
  private val credentialsRepository: UserCredentialsRepository,
  private val mailer: Mailer,
  private val timeProvider: TimeProvider,
  private val generateKey: VerificationKeyGenerator,
) : RegisterUser {

  /**
   * Executes the user registration process.
   *
   * This method checks that no user has the same email or username. If so,
   * it saves the user and their credentials into the respective repositories. If an error occurs
   * during the process, it returns a failure result.
   *
   * @param user The user entity to be registered.
   * @param credentials The credentials associated with the user.
   * @return A `RegisterUserResult` indicating the outcome of the registration process:
   * - `UserIsAlreadyRegistered` if the email or the username is already in use.
   * - `Success` if the user and credentials are successfully saved.
   * - `Failure` if an error occurs during the process.
   */
  override fun execute(user: User, credentials: UserCredentials): RegisterUserResult {
    return userRepository.findHoldersOf(user.profile).firstOrNull()
      ?.let {
        logger.warn("Registration rejected: email or username already used by user {}", it.id.value)
        RegisterUserResult.UserIsAlreadyRegistered
      }
      ?: try {
        val address = user.profile.email.address
        val emailKey = EmailVerificationKey.issue(generateKey(), address, timeProvider())

        userRepository.save(user)
        credentialsRepository.save(credentials.copy(id = user.id, emailKey = emailKey))
        mailer.sendVerificationKey(user.id, emailKey)

        logger.info("User {} registered with role {}", user.id.value, user.profile.role)
        RegisterUserResult.Success(user)
      } catch (e: kotlin.Error) {
        RegisterUserResult.Failure(e.localizedMessage)
      }
  }

  private companion object {
    val logger = LoggerFactory.getLogger(RegisterUserUseCase::class.java)
  }
}
