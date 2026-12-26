package com.munchies.suggestion.infrastructure.adapter.inbound.web.config

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.micronaut.context.ApplicationContext
import io.micronaut.context.exceptions.BeanInstantiationException
import java.time.ZoneId
import org.junit.jupiter.api.Test

class ProposalBeansTest {
  private fun zoneWith(vararg config: Pair<String, Any>): ZoneId =
    ApplicationContext.run(mapOf(*config)).use { it.getBean(ProposalBeans::class.java).clock.zone }

  @Test
  fun `opening hours are read in the configured time zone, Rome by default`() {
    zoneWith() shouldBe ZoneId.of("Europe/Rome")
    zoneWith("suggestion.time-zone" to "Europe/Lisbon") shouldBe ZoneId.of("Europe/Lisbon")
  }

  @Test
  fun `an unknown time zone is refused`() {
    shouldThrow<BeanInstantiationException> { zoneWith("suggestion.time-zone" to "Mars/Base") }
  }
}
