package com.munchies.user.application.usecase

import com.munchies.user.application.port.inbound.LoginUser.Companion.LoginResult
import com.munchies.user.domain.model.*
import com.munchies.user.domain.port.PasswordHasher
import com.munchies.user.domain.port.TimeProvider
import com.munchies.user.domain.port.UserCredentialsRepository
import com.munchies.user.domain.port.UserRepository
import com.munchies.user.infrastructure.adapter.outbound.memory.MemoryUserCredentialsRepositoryImpl
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock

class LoginUserUseCaseTest {

  private fun fakeLoginUserUserUseCase(
    userRepository: UserRepository = mock {
      on { findById(validUserId) } doReturn validUser
      on { findByUsername(validUsername) } doReturn validUser
      on { findByEmail(validEmail) } doReturn validUser
      on { findByUsername(invalidUsername) } doReturn null
      on { findByEmail(invalidEmail) } doReturn null
    },
    credentialsRepository: UserCredentialsRepository = mock {
      on { findById(validUserId) } doReturn UserCredentials(
        validUserId,
        hashedValidPassword,
        validSalt,
      )
    },
    hasher: PasswordHasher = mock {
      on { hash(password = any(), salt = any()) } doReturn hashedValidPassword
      on { hash(password = eq("invalidPassword"), salt = any()) } doReturn "invalidPasswordHash"
    },
    timeProvider: TimeProvider = { System.currentTimeMillis() },
  ): LoginUserUseCase = LoginUserUseCase(
    userRepository = userRepository,
    credentialsRepository = credentialsRepository,
    passwordHasher = hasher,
    timeProvider = timeProvider,
  )

  val validId = "userId"
  val invalidId = "invalidUserId"
  val validUserId = UserId(validId)
  val invalidUserId = UserId(invalidId)
  val validUsername = "validUsername"
  val validRole = UserRole.CUSTOMER
  val invalidUsername = "invalidUsername"
  val validEmail = "validEmail"
  val invalidEmail = "invalidEmail"
  val validUser = exampleUser.update(
    id = validId,
    profile = UserProfile(
      username = validUsername,
      email = Email(validEmail),
      role = validRole,
    ),
  )

  val validPassword = "validPassword"
  val validSalt = "randomSalt"
  val hashedValidPassword = "hashedValidPassword"

  @Test
  fun `login should succeed with valid credentials`() {
    val useCase = fakeLoginUserUserUseCase()

    val result = useCase.execute(validEmail, validUsername, validPassword)
    result shouldBe LoginResult.Success(validId, validRole)

    val result2 = useCase.execute(validEmail, validUsername, validPassword)
    result2 shouldBe LoginResult.Success(validId, validRole)
  }

  @Test
  fun `login should fail with invalid credentials`() {
    val useCase = fakeLoginUserUserUseCase()
    val result = useCase.execute("", validUsername, "invalidPassword")
    result shouldBe LoginResult.Failure

    val result2 = useCase.execute(validEmail, "", "invalidPassword")
    result2 shouldBe LoginResult.Failure
  }

  @Test
  fun `login should fail when username and email are empty`() {
    val useCase = fakeLoginUserUserUseCase()
    val result = useCase.execute("", "", validPassword)
    result shouldBe LoginResult.NotFound
  }

  @Test
  fun `login should fail when id is not found`() {
    val useCase = fakeLoginUserUserUseCase(
      credentialsRepository = mock {
        on { findById(any()) } doReturn null
      },
    )
    val result = useCase.execute(validEmail, "", validPassword)
    result shouldBe LoginResult.Failure
  }

  @Test
  fun `login should fail when username and email are not found`() {
    val useCase = fakeLoginUserUserUseCase()
    val result = useCase.execute("", "", validPassword)
    result shouldBe LoginResult.NotFound
  }

  @Test
  fun `login should fail when user is locked`() {
    val now = System.currentTimeMillis()
    val useCase = fakeLoginUserUserUseCase(
      credentialsRepository = mock {
        on { findById(any()) } doReturn UserCredentials(
          validUserId,
          hashedValidPassword,
          validSalt,
          lockedUntil = now + 1000L,
        )
      },
    )
    val result = useCase.execute(validEmail, "", validPassword)
    result shouldBe LoginResult.BlockedLogin
  }

  private val oneHour = 60 * 60 * 1000L
  private var now = 1_000_000L

  /** A use case on a movable clock, whose stored credentials start with [loginAttempts]. */
  private fun useCaseWithAttempts(loginAttempts: Int = 0, lockedUntil: Long = -1L) =
    fakeLoginUserUserUseCase(
      credentialsRepository = MemoryUserCredentialsRepositoryImpl().apply {
        save(
          UserCredentials(
            validUserId,
            hashedValidPassword,
            validSalt,
            loginAttempts = loginAttempts,
            lockedUntil = lockedUntil,
          ),
        )
      },
      timeProvider = { now },
    )

  private fun LoginUserUseCase.loginWith(password: String) = execute(validEmail, "", password)

  @Test
  fun `login should be locked for one hour by the third consecutive failure`() {
    val useCase = useCaseWithAttempts()

    useCase.loginWith("invalidPassword") shouldBe LoginResult.Failure
    useCase.loginWith("invalidPassword") shouldBe LoginResult.Failure
    useCase.loginWith("invalidPassword") shouldBe LoginResult.LockedUser

    now += oneHour - 1
    useCase.loginWith(validPassword) shouldBe LoginResult.BlockedLogin
  }

  @Test
  fun `login should work again when the lock expires`() {
    val useCase = useCaseWithAttempts()
    repeat(3) { useCase.loginWith("invalidPassword") }

    now += oneHour
    useCase.loginWith(validPassword) shouldBe LoginResult.Success(validId, validRole)
  }

  @Test
  fun `attempts during a lock should not extend it`() {
    val useCase = useCaseWithAttempts()
    repeat(3) { useCase.loginWith("invalidPassword") }

    now += oneHour / 2
    useCase.loginWith("invalidPassword") shouldBe LoginResult.BlockedLogin

    now += oneHour / 2
    useCase.loginWith(validPassword) shouldBe LoginResult.Success(validId, validRole)
  }

  @Test
  fun `failures should be counted from zero after a lock expires`() {
    val useCase = useCaseWithAttempts(loginAttempts = 3, lockedUntil = now)

    useCase.loginWith("invalidPassword") shouldBe LoginResult.Failure
    useCase.loginWith("invalidPassword") shouldBe LoginResult.Failure
    useCase.loginWith("invalidPassword") shouldBe LoginResult.LockedUser
  }
}
