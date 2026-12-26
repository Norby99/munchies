package com.munchies.suggestion.infrastructure.adapter.outbound.llm.engine

import com.munchies.suggestion.domain.model.EngineDescriptor
import com.munchies.suggestion.domain.port.Codec
import com.munchies.suggestion.domain.port.JsonParser
import com.munchies.suggestion.infrastructure.adapter.inbound.json.Lang4JJsonParser
import dev.langchain4j.data.message.AiMessage
import dev.langchain4j.data.message.UserMessage
import dev.langchain4j.model.chat.ChatModel
import dev.langchain4j.model.chat.request.ChatRequest
import dev.langchain4j.model.chat.request.ResponseFormat
import dev.langchain4j.model.chat.request.ResponseFormatType
import dev.langchain4j.model.chat.response.ChatResponse
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.slf4j.LoggerFactory

/** Uses a question and an answer of its own: the call must not depend on what is asked for. */
class LlmCallTest {
  private data class Greeting(val text: String)

  private object GreetingCodec : Codec<String, Greeting> {
    override val parser: JsonParser<Greeting> = Lang4JJsonParser(Greeting::class.java)
    override fun String.render(): String = "Greet $this"
  }

  private val format = ResponseFormat.builder().type(ResponseFormatType.JSON).build()

  private fun modelAnswering(text: String): ChatModel = mock {
    on { chat(any<ChatRequest>()) } doReturn
      ChatResponse.builder().aiMessage(AiMessage.from(text)).build()
  }

  private fun callTo(
    model: ChatModel,
    responseFormat: ResponseFormat? = null,
    maxOutputTokens: Int? = null,
  ) = LlmCall(
    codec = GreetingCodec,
    model = model,
    descriptor = EngineDescriptor("provider", "model", "v1"),
    logger = LoggerFactory.getLogger(LlmCallTest::class.java),
    responseFormat = responseFormat,
    maxOutputTokens = maxOutputTokens,
  )

  private fun requestSentBy(call: (ChatModel) -> LlmCall<String, Greeting>): ChatRequest {
    val model = modelAnswering("""{"text": "hello"}""")
    call(model).ask("Ann")

    val captor = argumentCaptor<ChatRequest>()
    verify(model).chat(captor.capture())
    return captor.firstValue
  }

  @Test
  fun `Sends the encoded question with the response format and the token limit`() {
    val sent = requestSentBy { callTo(it, format, maxOutputTokens = 2048) }

    sent.messages() shouldBe listOf(UserMessage.from("Greet Ann"))
    sent.responseFormat() shouldBe format
    sent.maxOutputTokens() shouldBe 2048
  }

  @Test
  fun `Leaves the format and the token limit to the model when none is given`() {
    val sent = requestSentBy { callTo(it) }

    sent.responseFormat() shouldBe null
    sent.maxOutputTokens() shouldBe null
  }

  @Test
  fun `Returns the parsed answer`() {
    val answer = callTo(modelAnswering("""{"text": "hello"}""")).ask("Ann")

    answer shouldBe LlmAnswer.Answered(Greeting("hello"))
  }

  @Test
  fun `Tells no answer, an unreadable one and a failed call apart`() {
    val failing = mock<ChatModel> {
      on { chat(any<ChatRequest>()) } doThrow RuntimeException("Model not reachable")
    }

    callTo(modelAnswering("")).ask("Ann") shouldBe LlmAnswer.NoAnswer
    callTo(modelAnswering("Hello!")).ask("Ann") shouldBe LlmAnswer.Malformed
    callTo(failing).ask("Ann") shouldBe LlmAnswer.Failed
  }

  @Test
  fun `Returns the answer as checked, malformed if the check refuses it or cannot read it`() {
    val call = callTo(modelAnswering("""{"text": "hello"}"""))

    call.ask("Ann") { it.copy(text = "checked") } shouldBe LlmAnswer.Answered(Greeting("checked"))
    call.ask("Ann") { null } shouldBe LlmAnswer.Malformed
    call.ask("Ann") { error("a null where there should be none") } shouldBe LlmAnswer.Malformed
  }
}
