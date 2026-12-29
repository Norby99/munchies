package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.commons.infrastructure.adapter.ErrorResponse
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.ProposalConflictException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.ProposalNotFoundException
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus
import io.micronaut.http.server.exceptions.ExceptionHandler
import jakarta.inject.Singleton

@Singleton
class ProposalNotFoundExceptionHandler :
  ExceptionHandler<ProposalNotFoundException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: ProposalNotFoundException,
  ): HttpResponse<ErrorResponse> = HttpResponse.status<ErrorResponse>(HttpStatus.NOT_FOUND)
    .body(ErrorResponse(exception.message ?: "Proposal not found", HttpStatus.NOT_FOUND.code))
}

@Singleton
class ProposalConflictExceptionHandler :
  ExceptionHandler<ProposalConflictException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: ProposalConflictException,
  ): HttpResponse<ErrorResponse> = HttpResponse.status<ErrorResponse>(HttpStatus.CONFLICT)
    .body(
      ErrorResponse(
        exception.message ?: "Not possible for this proposal any more",
        HttpStatus.CONFLICT.code,
      ),
    )
}
