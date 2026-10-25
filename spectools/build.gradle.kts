
dependencies {
    implementation(platform("tools.jackson:jackson-bom:3.2.4"))
    implementation("tools.jackson.core:jackson-core")
    implementation("tools.jackson.core:jackson-databind")
    implementation("tools.jackson.dataformat:jackson-dataformat-yaml")
    implementation("org.commonmark:commonmark:0.31.0")
    implementation("com.networknt:json-schema-validator:3.0.8")
    implementation("gg.jte:jte:3.2.4")
    testImplementation("org.assertj:assertj-core:3.27.7")
    testImplementation("org.apache.commons:commons-io:1.3.2")
}
