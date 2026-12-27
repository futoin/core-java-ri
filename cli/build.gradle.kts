plugins {
    id("futoin-java-application")
    id("org.graalvm.buildtools.native")
}

dependencies {
    implementation(project(":spectools"))
    implementation("info.picocli:picocli:4.7.7")
    annotationProcessor("info.picocli:picocli-codegen:4.7.7")
}

application {
    mainModule = "org.futoin.cli"
    mainClass = "org.futoin.cli.FutoInCLI"
}

tasks.compileJava {
    options.compilerArgs.add("-Aproject=${project.group}/${project.name}")
    options.compilerArgs.add("-Xlint:-processing")
}

graalvmNative {
    binaries {
        named("main") {
            imageName.set("futoin")
            verbose.set(true)
        }
        named("test") {
            verbose.set(true)
            quickBuild.set(true)
            debug.set(true)
        }
    }
}