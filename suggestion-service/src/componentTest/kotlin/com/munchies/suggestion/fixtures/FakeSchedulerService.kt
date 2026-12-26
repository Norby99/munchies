package com.munchies.suggestion.fixtures

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * Stand-in for scheduler-service in component tests: it places every order it gets, for
 * [TOTAL_CENTS], except at the restaurants in [failures], which answer with that status. The bodies
 * are those of `scheduler-service/src/main/ts/infrastructure/http`, which has no shared module.
 */
class FakeSchedulerService {
  private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

  /** Status by restaurant id. */
  val failures = ConcurrentHashMap<String, Int>()

  /** The body of every request, by the id of the restaurant. */
  val requests = CopyOnWriteArrayList<Pair<String, JsonNode>>()

  val url: String get() = "http://127.0.0.1:${server.address.port}"

  init {
    server.executor = Executors.newCachedThreadPool { task ->
      Thread(
        task,
      ).apply { isDaemon = true }
    }
    server.createContext("/") { exchange ->
      val restaurant = ORDERS.matchEntire(exchange.requestURI.path)?.groupValues?.get(1).orEmpty()
      requests += restaurant to ObjectMapper().readTree(exchange.requestBody)
      val status = if (restaurant.isEmpty()) 404 else failures[restaurant] ?: 201
      val result = if (status == 201) {
        """{"bookingId":"booking","orderId":"order-at-$restaurant","totalCents":$TOTAL_CENTS,""" +
          """"restaurantId":"$restaurant","status":"CONFIRMED","tripId":null}"""
      } else {
        "\"$FAILURE\""
      }
      val bytes = """{"result":$result,"code":$status}""".toByteArray()
      exchange.responseHeaders.add("Content-Type", "application/json")
      exchange.sendResponseHeaders(status, bytes.size.toLong())
      exchange.responseBody.use { it.write(bytes) }
    }
    server.start()
  }

  fun reset() {
    failures.clear()
    requests.clear()
  }

  companion object {
    /** Not the menu's price: order-service reads it again. */
    const val TOTAL_CENTS = 1000
    const val FAILURE = "That time slot is full"
    private val ORDERS = Regex("/schedule/([^/]+)/orders")
  }
}
