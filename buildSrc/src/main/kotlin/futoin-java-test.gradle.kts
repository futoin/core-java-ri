plugins {
    id("java")
    jacoco
    id("com.diffplug.spotless")
    id("com.github.spotbugs")
}

dependencies {
    // jUnit 6
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testCompileOnly("org.junit.jupiter:junit-jupiter-params")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    // Mockito 5
    testImplementation("org.mockito:mockito-core:5.25.0")
}

configure<com.diffplug.gradle.spotless.SpotlessExtension> {
    java {
        targetExclude("**/generated/**/*.java")
        // googleJavaFormat().aosp().formatJavadoc(false)
        palantirJavaFormat().formatJavadoc(false)
        formatAnnotations()
    }
}

configure<com.github.spotbugs.snom.SpotBugsExtension> {
    excludeFilter.set(file("src/spotbugs-exclude.xml"))
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showStandardStreams = true
        showCauses = true

        // events("standardOut", "standardError", "passed", "skipped", "failed")
        events("passed", "skipped", "failed")
    }
    finalizedBy(tasks.jacocoTestReport)
    jvmArgs.add("-XX:+EnableDynamicAgentLoading")
}
tasks.jacocoTestReport {
    dependsOn(tasks.test)

    reports {
        xml.required = false
        csv.required = false
        html.outputLocation = layout.buildDirectory.dir("jacocoHtml")
    }
}
