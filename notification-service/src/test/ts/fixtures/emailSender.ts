import { vi } from "vitest";

/** An EmailSender that records the emails instead of sending them. */
export function fakeEmailSender() {
  return { send: vi.fn().mockResolvedValue("SENT") };
}
