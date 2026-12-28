import { readFileSync } from "node:fs";

/** Certificate chain and private key of the server, in PEM format. */
export interface TlsOptions {
  cert: Buffer;
  key: Buffer;
}

/**
 * Reads the server certificate from the files in `TLS_CERT_FILE` and `TLS_KEY_FILE`.
 *
 * Without them the gateway serves plain HTTP, so local runs and tests need no certificate. With
 * only one of them, or with a file that cannot be read, it refuses to start: falling back to HTTP
 * would silently send credentials in clear.
 *
 * @returns the certificate and key, or undefined when TLS is not configured.
 */
export function readTlsOptions(env: NodeJS.ProcessEnv = process.env): TlsOptions | undefined {
  const { TLS_CERT_FILE: certFile, TLS_KEY_FILE: keyFile } = env;
  if (!certFile && !keyFile) {
    return undefined;
  }
  if (!certFile || !keyFile) {
    throw new Error("TLS_CERT_FILE and TLS_KEY_FILE must be set together");
  }
  return { cert: readFileSync(certFile), key: readFileSync(keyFile) };
}
