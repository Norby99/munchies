@file:Suppress("UnstableApiUsage")

import java.security.KeyStore
import java.security.cert.CertificateFactory
import utils.libs

plugins {
  id("kotlin-jvm")
}

testing {
  suites {
    register("e2eTest", JvmTestSuite::class) {
      useJUnitJupiter()
      dependencies {
        implementation(libs().kotest)
        implementation(libs().cucumber.java)
        implementation(libs().cucumber.junit)
        implementation(libs().cucumber.junit.platform.engine)
        implementation(libs().cucumber.picocontainer)
        implementation(libs().micronaut.http.client)
        implementation(libs().kotlinx.serialization.json)
        implementation(libs().junit.platform.suite)
        implementation(libs().junit.platform.suite.engine)
        runtimeOnly(libs().junit.platform.suite.launcher)
        runtimeOnly(libs().micronaut.serde.jackson)

        implementation(project(":commons"))
        implementation(project(":order-shared"))
        implementation(project(":restaurant-shared"))
        implementation(project(":user-shared"))
      }
    }
  }
}

sourceSets {
  named("e2eTest") {
    kotlin.srcDir("src/e2e/kotlin")
    resources.srcDir("src/e2e/resources")
  }
}

// The gateway serves HTTPS with a certificate signed by the local CA of the compose stack.
val localCa = layout.buildDirectory.file("tls/ca.crt")
val exportLocalCa = tasks.register<Exec>("exportLocalCa") {
  description = "Copies the certificate of the local CA out of the running compose stack."
  dependsOn(rootProject.tasks.named("composeUp"))
  val target = localCa.get().asFile
  doFirst { target.parentFile.mkdirs() }
  commandLine("docker", "cp", "munchies-tls-certs:/certs/ca.crt", target.path)
}

tasks.named<Test>("e2eTest") {
  group = "verification"
  dependsOn(rootProject.tasks.named("composeUp"), exportLocalCa)

  // Java reads the CAs it trusts from a key store, not from a PEM file. This one holds only the
  // local CA, so the tests also verify the certificate of the gateway.
  val ca = localCa.get().asFile
  val trustStore = temporaryDir.resolve("truststore.p12")
  val trustStorePassword = "changeit"
  systemProperty("javax.net.ssl.trustStore", trustStore.path)
  systemProperty("javax.net.ssl.trustStorePassword", trustStorePassword)
  doFirst {
    val certificate = ca.inputStream().use(
      CertificateFactory.getInstance("X.509")::generateCertificate,
    )
    val keyStore = KeyStore.getInstance("PKCS12")
    keyStore.load(null, null)
    keyStore.setCertificateEntry("munchies-local-ca", certificate)
    trustStore.outputStream().use { keyStore.store(it, trustStorePassword.toCharArray()) }
  }

  finalizedBy(rootProject.tasks.named("composeDown"))
  testLogging {
    events("passed", "skipped", "failed", "standardOut", "standardError")
    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    showStandardStreams = true
  }
}
