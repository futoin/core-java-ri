plugins {
    java
}


java {
    // Implied by com.vanniktech.maven.publish
    // withJavadocJar()
    // withSourcesJar()

    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.compileJava {
    options.javaModuleVersion = provider { version as String }
    options.compilerArgs.addAll(listOf(
        "-Xlint:all", "-Xdoclint:all",
        "-Xdoclint/package:-${project.group}.${project.name}.generated",
        "-Werror", "-Xdiags:verbose"))
}
tasks.compileTestJava {
    options.javaModuleVersion = provider { version as String }
    options.compilerArgs.addAll(listOf("-Xlint:all", "-Xdoclint:none", "-Werror", "-Xdiags:verbose"))
}
