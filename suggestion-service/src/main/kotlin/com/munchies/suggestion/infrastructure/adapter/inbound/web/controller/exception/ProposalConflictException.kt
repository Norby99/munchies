package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception

import io.micronaut.serde.annotation.Serdeable

/** The proposal exists, but what it has become does not allow the request. */
@Serdeable
class ProposalConflictException(msg: String) : Throwable(msg)
