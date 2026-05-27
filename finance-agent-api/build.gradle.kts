dependencies {
    api(project(":finance-agent-common"))

    // Swagger annotations for API documentation
    implementation("io.swagger.core.v3:swagger-annotations-jakarta:2.2.19")

    // Validation
    implementation("org.springframework.boot:spring-boot-starter-validation")
}
