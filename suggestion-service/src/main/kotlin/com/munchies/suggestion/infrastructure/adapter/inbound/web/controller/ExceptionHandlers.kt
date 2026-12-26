package com.munchies.suggestion.infrastructure.adapter.inbound.web.controller

import com.munchies.commons.domain.port.ValidationException
import com.munchies.commons.infrastructure.adapter.ErrorResponse
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.EngineTimeoutException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.FactoryException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.MalformedResponseException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.MenuUnavailableException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.NothingToRateException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.RestaurantNotFoundException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.SuggestionNotFoundException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.UnexpectedException
import com.munchies.suggestion.infrastructure.adapter.inbound.web.controller.exception.UnknownSuggestedItemException
import io.micronaut.http.HttpRequest
import io.micronaut.http.HttpResponse
import io.micronaut.http.HttpStatus
import io.micronaut.http.server.exceptions.ExceptionHandler
import jakarta.inject.Singleton

@Singleton
class EngineTimeoutExceptionHandler :
  ExceptionHandler<EngineTimeoutException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: EngineTimeoutException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.INTERNAL_SERVER_ERROR)
      .body(
        ErrorResponse(
          result = exception.message ?: "Engine timed out",
          code = HttpStatus.INTERNAL_SERVER_ERROR.code,
        ),
      )
  }
}

@Singleton
class MalformedResponseExceptionHandler :
  ExceptionHandler<MalformedResponseException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: MalformedResponseException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.UNPROCESSABLE_ENTITY)
      .body(
        ErrorResponse(
          result = exception.message ?: "Malformed response",
          code = HttpStatus.UNPROCESSABLE_ENTITY.code,
        ),
      )
  }
}

@Singleton
class ValidationExceptionHandler :
  ExceptionHandler<ValidationException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: ValidationException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.BAD_REQUEST)
      .body(
        ErrorResponse(
          result = exception.message ?: "Request validation failed",
          code = HttpStatus.BAD_REQUEST.code,
        ),
      )
  }
}

@Singleton
class FactoryExceptionHandler :
  ExceptionHandler<FactoryException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: FactoryException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.BAD_REQUEST)
      .body(
        ErrorResponse(
          result = exception.message ?: "Factory validation failed",
          code = HttpStatus.BAD_REQUEST.code,
        ),
      )
  }
}

@Singleton
class UnexpectedExceptionHandler :
  ExceptionHandler<UnexpectedException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: UnexpectedException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.INTERNAL_SERVER_ERROR)
      .body(
        ErrorResponse(
          result = exception.message ?: "Unexpected result",
          code = HttpStatus.INTERNAL_SERVER_ERROR.code,
        ),
      )
  }
}

@Singleton
class RestaurantNotFoundExceptionHandler :
  ExceptionHandler<RestaurantNotFoundException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: RestaurantNotFoundException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.NOT_FOUND)
      .body(
        ErrorResponse(
          result = exception.message ?: "Restaurant not found",
          code = HttpStatus.NOT_FOUND.code,
        ),
      )
  }
}

@Singleton
class MenuUnavailableExceptionHandler :
  ExceptionHandler<MenuUnavailableException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: MenuUnavailableException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.BAD_GATEWAY)
      .body(
        ErrorResponse(
          result = exception.message ?: "Menu unavailable",
          code = HttpStatus.BAD_GATEWAY.code,
        ),
      )
  }
}

@Singleton
class SuggestionNotFoundExceptionHandler :
  ExceptionHandler<SuggestionNotFoundException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: SuggestionNotFoundException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.NOT_FOUND)
      .body(
        ErrorResponse(
          result = exception.message ?: "Suggestion not found",
          code = HttpStatus.NOT_FOUND.code,
        ),
      )
  }
}

@Singleton
class NothingToRateExceptionHandler :
  ExceptionHandler<NothingToRateException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: NothingToRateException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.CONFLICT)
      .body(
        ErrorResponse(
          result = exception.message ?: "Nothing to rate",
          code = HttpStatus.CONFLICT.code,
        ),
      )
  }
}

@Singleton
class UnknownSuggestedItemExceptionHandler :
  ExceptionHandler<UnknownSuggestedItemException, HttpResponse<ErrorResponse>> {
  override fun handle(
    request: HttpRequest<*>,
    exception: UnknownSuggestedItemException,
  ): HttpResponse<ErrorResponse> {
    return HttpResponse.status<ErrorResponse>(HttpStatus.UNPROCESSABLE_ENTITY)
      .body(
        ErrorResponse(
          result = exception.message ?: "Item was not suggested",
          code = HttpStatus.UNPROCESSABLE_ENTITY.code,
        ),
      )
  }
}
