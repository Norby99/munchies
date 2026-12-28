/** An email in plain text, to one address. */
export interface Email {
  to: string;
  subject: string;
  text: string;
}

/**
 * Outbound port of the "produce" step for the users who are not connected, so that a live
 * notification (see LiveNotifier) could not reach them.
 *
 * Implementations must not block (see the `event-driven` skill): they are called from the Kafka
 * message handlers.
 */
export interface EmailSender {
  /**
   * Hands the email over for delivery. `REJECTED` means that trying again is useless, e.g. the
   * address does not exist; it rejects when the email could not be handed over now.
   */
  send(email: Email): Promise<"SENT" | "REJECTED">;
}
