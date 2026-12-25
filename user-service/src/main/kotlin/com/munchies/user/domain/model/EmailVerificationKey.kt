package com.munchies.user.domain.model

/**
 * One-time key proving that a user can read the mail sent to [address].
 *
 * @property value The random key sent to the user.
 * @property address The address it was sent to: it proves nothing about any other address.
 * @property expiresAt The timestamp (in milliseconds) from which the key is refused.
 */
data class EmailVerificationKey(
  val value: String,
  val address: String,
  val expiresAt: Long,
) {
  fun isUsable(currentAddress: String, now: Long): Boolean =
    address == currentAddress && now < expiresAt

  companion object {
    private const val VALIDITY_IN_MILLISECONDS = 24 * 60 * 60 * 1000L

    fun issue(value: String, address: String, now: Long): EmailVerificationKey =
      EmailVerificationKey(value, address, expiresAt = now + VALIDITY_IN_MILLISECONDS)
  }
}
