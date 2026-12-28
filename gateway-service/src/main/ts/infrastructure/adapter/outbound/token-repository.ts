/** The sessions closed by a logout, kept until their token would have expired anyway. */
export interface TokenRepository {
  isRevoked(tokenId: string): boolean;
  revoke(tokenId: string, expiresAt: Date): void;
}

/**
 * Known only to this process: a logout is not seen by the other replicas of the gateway, and is
 * forgotten on restart.
 */
export class MemoryTokenRepository implements TokenRepository {
  private readonly expiryById = new Map<string, number>();

  isRevoked(tokenId: string): boolean {
    return this.expiryById.has(tokenId);
  }

  revoke(tokenId: string, expiresAt: Date): void {
    this.forgetExpired();
    this.expiryById.set(tokenId, expiresAt.getTime());
  }

  /** An expired token is refused anyway: dropping it keeps the map from growing forever. */
  private forgetExpired(): void {
    const now = Date.now();
    for (const [tokenId, expiry] of this.expiryById) {
      if (expiry <= now) this.expiryById.delete(tokenId);
    }
  }
}

const repository = new MemoryTokenRepository();

export function getTokenRepository(): TokenRepository {
  return repository;
}
