import utils.MUNCHIES_BASE_PACKAGE

plugins {
  id("micronaut-server")
}

dependencies {
  implementation(libs.lang4j.core)
  implementation(libs.lang4j.ollama)
  implementation(libs.lang4j.gemini)
  // In-memory menu and response caches; the version comes from the Micronaut BOM.
  implementation("com.github.ben-manes.caffeine:caffeine")

  implementation(project(":commons"))
  implementation(project(":suggestion-shared"))
  implementation(project(":restaurant-shared"))
  testImplementation(testFixtures(project(":architecture-rules")))
}

application {
  mainClass = "$MUNCHIES_BASE_PACKAGE.suggestion.MainKt"
}
