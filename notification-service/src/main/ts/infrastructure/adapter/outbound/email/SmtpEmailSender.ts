import { createTransport } from "nodemailer";
import type { Email, EmailSender } from "@main/domain/port/EmailSender";

const TIMEOUT_MS = 10_000;

export interface SmtpOptions {
  host: string;
  port: number;
  /** The sender the users see, e.g. `Munchies <no-reply@munchies.local>`. */
  from: string;
}

/** Where to send, from the environment. The defaults are for a service run outside the containers. */
export function smtpOptionsFromEnv(env: NodeJS.ProcessEnv = process.env): SmtpOptions {
  return {
    host: env.SMTP_HOST || "localhost",
    port: Number(env.SMTP_PORT || 1025),
    from: env.MAIL_FROM || "Munchies <no-reply@munchies.local>",
  };
}

/**
 * Sends over SMTP to Mailpit, which shows the emails in its inbox and can forward them to a real
 * provider (see docs/email.md). It runs next to this service, so the connection has no credentials
 * and no encryption: the ones of the provider are only known to Mailpit.
 */
export class SmtpEmailSender implements EmailSender {
  private readonly transport;

  constructor(private readonly options: SmtpOptions) {
    this.transport = createTransport({
      host: options.host,
      port: options.port,
      connectionTimeout: TIMEOUT_MS,
      greetingTimeout: TIMEOUT_MS,
      socketTimeout: TIMEOUT_MS,
    });
  }

  async send({ to, subject, text }: Email): Promise<"SENT" | "REJECTED"> {
    try {
      // As an object, the address is never parsed as a list of several ones.
      await this.transport.sendMail({ from: this.options.from, to: { name: "", address: to }, subject, text });
      return "SENT";
    } catch (err) {
      if (isPermanent(err as SmtpError)) return "REJECTED";
      throw err;
    }
  }
}

interface SmtpError {
  code?: string;
  responseCode?: number;
}

/** SMTP answers 5xx for good and 4xx for now; without an answer, only a bad address is for good. */
function isPermanent({ code, responseCode }: SmtpError): boolean {
  return responseCode === undefined ? code === "EENVELOPE" : responseCode >= 500;
}
