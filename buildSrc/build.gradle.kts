plugins {
    `kotlin-dsl`
}

repositories {
    gradlePluginPortal()
}

dependencies {
    implementation("com.diffplug.spotless:spotless-plugin-gradle:8.12.0")
    implementation("com.github.spotbugs:com.github.spotbugs.gradle.plugin:6.5.15")
    implementation("com.vanniktech:gradle-maven-publish-plugin:0.37.0")
    implementation("com.github.gmazzo.buildconfig:com.github.gmazzo.buildconfig.gradle.plugin:6.1.2")
}