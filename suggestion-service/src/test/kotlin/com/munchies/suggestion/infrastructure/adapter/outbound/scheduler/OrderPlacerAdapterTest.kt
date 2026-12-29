package com.munchies.suggestion.infrastructure.adapter.outbound.scheduler

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.munchies.suggestion.domain.model.UserId
import com.munchies.suggestion.domain.model.proposal.OrderDetails
import com.munchies.suggestion.domain.model.proposal.Placement
import com.munchies.suggestion.domain.port.OrderPlacer
import com.munchies.suggestion.infrastructure.adapter.outbound.mongo.OrderProposalFixtures.proposed
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.micronaut.context.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.net.InetSocketAddress
import java.time.Instant
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

/**
 * Runs the real HTTP client against a small server: what matters is what goes on the wire, and what
 * is concluded from each kind of answer.
 */
class OrderPlacerAdapterTest {
  private val slot = Instant.parse("2026-12-26T19:00:00Z")
  private val order = proposed.orders[0]
  private val delivery = OrderDetails.Delivery(
    slot,
    "Via Roma 1",
    "Rossi",
    "0547123456",
    44.1,
    12.2,
  )
  private val takeaway = OrderDetails.Takeaway(slot, "Ada")

  private val requests = CopyOnWriteArrayList<Pair<String, JsonNode>>()
  private var answer: (HttpExchange) -> Unit = {}

  private val threads = Executors.newCachedThreadPool()
  private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
    executor = threads
    createContext("/") { exchange ->
      requests += "${exchange.requestMethod} ${exchange.requestURI}" to
        ObjectMapper().readTree(exchange.requestBody)
      answer(exchange)
    }
    start()
  }
  private val context = ApplicationContext.run(
    mapOf(
      "micronaut.http.services.scheduler-service.url" to "http://127.0.0.1:${server.address.port}",
      "micronaut.http.services.scheduler-service.read-timeout" to "1s",
    ),
  )
  private val placer = context.getBean(OrderPlacer::class.java)

  @AfterEach
  fun stop() {
    context.close()
    server.stop(0)
    threads.shutdownNow()
  }

  private fun answering(status: Int, body: String) {
    answer = { exchange ->
      exchange.responseHeaders.add("Content-Type", "application/json")
      val bytes = body.toByteArray()
      exchange.sendResponseHeaders(status, if (bytes.isEmpty()) -1 else bytes.size.toLong())
      exchange.responseBody.use { it.write(bytes) }
    }
  }

  private fun place(details: OrderDetails = takeaway) =
    placer.place(UserId("customer"), order, details)

  @Test
  fun `sends a delivery, and reads the order it became`() {
    answering(
      201,
      """{"result":{"bookingId":"b","orderId":"order-1","totalCents":2100},"code":201}""",
    )

    place(delivery) shouldBe Placement.Placed("order-1", totalCents = 2100)

    val (target, body) = requests.single()
    target shouldBe "POST /schedule/restaurant-1/orders"
    body["customerId"].asText() shouldBe "customer"
    body["orderType"].asText() shouldBe "DELIVERY"
    body["slotStartEpochMs"].isNumber shouldBe true
    body["slotStartEpochMs"].asLong() shouldBe slot.toEpochMilli()
    body["deliveryAddress"].asText() shouldBe "Via Roma 1"
    body["deliveryLocation"].toString() shouldBe """{"lat":44.1,"lng":12.2}"""
    body["bellName"].asText() shouldBe "Rossi"
    body["customerPhone"].asText() shouldBe "0547123456"
    body["items"].toString() shouldBe
      """[{"menuItemId":"item-1","quantity":2},{"menuItemId":"item-2","quantity":1}]"""
  }

  @Test
  fun `sends a takeaway with the customer's name only`() {
    answering(201, """{"result":{"orderId":"order-1","totalCents":2100},"code":201}""")

    place(takeaway) shouldBe Placement.Placed("order-1", totalCents = 2100)

    val body = requests.single().second
    body["orderType"].asText() shouldBe "TAKEAWAY"
    body["customerName"].asText() shouldBe "Ada"
    body.path("deliveryAddress").asText("") shouldBe ""
  }

  @Test
  fun `an order refused with a reason does not exist`() {
    listOf(400, 404, 409, 422).forEach { status ->
      answering(status, """{"result":"That time slot is full","code":$status}""")

      withClue(status) { place() shouldBe Placement.Refused("That time slot is full") }
    }
    requests.size shouldBe 4
  }

  @Test
  fun `a refusal is readable whatever its body is`() {
    listOf("", "nonsense", """{"result":{"a":1}}""", """{"result":""}""").forEach { body ->
      answering(409, body)

      withClue(body) { place() shouldBe Placement.Refused("The order was refused") }
    }
    answering(409, """{"result":"${"a".repeat(500)}"}""")
    place() shouldBe Placement.Refused("a".repeat(200))
  }

  @Test
  fun `after a server error or an unreadable success, the order may exist`() {
    listOf(
      500 to """{"result":"Internal scheduler error","code":500}""",
      502 to """{"result":"order-service unreachable: timeout","code":502}""",
      201 to "",
      201 to "nonsense",
      201 to """{"result":{"orderId":"order-1"},"code":201}""",
    ).forEach { (status, body) ->
      answering(status, body)

      withClue("$status $body") { place() shouldBe Placement.Unknown }
    }
    // One request each: nothing is tried twice.
    requests.size shouldBe 5
  }

  @Test
  fun `after a timeout or a broken connection, the order may exist`() {
    answer = { Thread.sleep(3_000) }
    place() shouldBe Placement.Unknown
    requests.size shouldBe 1

    answer = { it.close() }
    place() shouldBe Placement.Unknown
    requests.size shouldBe 2
  }

  @Test
  fun `if scheduler-service cannot be reached, the order does not exist`() {
    server.stop(0)

    place().shouldBeInstanceOf<Placement.Refused>()
  }

  @Test
  fun `nothing about the customer is logged`() {
    val console = System.out
    val captured = ByteArrayOutputStream()
    System.setOut(PrintStream(captured, true))
    try {
      answering(409, """{"result":"That time slot is full","code":409}""")
      place(delivery)
      answering(502, "nonsense")
      place(delivery)
      server.stop(0)
      place(delivery)
    } finally {
      System.setOut(console)
    }

    val logs = captured.toString()
    logs shouldContain "status 409"
    logs shouldContain "status 502"
    logs shouldContain "No answer to the order at restaurant-1"
    listOf("Roma", "Rossi", "0547123456", "44.1", "12.2").forEach { logs shouldNotContain it }
  }
}
