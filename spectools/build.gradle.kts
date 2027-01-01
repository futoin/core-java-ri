
plugins {
    id("futoin-java-library")
    id("futoin-api-deps")
}
dependencies {
    implementation(platform("tools.jackson:jackson-bom:3.3.1"))
    implementation("tools.jackson.core:jackson-core")
    implementation("tools.jackson.core:jackson-databind")
    implementation("tools.jackson.dataformat:jackson-dataformat-yaml")
    implementation("org.commonmark:commonmark:0.33.0")
    implementation("com.networknt:json-schema-validator:3.0.9")
    implementation("org.thymeleaf:thymeleaf:3.1.8.RELEASE")
    testImplementation("org.assertj:assertj-core:3.27.7")
    testImplementation("org.apache.commons:commons-io:1.3.2")
}
