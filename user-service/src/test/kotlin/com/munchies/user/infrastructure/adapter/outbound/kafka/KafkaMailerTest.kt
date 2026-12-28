package com.munchies.user.infrastructure.adapter.outbound.kafka

import com.munchies.user.domain.model.EmailVerificationKey
import com.munchies.user.domain.model.UserId
import com.munchies.user.infrastructure.adapter.outbound.notification.UserEmailConfirmationNotification
import com.munchies.user.infrastructure.adapter.outbound.notification.userEmailConfirmationNotificationFromJson
import io.kotest.assertions.throwables.shouldNotThrowAny
import io.kotest.matchers.shouldBe
import java.util.concurrent.CompletableFuture
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class KafkaMailerTest {
  private val key = EmailVerificationKey.issue("key", "mario@example.com", now = 0)

  @Test
  fun `the event should carry everything needed to write the email`() {
    val client = mock<EmailConfirmationClient> {
      on { sendKey(any()) } doReturn CompletableFuture()
    }

    KafkaMailer(client).sendVerificationKey(UserId("user-id"), key)

    val event = argumentCaptor<String>()
    verify(client).sendKey(event.capture())
    userEmailConfirmationNotificationFromJson(event.firstValue) shouldBe
      UserEmailConfirmationNotification("user-id", "key", "mario@example.com")
  }

  @Test
  fun `a broker failure should not reach the caller`() {
    val client = mock<EmailConfirmationClient> {
      on { sendKey(any()) } doAnswer { error("broker down") }
    }

    shouldNotThrowAny { KafkaMailer(client).sendVerificationKey(UserId("user-id"), key) }
  }
}
