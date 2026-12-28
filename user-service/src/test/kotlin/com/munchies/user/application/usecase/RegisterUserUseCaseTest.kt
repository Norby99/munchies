package com.munchies.user.application.usecase

import com.munchies.user.application.port.inbound.RegisterUser.Companion.RegisterUserResult
import com.munchies.user.domain.model.EmailVerificationKey
import com.munchies.user.domain.model.UserCredentials
import com.munchies.user.domain.model.UserId
import com.munchies.user.domain.model.exampleUser
import com.munchies.user.domain.port.Mailer
import com.munchies.user.domain.port.Mailer.Companion.MailerResult.MailSent
import com.munchies.user.domain.port.UserCredentialsRepository
import com.munchies.user.domain.port.UserRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*

class RegisterUserUseCaseTest {
  private val now = 1_000_000L

  @Test
  fun `execute should return Success when user is not registered`() {
    val user = exampleUser
    val credentials = UserCredentials(
      id = UserId("temporary-credentials-id"),
      passwordHash = "hashed-password",
      salt = "salt",
    )

    val userRepository = mock<UserRepository> {
      on { findById(any()) } doReturn null
    }
    val credentialsRepository = mock<UserCredentialsRepository>()
    val mailer = mock<Mailer> {
      on { sendMail(any(), any()) } doReturn MailSent
    }
    val useCase =
      RegisterUserUseCase(userRepository, credentialsRepository, mailer, { now }, { "key" })

    val result = useCase.execute(user, credentials)

    assertTrue(result is RegisterUserResult.Success)
    assertEquals(user, (result as RegisterUserResult.Success).user)
    verify(userRepository).save(user)

    val credentialsCaptor = argumentCaptor<UserCredentials>()
    verify(credentialsRepository).save(credentialsCaptor.capture())
    assertEquals(user.id, credentialsCaptor.firstValue.id)
    assertEquals(credentials.passwordHash, credentialsCaptor.firstValue.passwordHash)
    assertEquals(credentials.salt, credentialsCaptor.firstValue.salt)

    val address = user.profile.email.address
    val oneDay = 24 * 60 * 60 * 1000L
    assertEquals(
      EmailVerificationKey("key", address, now + oneDay),
      credentialsCaptor.firstValue.emailKey,
    )
    verify(mailer).sendMail(eq(address), argThat { contains("key") })
  }

  @Test
  fun `execute should refuse an email already in use`() = refusesRegistration {
    on { findByEmail(exampleUser.profile.email.address) } doReturn exampleUser
  }

  @Test
  fun `execute should refuse a username already in use with another email`() = refusesRegistration {
    on { findByUsername(exampleUser.profile.username) } doReturn exampleUser
  }

  private fun refusesRegistration(
    existingUser: KStubbing<UserRepository>.(UserRepository) -> Unit,
  ) {
    val credentials = UserCredentials(
      id = UserId("irrelevant-id"),
      passwordHash = "hashed-password",
      salt = "salt",
    )
    val userRepository = mock<UserRepository>(stubbing = existingUser)
    val credentialsRepository = mock<UserCredentialsRepository>()
    val useCase =
      RegisterUserUseCase(userRepository, credentialsRepository, mock(), { now }, { "key" })

    val result = useCase.execute(exampleUser, credentials)

    assertEquals(RegisterUserResult.UserIsAlreadyRegistered, result)
    verify(userRepository, never()).save(any())
    verifyNoInteractions(credentialsRepository)
  }

  @Test
  fun `execute should return Failure when saving user throws Error`() {
    val user = exampleUser
    val credentials = UserCredentials(
      id = UserId("credentials-id"),
      passwordHash = "hashed-password",
      salt = "salt",
    )

    val userRepository = mock<UserRepository> {
      on { findById(any()) } doReturn null
      on { save(any()) } doAnswer { throw IllegalAccessError("failed to save user") }
    }
    val credentialsRepository = mock<UserCredentialsRepository>()
    val mailer = mock<Mailer>()

    val useCase =
      RegisterUserUseCase(userRepository, credentialsRepository, mailer, { now }, { "key" })

    val result = useCase.execute(user, credentials)

    assertTrue(result is RegisterUserResult.Failure)
    assertEquals(
      "failed to save user",
      (result as RegisterUserResult.Failure).reason,
    )
    verify(credentialsRepository, never()).save(any())
  }
}
