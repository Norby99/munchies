package com.munchies.suggestion.application.usecase

import com.munchies.suggestion.application.port.inbound.SubmitFeedback
import com.munchies.suggestion.application.port.inbound.SubmitFeedback.Result
import com.munchies.suggestion.application.port.inbound.command.SubmitFeedbackCommand
import com.munchies.suggestion.domain.model.Feedback
import com.munchies.suggestion.domain.model.MenuItemId
import com.munchies.suggestion.domain.model.SuggestionRecord.FeedbackResult
import com.munchies.suggestion.domain.model.SuggestionRequestId
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.port.SuggestionRepository
import java.time.Clock

/**
 * Appends the user's feedback to the record of the suggestion. The rules (owner only, successful
 * suggestions only, suggested items only) are the record's: see
 * [com.munchies.suggestion.domain.model.SuggestionRecord.addFeedback].
 */
class SubmitFeedbackUseCase(
  val repository: SuggestionRepository,
  private val clock: Clock = Clock.systemUTC(),
) : SubmitFeedback {

  override fun execute(command: SubmitFeedbackCommand): Result {
    val record = repository.findById(SuggestionRequestId(command.suggestionId))
      ?: return Result.SuggestionNotFound
    val feedback = Feedback(
      signal = command.signal,
      itemId = command.itemId?.let { MenuItemId(it) },
      submittedAt = clock.instant(),
    )
    return when (val added = record.addFeedback(UserId(command.userId), feedback)) {
      is FeedbackResult.Added -> {
        repository.update(added.record)
        Result.Recorded
      }
      FeedbackResult.NotOwner -> Result.SuggestionNotFound
      FeedbackResult.NothingToRate -> Result.NothingToRate
      FeedbackResult.UnknownItem -> Result.UnknownItem
    }
  }
}
