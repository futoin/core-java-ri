
plugins {
    signing
    id("com.vanniktech.maven.publish")
    id("com.github.gmazzo.buildconfig")
}


project.group = rootProject.group
project.version = rootProject.version

buildConfig {
    documentation.set("""
Build Config
@hidden
""")
    packageName("${project.group}.${project.name}.generated")
    buildConfigField("PROJECT_NAME", project.name)
    buildConfigField("PROJECT_VERSION", project.version as String)
}

configure<com.vanniktech.maven.publish.MavenPublishBaseExtension> {
    publishToMavenCentral(automaticRelease = true)

    signAllPublications()

    excludeSignatureChecksums(true)

    coordinates(group as String, name as String, version as String)

    pom {
        name.set("FutoIn Core RI: ${project.name}")
        description.set("FutoIn Core Reference Implementation for ${project.name} component.")
        inceptionYear.set("2013")
        url.set("https://futoin.org/")
        licenses {
            license {
                name.set("FutoIn Public License 1.0")
                url.set("https://specs.futoin.org/LICENSE.txt")
                distribution.set("https://specs.futoin.org/LICENSE.txt")
            }
        }
        developers {
            developer {
                id.set("andvgal")
                name.set("Andrey Galkin")
                url.set("https://github.com/andvgal/")
            }
        }
        scm {
            url.set("https://github.com/futoin/core-java-ri/")
            connection.set("scm:git:git://github.com/futoin/core-java-ri.git")
        }
    }
}

signing {
    useGpgCmd()
}

configure<PublishingExtension> {
    repositories {
        maven {
            name = "BuildRepo"
            url = uri(layout.buildDirectory.dir("repo"))
        }
    }
}