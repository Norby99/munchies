package com.munchies.suggestion.application.port.inbound

import com.munchies.suggestion.application.port.inbound.command.SubmitFeedbackCommand

/** Use case: a user gives feedback on a suggestion they received. */
interface SubmitFeedback {
  fun execute(command: SubmitFeedbackCommand): Result

  /**
   * - `Recorded`: the feedback was appended to the suggestion's record.
   * - `SuggestionNotFound`: no suggestion with that id belongs to the user. A suggestion of another
   *   user is reported the same way, so ids of other users' suggestions cannot be probed.
   * - `NothingToRate`: the suggestion request failed, so there is nothing to give feedback on.
   * - `UnknownItem`: the item was not among the suggested ones.
   */
  sealed interface Result {
    data object Recorded : Result

    data object SuggestionNotFound : Result

    data object NothingToRate : Result

    data object UnknownItem : Result
  }
}
