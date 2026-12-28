import { afterEach, beforeEach, describe, expect, it } from "vitest";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { readTlsOptions } from "../../main/ts/infrastructure/adapter/middleware/tls";

describe("readTlsOptions", () => {
  let dir: string;
  let certFile: string;
  let keyFile: string;

  beforeEach(() => {
    dir = mkdtempSync(join(tmpdir(), "gateway-tls-"));
    certFile = join(dir, "tls.crt");
    keyFile = join(dir, "tls.key");
    writeFileSync(certFile, "certificate");
    writeFileSync(keyFile, "key");
  });

  afterEach(() => rmSync(dir, { recursive: true }));

  it("leaves TLS off when nothing is configured", () => {
    expect(readTlsOptions({})).toBeUndefined();
  });

  it("reads the certificate and the key", () => {
    const options = readTlsOptions({ TLS_CERT_FILE: certFile, TLS_KEY_FILE: keyFile });

    expect(options?.cert.toString()).toBe("certificate");
    expect(options?.key.toString()).toBe("key");
  });

  it("refuses a partial configuration instead of falling back to HTTP", () => {
    expect(() => readTlsOptions({ TLS_CERT_FILE: certFile })).toThrow("must be set together");
    expect(() => readTlsOptions({ TLS_KEY_FILE: keyFile })).toThrow("must be set together");
  });

  it("fails when a file is missing", () => {
    expect(() =>
      readTlsOptions({ TLS_CERT_FILE: join(dir, "missing.crt"), TLS_KEY_FILE: keyFile })
    ).toThrow("ENOENT");
  });
});
