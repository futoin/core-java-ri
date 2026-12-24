
plugins {
    signing
    jacoco
    id("jacoco-report-aggregation")
    id("com.cleanroommc.conventions.benchmarking") version "1.9.0" apply false
    id("org.graalvm.buildtools.native") version "1.1.21" apply false
}

group = "org.futoin"
version = "1.1.0-DV"

repositories {
    mavenCentral()
}

if (project == rootProject) {
    tasks.named<com.github.benmanes.gradle.versions.updates.DependencyUpdatesTask>("dependencyUpdates") {
        revision = "release"
        checkConstraints = true
        rejectPreReleases = true
    }
}