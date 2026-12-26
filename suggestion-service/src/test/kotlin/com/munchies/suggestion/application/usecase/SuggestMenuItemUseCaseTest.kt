package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.command.SuggestMenuItemCommand
import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.model.Feedback
import com.munchies.suggestion.domain.model.FeedbackSignal
import com.munchies.suggestion.domain.model.MenuHash
import com.munchies.suggestion.domain.model.MenuItem
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.RestaurantId
import com.munchies.suggestion.domain.model.SuggestedMenuItem
import com.munchies.suggestion.domain.model.SuggestionConfidence
import com.munchies.suggestion.domain.model.SuggestionOutcome
import com.munchies.suggestion.domain.model.SuggestionRecord
import com.munchies.suggestion.domain.model.SuggestionRequest
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.SuggestionResponse
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.UserPreference
import com.munchies.suggestion.domain.port.RestaurantMenuProvider
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.RestaurantNotFound
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Success
import com.munchies.suggestion.domain.port.RestaurantMenuProvider.MenuResult.Companion.Unavailable
import com.munchies.suggestion.domain.port.SuggestionEngine
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.EmptySuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MalformedSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.MenuUnavailableSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.RestaurantNotFoundSuggestion
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.SuggestionSuccess
import com.munchies.suggestion.domain.port.SuggestionEngine.SuggestionResult.Companion.TimeoutSuggestion
import com.munchies.suggestion.domain.port.SuggestionRepository
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class SuggestMenuItemUseCaseTest {

  private val requestedAt = Instant.parse("2026-12-07T12:00:00Z")
  private val clock = Clock.fixed(requestedAt.plusMillis(1_500), ZoneOffset.UTC)
  private val descriptor = EngineDescriptor("gemini", "gemini-2.5-flash", "v1")

  private val command = SuggestMenuItemCommand(
    userId = "user-1",
    restaurantId = "restaurant-1",
    userPreferences = listOf("vegan"),
    suggestionId = "suggestion-1",
    requestedAt = requestedAt,
    attempt = 2,
  )

  private val menu = listOf(
    MenuItem(id = MenuItemId("item-1"), name = "Salad", description = "Green", price = 7.5),
  )

  private val response = SuggestionResponse(
    rationale = "test",
    confidence = SuggestionConfidence.HIGH,
    suggestedMenuItems = listOf(),
  )

  private val repository = mock<SuggestionRepository>()

  private fun engineReturning(result: SuggestionResult): SuggestionEngine = mock {
    on { suggest(any()) } doReturn result
    on { descriptor } doReturn descriptor
  }

  private fun menuProviderReturning(
    result: RestaurantMenuProvider.MenuResult,
  ): RestaurantMenuProvider = mock { on { getMenu(any()) } doReturn result }

  private fun useCase(engine: SuggestionEngine, menuProvider: RestaurantMenuProvider) =
    SuggestMenuItemUseCase(engine, menuProvider, repository, clock)

  private fun savedRecord(): SuggestionRecord {
    val captor = argumentCaptor<SuggestionRecord>()
    verify(repository).save(captor.capture())
    return captor.firstValue
  }

  @Test
  fun `execute fetches the menu and passes it to the engine`() {
    val menuProvider = menuProviderReturning(Success(menu))
    val engine = engineReturning(SuggestionSuccess(response))

    val result = useCase(engine, menuProvider).execute(command)

    result.shouldBeInstanceOf<SuggestionSuccess>().result shouldBe response
    verify(menuProvider).getMenu(RestaurantId("restaurant-1"))
    val captor = argumentCaptor<SuggestionRequest>()
    verify(engine).suggest(captor.capture())
    captor.firstValue.id shouldBe SuggestionRequestId("suggestion-1")
    captor.firstValue.user.value shouldBe "user-1"
    captor.firstValue.restaurantId shouldBe RestaurantId("restaurant-1")
    captor.firstValue.menu shouldBe menu
    captor.firstValue.userPreferences shouldBe listOf(UserPreference("vegan"))
  }

  @Test
  fun `execute records a successful suggestion`() {
    useCase(engineReturning(SuggestionSuccess(response)), menuProviderReturning(Success(menu)))
      .execute(command)

    savedRecord() shouldBe SuggestionRecord(
      id = SuggestionRequestId("suggestion-1"),
      userId = UserId("user-1"),
      restaurantId = RestaurantId("restaurant-1"),
      preferences = listOf(UserPreference("vegan")),
      menuHash = MenuHash.of(menu),
      engine = descriptor,
      outcome = SuggestionOutcome.SUCCESS,
      response = response,
      attempts = 2,
      latency = Duration.ofMillis(1_500),
      createdAt = requestedAt,
    )
  }

  @Test
  fun `execute records engine failures without a response`() {
    mapOf(
      EmptySuggestion to SuggestionOutcome.EMPTY,
      MalformedSuggestion to SuggestionOutcome.MALFORMED,
      TimeoutSuggestion to SuggestionOutcome.TIMEOUT,
    ).forEach { (result, outcome) ->
      val repository = mock<SuggestionRepository>()
      SuggestMenuItemUseCase(
        engineReturning(result),
        menuProviderReturning(Success(menu)),
        repository,
        clock,
      )
        .execute(command) shouldBe result

      val captor = argumentCaptor<SuggestionRecord>()
      verify(repository).save(captor.capture())
      captor.firstValue.outcome shouldBe outcome
      captor.firstValue.response.shouldBeNull()
      captor.firstValue.menuHash shouldBe MenuHash.of(menu)
    }
  }

  @Test
  fun `execute returns and records restaurant not found without calling the engine`() {
    val engine = engineReturning(SuggestionSuccess(response))

    useCase(engine, menuProviderReturning(RestaurantNotFound)).execute(command) shouldBe
      RestaurantNotFoundSuggestion

    verify(engine, never()).suggest(any())
    savedRecord().outcome shouldBe SuggestionOutcome.RESTAURANT_NOT_FOUND
    savedRecord().menuHash.shouldBeNull()
  }

  @Test
  fun `execute returns and records menu unavailable without calling the engine`() {
    val engine = engineReturning(SuggestionSuccess(response))

    useCase(
      engine,
      menuProviderReturning(Unavailable),
    ).execute(command) shouldBe MenuUnavailableSuggestion

    verify(engine, never()).suggest(any())
    savedRecord().outcome shouldBe SuggestionOutcome.MENU_UNAVAILABLE
    savedRecord().menuHash.shouldBeNull()
  }

  @Test
  fun `a failing repository does not change the result`() {
    val repository = mock<SuggestionRepository> {
      on { save(any()) } doThrow IllegalStateException("mongo is down")
    }

    SuggestMenuItemUseCase(
      engineReturning(SuggestionSuccess(response)),
      menuProviderReturning(Success(menu)),
      repository,
      clock,
    ).execute(command).shouldBeInstanceOf<SuggestionSuccess>().result shouldBe response
  }

  @Test
  fun `latency is never negative when the request time is ahead of the clock`() {
    useCase(engineReturning(SuggestionSuccess(response)), menuProviderReturning(Success(menu)))
      .execute(command.copy(requestedAt = clock.instant().plusSeconds(5)))

    savedRecord().latency shouldBe Duration.ZERO
  }

  /** A past suggestion of [items] at restaurant-1, liked as a whole [hoursAgo] hours ago. */
  private fun liked(id: String, hoursAgo: Long, vararg items: String) = SuggestionRecord(
    id = SuggestionRequestId(id),
    userId = UserId("user-1"),
    restaurantId = RestaurantId("restaurant-1"),
    preferences = emptyList(),
    menuHash = "old-menu",
    engine = descriptor,
    outcome = SuggestionOutcome.SUCCESS,
    response = response.copy(suggestedMenuItems = items.map { SuggestedMenuItem(it, "reason") }),
    attempts = 1,
    latency = Duration.ZERO,
    createdAt = requestedAt.minusSeconds(hoursAgo * 3_600),
    feedback = listOf(
      Feedback(FeedbackSignal.Accepted, itemId = null, submittedAt = requestedAt),
    ),
  )

  private fun sentRequest(engine: SuggestionEngine): SuggestionRequest {
    val captor = argumentCaptor<SuggestionRequest>()
    verify(engine).suggest(captor.capture())
    return captor.firstValue
  }

  @Test
  fun `execute passes the previously liked items still on the menu, newest first`() {
    val soup = MenuItem(id = MenuItemId("item-2"), name = "Soup", description = "Hot", price = 5.0)
    val repository = mock<SuggestionRepository> {
      on {
        findByUserAndRestaurant(UserId("user-1"), RestaurantId("restaurant-1"), limit = 50)
      } doReturn listOf(
        liked("newer", hoursAgo = 1, "item-2", "gone-from-menu"),
        liked("older", hoursAgo = 2, "item-1"),
      )
    }
    val engine = engineReturning(SuggestionSuccess(response))

    SuggestMenuItemUseCase(engine, menuProviderReturning(Success(menu + soup)), repository, clock)
      .execute(command)

    sentRequest(engine).previouslyLiked shouldBe listOf(soup, menu.single())
  }

  @Test
  fun `execute caps the previously liked items`() {
    val bigMenu = (1..5).map { MenuItem(MenuItemId("item-$it"), "Dish $it", "", 1.0) }
    val repository = mock<SuggestionRepository> {
      on { findByUserAndRestaurant(any(), any(), any()) } doReturn listOf(
        liked("r", hoursAgo = 1, *bigMenu.map { it.id.value }.toTypedArray()),
      )
    }
    val engine = engineReturning(SuggestionSuccess(response))

    SuggestMenuItemUseCase(
      engine,
      menuProviderReturning(Success(bigMenu)),
      repository,
      clock,
      maxPreviouslyLiked = 2,
    ).execute(command)

    sentRequest(engine).previouslyLiked shouldBe bigMenu.take(2)
  }

  @Test
  fun `execute suggests without history when reading it fails`() {
    val repository = mock<SuggestionRepository> {
      on { findByUserAndRestaurant(any(), any(), any()) } doThrow RuntimeException("mongo down")
    }
    val engine = engineReturning(SuggestionSuccess(response))

    val result = SuggestMenuItemUseCase(
      engine,
      menuProviderReturning(Success(menu)),
      repository,
      clock,
    )
      .execute(command)

    result.shouldBeInstanceOf<SuggestionSuccess>()
    sentRequest(engine).previouslyLiked.shouldBeEmpty()
  }
}
