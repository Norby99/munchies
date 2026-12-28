package com.munchies.tasks.compose

import com.avast.gradle.dockercompose.ComposeExtension
import utils.ProjectLanguage
import utils.ProjectType
import utils.getProjectLanguage
import utils.getProjectType

plugins {
  id("com.avast.gradle.docker-compose")
}

configure<ComposeExtension> {
  useComposeFiles.set(
    listOf(
      "$rootDir/config/kafka/docker-compose.yml",
      "$rootDir/config/mailpit/docker-compose.yml",
      "$rootDir/config/mongodb/docker-compose.yml",
      "$rootDir/config/service/docker-compose.yml",
    ),
  )

  // executes 'compose' 'build' before 'up'
  buildBeforeUp.set(true)
  // waiting for all ports to be open
  waitForTcpPorts.set(true)
  // the inbox of Mailpit is only published on the loopback interface, where the plugin does not look
  tcpPortsToIgnoreWhenWaiting.set(listOf(8025))
  // true -> prints the output of the containers to the console [for debugging]
  captureContainersOutput.set(false)
  // false -> wipes all the data volumes on composeDown
  // in this case, we want to wipe the volumes only when the reset property is set
  removeVolumes.set(project.hasProperty("reset"))
  // false -> containers are not removed on composeDown, speed up the next composeUp
  stopContainers.set(true)

  composeAdditionalArgs.set(listOf("--project-directory", rootDir.absolutePath))
}

tasks.named("composeBuild") {
  group = "munchies"
  rootProject.subprojects.forEach { proj ->
    if (proj.getProjectType() == ProjectType.SERVICE &&
      proj.getProjectLanguage() == ProjectLanguage.KOTLIN
    ) {
      dependsOn("${proj.path}:dockerfile")
      dependsOn("${proj.path}:buildLayers")
    }
    if (proj.getProjectType() == ProjectType.SERVICE &&
      proj.getProjectLanguage() == ProjectLanguage.JS
    ) {
      dependsOn("${proj.path}:dockerCreate")
    }
  }
}

tasks.named("composeUp") {
  group = "munchies"
}

tasks.named("composeDown") {
  group = "munchies"
}

/*
 * Rebuilds and restarts only the frontend container, leaving the rest of the stack running: a quick loop for
 * frontend changes without a full composeDown/composeUp. The image compiles the Vue app itself (see
 * frontend-service/Dockerfile), so no Gradle build of other modules is needed.
 *
 * It reuses the compose files and project name of the docker-compose plugin above, so docker compose
 * recognizes the container started by composeUp and recreates it instead of creating a clashing one.
 * --no-deps keeps the gateway and every other service untouched; --wait returns once the container is healthy.
 * The rest of the stack is expected to be up already (./gradlew composeUp).
 */
val compose = the<ComposeExtension>()
val composeFiles = compose.useComposeFiles
val composeProjectName = compose.projectName
val composeProjectDirectory = rootDir.absolutePath

tasks.register<Exec>("composeRestartFrontend") {
  group = "munchies"
  description = "Rebuilds and restarts only frontend-service in the running compose stack."
  executable = "docker"
  argumentProviders.add(
    CommandLineArgumentProvider {
      listOf("compose", "--project-name", composeProjectName.get()) +
        composeFiles.get().flatMap { listOf("--file", it) } +
        listOf(
          "--project-directory",
          composeProjectDirectory,
          "up",
          "--detach",
          "--build",
          "--no-deps",
          "--wait",
          "frontend-service",
        )
    },
  )
}
