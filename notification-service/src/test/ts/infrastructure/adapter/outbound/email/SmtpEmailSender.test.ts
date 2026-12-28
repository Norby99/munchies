import { createServer, type AddressInfo, type Server } from "node:net";
import { afterEach, describe, expect, it } from "vitest";
import {
  SmtpEmailSender,
  smtpOptionsFromEnv,
} from "@main/infrastructure/adapter/outbound/email/SmtpEmailSender";

const email = { to: "mario@example.com", subject: "Hello", text: "Some text" };

/** Against a minimal SMTP server, whose answer to the recipient (RCPT TO) each test chooses. */
describe("SmtpEmailSender", () => {
  let server: Server | undefined;
  let received: string;

  async function senderTo(recipientAnswer: string): Promise<SmtpEmailSender> {
    received = "";
    let inBody = false;
    server = createServer((socket) => {
      socket.write("220 test\r\n");
      socket.on("data", (chunk) => {
        const data = chunk.toString();
        received += data;
        if (inBody) {
          if (!received.endsWith("\r\n.\r\n")) return;
          inBody = false;
          socket.write("250 ok\r\n");
        } else if (data.startsWith("RCPT")) socket.write(`${recipientAnswer}\r\n`);
        else if (data.startsWith("DATA")) {
          inBody = true;
          socket.write("354 go on\r\n");
        } else socket.write("250 ok\r\n");
      });
      socket.on("error", () => {});
    });
    await new Promise<void>((resolve) => server!.listen(0, "127.0.0.1", resolve));
    const { port } = server.address() as AddressInfo;
    return new SmtpEmailSender({ host: "127.0.0.1", port, from: "Munchies <no-reply@munchies.local>" });
  }

  afterEach(() => {
    server?.close();
    server = undefined;
  });

  it("sends the email to its address", async () => {
    const sender = await senderTo("250 ok");

    expect(await sender.send(email)).toBe("SENT");
    expect(received).toContain("RCPT TO:<mario@example.com>");
    expect(received).toContain("From: Munchies <no-reply@munchies.local>");
    expect(received).toContain("Subject: Hello");
    expect(received).toContain("Some text");
  });

  it("reports an address refused for good", async () => {
    const sender = await senderTo("550 no such user");
    expect(await sender.send(email)).toBe("REJECTED");
  });

  it("fails on a temporary refusal, so that the email is tried again", async () => {
    const sender = await senderTo("451 try later");
    await expect(sender.send(email)).rejects.toThrow();
  });

  it("fails when the server cannot be reached", async () => {
    const sender = new SmtpEmailSender({ host: "127.0.0.1", port: 1, from: "a@b.c" });
    await expect(sender.send(email)).rejects.toThrow();
  });

  it("reads its options from the environment", () => {
    expect(smtpOptionsFromEnv({ SMTP_HOST: "mailpit", SMTP_PORT: "25", MAIL_FROM: "a@b.c" })).toEqual({
      host: "mailpit",
      port: 25,
      from: "a@b.c",
    });
    expect(smtpOptionsFromEnv({})).toMatchObject({ host: "localhost", port: 1025 });
  });
});
