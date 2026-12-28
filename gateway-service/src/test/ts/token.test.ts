import "./setup-env";
import { describe, it, expect, beforeEach, afterEach, vi } from "vitest";
import "../../main/ts/infrastructure/adapter/middleware/auth";
import { getTokenRepository, MemoryTokenRepository } from "../../main/ts/infrastructure/adapter/outbound/token-repository";
import { AuthTokenProvider, AuthTokenDecoder } from "../../main/ts/infrastructure/adapter/middleware/token";
import {
  AuthRole,
  UUIDEntityId,
  GenerateTokenSuccess,
  GenerateTokenFailure,
  DecodedTokenSuccess,
  DecodedTokenFailure,
  ID_CLAIM,
  ROLE_CLAIM,
} from "munchies-commons/kotlin/commons-modules";
import jwt from "jsonwebtoken";

describe("MemoryTokenRepository", () => {
  afterEach(() => vi.useRealTimers());

  it("knows only the tokens that were revoked", () => {
    const repo = new MemoryTokenRepository();

    repo.revoke("closed", new Date(Date.now() + 1000));

    expect(repo.isRevoked("closed")).toBe(true);
    expect(repo.isRevoked("open")).toBe(false);
  });

  it("forgets the expired tokens on the next logout", () => {
    vi.useFakeTimers();
    const repo = new MemoryTokenRepository();
    repo.revoke("short", new Date(Date.now() + 1000));
    repo.revoke("long", new Date(Date.now() + 5000));

    vi.advanceTimersByTime(2000);
    repo.revoke("new", new Date(Date.now() + 1000));

    expect(repo.isRevoked("short")).toBe(false);
    expect(repo.isRevoked("long")).toBe(true);
  });
});

describe("AuthTokenProvider & AuthTokenDecoder", () => {
  const originalSecret = process.env.JWT_SECRET;
  const testSecret = "my-test-secret-key-12345";

  beforeEach(() => {
    process.env.JWT_SECRET = testSecret;
  });

  afterEach(() => {
    vi.restoreAllMocks();
    if (originalSecret !== undefined) {
      process.env.JWT_SECRET = originalSecret;
    } else {
      delete process.env.JWT_SECRET;
    }
  });

  it("fails to generate token when secret is missing", () => {
    delete process.env.JWT_SECRET;
    const provider = new AuthTokenProvider();
    const result = provider.generateToken(new UUIDEntityId("123e4567-e89b-12d3-a456-426614174000"), AuthRole.CUSTOMER);
    expect(result).toBeInstanceOf(GenerateTokenFailure);
  });

  it("successfully generates and validates token", () => {
    const provider = new AuthTokenProvider();
    const decoder = new AuthTokenDecoder();
    const userId = "123e4567-e89b-12d3-a456-426614174000";

    const genResult = provider.generateToken(new UUIDEntityId(userId), AuthRole.CUSTOMER);
    expect(genResult).toBeInstanceOf(GenerateTokenSuccess);
    const token = (genResult as GenerateTokenSuccess).token;

    const decodeResult = decoder.validateAndDecodeToken(token);
    expect(decodeResult).toBeInstanceOf(DecodedTokenSuccess);
    const success = decodeResult as DecodedTokenSuccess;
    expect(success.id).toBe(userId);
    expect(success.role).toBe(AuthRole.CUSTOMER);
  });

  const newToken = () => {
    const user = new UUIDEntityId("123e4567-e89b-12d3-a456-426614174001");
    return (new AuthTokenProvider().generateToken(user, AuthRole.CUSTOMER) as GenerateTokenSuccess).token;
  };

  it("gives two logins of the same user in the same second separate sessions", () => {
    const [phone, laptop] = [newToken(), newToken()];

    new AuthTokenProvider().revokeToken(phone);

    const decoder = new AuthTokenDecoder();
    expect(decoder.validateAndDecodeToken(phone)).toBeInstanceOf(DecodedTokenFailure);
    expect(decoder.validateAndDecodeToken(laptop)).toBeInstanceOf(DecodedTokenSuccess);
  });

  it("remembers a revoked token until it expires", () => {
    const revoke = vi.spyOn(getTokenRepository(), "revoke");
    const token = newToken();
    const { jti, exp } = jwt.decode(token) as jwt.JwtPayload;

    new AuthTokenProvider().revokeToken(token);

    expect(revoke).toHaveBeenCalledWith(jti, new Date(exp! * 1000));
  });

  it("does not revoke a token it did not sign", () => {
    const forged = jwt.sign({ jti: "someone-else", exp: 9999999999 }, "another-secret");

    expect(() => new AuthTokenProvider().revokeToken(forged)).toThrow();
  });

  it("does not revoke when the secret is missing", () => {
    delete process.env.JWT_SECRET;
    expect(() => new AuthTokenProvider().revokeToken("dummy-token")).toThrow();
  });

  it("refuses a token that no logout could revoke", () => {
    const claims = { sub: "user-1", [ID_CLAIM]: "user-1", [ROLE_CLAIM]: "CUSTOMER" };

    const result = new AuthTokenDecoder().validateAndDecodeToken(jwt.sign(claims, testSecret));

    expect(result).toBeInstanceOf(DecodedTokenFailure);
  });

  it("fails to decode when secret is missing", () => {
    delete process.env.JWT_SECRET;
    const decoder = new AuthTokenDecoder();
    const result = decoder.validateAndDecodeToken("dummy-token");
    expect(result).toBeInstanceOf(DecodedTokenFailure);
  });

  it("fails to decode when token is malformed or signature invalid", () => {
    const decoder = new AuthTokenDecoder();
    const result = decoder.validateAndDecodeToken("invalid.token.here");
    expect(result).toBeInstanceOf(DecodedTokenFailure);
  });

  it("fails to decode when required claims are missing", () => {
    const decoder = new AuthTokenDecoder();
    // sign a token without ID_CLAIM or ROLE_CLAIM
    const tokenWithoutClaims = jwt.sign({ sub: "user-1" }, testSecret);
    const result = decoder.validateAndDecodeToken(tokenWithoutClaims);
    expect(result).toBeInstanceOf(DecodedTokenFailure);

    // token with only ID_CLAIM
    const tokenWithOnlyId = jwt.sign({ sub: "user-1", [ID_CLAIM]: "user-1" }, testSecret);
    const result2 = decoder.validateAndDecodeToken(tokenWithOnlyId);
    expect(result2).toBeInstanceOf(DecodedTokenFailure);
  });
});
