package com.munchies.user.infrastructure.adapter.outbound.kafka

import com.munchies.user.infrastructure.adapter.outbound.notification.UserEmailConfirmationNotificationInfo
import io.micronaut.configuration.kafka.annotation.KafkaClient
import io.micronaut.configuration.kafka.annotation.Topic
import io.micronaut.serde.annotation.SerdeImport
import java.util.concurrent.CompletableFuture
import org.apache.kafka.clients.producer.RecordMetadata

/**
 * Kafka client used to publish the email verification keys that notification-service sends.
 *
 * It is asynchronous, so that the user does not wait for the broker. Finding the broker still
 * blocks the caller, by default for a minute if it is down: hence the shorter limit.
 */
@SerdeImport
@KafkaClient(maxBlock = "2s")
interface EmailConfirmationClient {
  @Topic(UserEmailConfirmationNotificationInfo.USER_EMAIL_CONFIRMATION_TOPIC)
  fun sendKey(notification: String): CompletableFuture<RecordMetadata>
}
