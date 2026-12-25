package com.munchies.user.application.usecase

import com.munchies.user.application.port.inbound.VerifyUserEmail.Companion.VerifyUserEmailResult.ConfirmedEmail
import com.munchies.user.application.port.inbound.VerifyUserEmail.Companion.VerifyUserEmailResult.InvalidRequest
import com.munchies.user.application.port.inbound.VerifyUserEmail.Companion.VerifyUserEmailResult.KeyReissued
import com.munchies.user.domain.model.*
import com.munchies.user.domain.port.Mailer
import com.munchies.user.domain.port.Mailer.Companion.MailerResult.MailSent
import com.munchies.user.infrastructure.adapter.outbound.memory.MemoryUserCredentialsRepositoryImpl
import com.munchies.user.infrastructure.adapter.outbound.memory.MemoryUserRepositoryImpl
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*

class VerifyUserEmailUseCaseTest {
  private val userId = UserId()
  private val address = "email"
  private var now = 1_000_000L
  private val oneDay = 24 * 60 * 60 * 1000L

  private val users = MemoryUserRepositoryImpl().apply { save(userWith(Email(address))) }
  private val credentials = MemoryUserCredentialsRepositoryImpl()
  private val mailer = mock<Mailer> { on { sendMail(any(), any()) } doReturn MailSent }
  private val useCase = VerifyUserEmailUseCase(users, credentials, mailer, { now }, { "newKey" })

  private fun userWith(email: Email) =
    exampleUser.update(userId, exampleUser.profile.copy(email = email))

  private fun pendingKey(key: EmailVerificationKey?) =
    credentials.save(UserCredentials(userId, "hash", "salt", emailKey = key))

  private fun isVerified() = users.findById(userId)!!.profile.email.isVerified

  @Test
  fun `execute should return invalid request when user doesnt exist`() {
    useCase.execute("missing", "key") shouldBe InvalidRequest
    verifyNoInteractions(mailer)
  }

  @Test
  fun `execute should return invalid request when otk doesnt match`() {
    pendingKey(EmailVerificationKey.issue("key", address, now))

    useCase.execute(userId.value, "wrong") shouldBe InvalidRequest

    isVerified() shouldBe false
    verifyNoInteractions(mailer)
    // The mistake does not consume the key.
    useCase.execute(userId.value, "key") shouldBe ConfirmedEmail
  }

  @Test
  fun `execute should confirm the email once when otk matches`() {
    pendingKey(EmailVerificationKey.issue("key", address, now))
    now += oneDay - 1

    useCase.execute(userId.value, "key") shouldBe ConfirmedEmail

    isVerified() shouldBe true
    credentials.findById(userId)!!.emailKey shouldBe null
    useCase.execute(userId.value, "key") shouldBe InvalidRequest
  }

  @Test
  fun `execute should send a new key when the pending one has expired`() {
    pendingKey(EmailVerificationKey.issue("key", address, now))
    now += oneDay

    useCase.execute(userId.value, "key") shouldBe KeyReissued

    isVerified() shouldBe false
    verify(mailer).sendMail(eq(address), argThat { contains("newKey") })
    useCase.execute(userId.value, "newKey") shouldBe ConfirmedEmail
  }

  @Test
  fun `execute should refuse a key sent to a previous address`() {
    pendingKey(EmailVerificationKey.issue("key", address, now))
    users.update(userWith(Email("other")))

    useCase.execute(userId.value, "key") shouldBe KeyReissued

    isVerified() shouldBe false
    verify(mailer).sendMail(eq("other"), any())
  }

  @Test
  fun `execute should send a key to users registered before keys were stored`() {
    pendingKey(null)

    useCase.execute(userId.value, "anything") shouldBe KeyReissued
    useCase.execute(userId.value, "newKey") shouldBe ConfirmedEmail
  }
}
