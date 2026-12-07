package com.munchies.suggestion.domain.model

import com.munchies.commons.UUIDEntityId

/** Id of the user a suggestion is made for. */
data class UserId(override val value: String) : UUIDEntityId(value)
