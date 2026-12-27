
plugins {
    id("io.github.ben-manes.versions.settings") version "0.67.0"
}

rootProject.name = "core-ri"

val useFutoinDevAPI = providers.gradleProperty("useFutoinDevAPI").getOrElse("false")

if (useFutoinDevAPI.toBoolean()) {
    includeBuild("../core-java-api")
}

include("asyncsteps")
include("spectools")
include("cli")
