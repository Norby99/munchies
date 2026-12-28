package com.munchies.user.domain.port

import com.munchies.user.domain.model.EmailVerificationKey
import com.munchies.user.domain.model.UserId

/** Outbound port that gets emails to the users. */
interface Mailer {
  /**
   * Sends [key] to the address it verifies.
   *
   * Best-effort: it never throws, since the account or the key it follows is already stored.
   */
  fun sendVerificationKey(userId: UserId, key: EmailVerificationKey)
}
