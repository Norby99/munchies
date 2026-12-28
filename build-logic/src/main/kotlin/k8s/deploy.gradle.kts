package k8s

import utils.k8s.DeployServicesTask
import utils.k8s.discoverServices

val createTlsSecrets = tasks.register<Exec>("createTlsSecrets") {
  group = "munchies"
  description = "Creates the TLS certificates of frontend and gateway, " +
    "and stores them in the cluster."
  workingDir = rootProject.rootDir
  commandLine("scripts/k8s/create-tls-secrets.sh")
}

tasks.register<DeployServicesTask>("deployServices") {
  group = "munchies"
  dependsOn(createTlsSecrets)
  val service = (project.findProperty("service") as? String) ?: "all"
  services.set(
    discoverServices(
      rootProject.rootDir.resolve("k8s"),
      rootProject.rootDir.resolve("helm/values"),
      service,
    ),
  )
  rootDir.set(rootProject.rootDir)
  excluded.set(
    (project.findProperty("exclude") as? String)
      ?.split(",")
      ?.map { it.trim() }
      ?.filter { it.isNotEmpty() }
      ?: emptyList(),
  )
  skipBuild.set((project.findProperty("skipBuild") as? String)?.toBoolean() ?: false)
}
