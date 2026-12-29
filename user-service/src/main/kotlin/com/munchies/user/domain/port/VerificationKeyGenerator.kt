package com.munchies.user.domain.port

import java.security.SecureRandom
import java.util.HexFormat

/**
 * Functional abstraction that supplies a new, unpredictable email verification key.
 */
typealias VerificationKeyGenerator = () -> String

private const val KEY_LENGTH_IN_BYTES = 32

/**
 * Returns a generator of random hexadecimal keys.
 */
fun defaultVerificationKeyGenerator(): VerificationKeyGenerator {
  val random = SecureRandom()
  return {
    HexFormat.of().formatHex(ByteArray(KEY_LENGTH_IN_BYTES).also { random.nextBytes(it) })
  }
}
