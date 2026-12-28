import {
  _UserEmailConfirmationNotification,
  _UserEmailConfirmationNotificationObserver,
  getUserEmailConfirmationNotificationFromJson,
} from "@main/domain/external-modules";
import { NotificationController } from "@main/infrastructure/adapter/inbound/web/controller/controller";
import { Kafka, Consumer } from "kafkajs";
import { logger } from "@main/infrastructure/adapter/outbound/logging/logger";

/**
 * Kafka consumer for the user email-confirmation topic. Parses incoming
 * messages and forwards them to the shared {@link NotificationController}.
 */
export class KafkaUserEmailConfirmationNotificationConsumer extends _UserEmailConfirmationNotificationObserver {
  private consumer: Consumer;
  private topic: string;

  constructor(
    kafka: Kafka,
    topic: string,
    groupId: string,
    private readonly controller: NotificationController
  ) {
    super();
    this.consumer = kafka.consumer({ groupId });
    this.topic = topic;
  }

  async connect() {
    await this.consumer.connect();
    await this.consumer.subscribe({ topic: this.topic, fromBeginning: true });
  }

  async disconnect() {
    await this.consumer.disconnect();
  }

  async run() {
    await this.consumer.run({
      eachMessage: async ({ message }) => {
        if (!message.value) return;
        let event: _UserEmailConfirmationNotification;
        try {
          event = getUserEmailConfirmationNotificationFromJson(message.value.toString());
        } catch {
          // Without the error, whose message quotes the event and so the verification key.
          logger.error("Failed to parse UserEmailConfirmationNotification message");
          return;
        }
        // Awaited, so that a failure reaches Kafka and the event is delivered again.
        await this.update(event);
      },
    });
  }

  override async update(event: _UserEmailConfirmationNotification): Promise<void> {
    await this.controller.handleUserEmailConfirmation(event);
  }
}
