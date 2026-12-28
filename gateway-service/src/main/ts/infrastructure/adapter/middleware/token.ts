import {
  TokenProvider,
  UUIDEntityId,
  GenerateTokenResult,
  GenerateTokenSuccess,
  GenerateTokenFailure,
  TokenDecoder,
  DecodedTokenSuccess,
  DecodedTokenFailure,
  DecodedTokenResult,
  ID_CLAIM,
  ROLE_CLAIM,
  AuthRole,
} from "munchies-commons/kotlin/commons-modules";

interface TokenClaims {
  sub: string;
  [ID_CLAIM]: string;
  [ROLE_CLAIM]: string;
  exp: number;
  /** Identifies this session, so that logging out can revoke it. */
  jti: string;
  iat?: number;
}
import { randomUUID } from "node:crypto";
import jwt from "jsonwebtoken";
import { getTokenRepository } from "../outbound/token-repository";
import { parseAuthRoleString } from "./auth";

export class AuthTokenProvider extends TokenProvider {
  private readonly secret: string | undefined = process.env.JWT_SECRET;
  generateToken(id: UUIDEntityId, role: AuthRole): GenerateTokenResult {
    if (!this.secret) return new GenerateTokenFailure("Secret is missing");
    const nowSeconds = Math.floor(Date.now() / 1000);
    const expSeconds = nowSeconds + 60 * 60 * 24 * 7;

    const payload: TokenClaims = {
      sub: id.value,
      [ID_CLAIM]: id.value,
      [ROLE_CLAIM]: role.name,
      exp: expSeconds,
      iat: nowSeconds,
      jti: randomUUID(),
    };

    return new GenerateTokenSuccess(jwt.sign(payload, this.secret));
  }

  /** Closes the session of a token. Throws if the token is not valid. */
  revokeToken(token: string): void {
    if (!this.secret) throw new Error("Secret is missing");
    const { jti, exp } = jwt.verify(token, this.secret) as TokenClaims;
    getTokenRepository().revoke(jti, new Date(exp * 1000));
  }
}

export class AuthTokenDecoder extends TokenDecoder {
  private readonly secret: string | undefined = process.env.JWT_SECRET;

  validateAndDecodeToken(token: string): DecodedTokenResult {
    if (!this.secret) return new DecodedTokenFailure("Absent secret");
    try {
      const decoded = jwt.verify(token, this.secret) as TokenClaims;

      for (const claim of [ID_CLAIM, ROLE_CLAIM, "jti"]) {
        if (!(claim in decoded)) {
          return new DecodedTokenFailure("Not all claims are present");
        }
      }
      if (getTokenRepository().isRevoked(decoded.jti))
        return new DecodedTokenFailure("Session closed");
      return new DecodedTokenSuccess(
        decoded[ID_CLAIM]!!?.toString(),
        parseAuthRoleString(decoded[ROLE_CLAIM]!!.toString())
      );
    } catch (e: any) {
      return new DecodedTokenFailure("error: " + e);
    }
  }
}
