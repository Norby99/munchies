package com.munchies.user.domain.model

import com.munchies.commons.Entity

/**
 * Represents the credentials of a user in the domain model.
 *
 * @property id The unique identifier for the user, represented as a UserId.
 * @property passwordHash The hashed password of the user, used for authentication.
 * @property salt The cryptographic salt used during password hashing for added security.
 * @property loginAttempts The number of failed login attempts. Defaults to 0.
 * @property lockedUntil The timestamp (in milliseconds) until which the account is locked.
 * Defaults to -1L, indicating no lock.
 * @property lastLogin The timestamp (in milliseconds) of the user's last successful login.
 * Defaults to 0L.
 * @property emailKey The key that verifies the user's email address, or null when none is pending.
 */
data class UserCredentials(
  override val id: UserId,
  val passwordHash: String,
  val salt: String,
  val loginAttempts: Int = 0,
  val lockedUntil: Long = -1L,
  val lastLogin: Long = 0L,
  val emailKey: EmailVerificationKey? = null,
) : Entity<UserId>(id = id) {

  fun isLocked(now: Long): Boolean = lockedUntil > now

  /**
   * Records a wrong password. The [MAXIMUM_LOGIN_ATTEMPTS]th consecutive one locks the account until
   * [lockExpiry].
   *
   * Call it only while the account is not locked: a full counter then belongs to a lock that has
   * expired, so counting starts again.
   */
  fun withFailedAttempt(lockExpiry: Long): UserCredentials {
    val previousAttempts = if (loginAttempts >= MAXIMUM_LOGIN_ATTEMPTS) 0 else loginAttempts
    val attempts = previousAttempts + 1
    return copy(
      loginAttempts = attempts,
      lockedUntil = if (attempts >= MAXIMUM_LOGIN_ATTEMPTS) lockExpiry else lockedUntil,
    )
  }

  companion object {
    const val MAXIMUM_LOGIN_ATTEMPTS = 3
  }
}
