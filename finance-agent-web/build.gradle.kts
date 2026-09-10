dependencies {
    implementation(project(":finance-agent-service"))
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-mail")

    // Authentication boundary: validate signed access tokens before tenant context is created.
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")

    // MyBatis Plus (for MapperScan annotation)
    implementation("com.baomidou:mybatis-plus-spring-boot3-starter:${property("mybatisPlusVersion")}")

    // Swagger annotations
    implementation("io.swagger.core.v3:swagger-annotations-jakarta:2.2.19")

    // Knife4j API documentation
    implementation("com.github.xiaoymin:knife4j-openapi3-jakarta-spring-boot-starter:${property("knife4jVersion")}")

    // Alibaba EasyExcel for Excel export
    implementation("com.alibaba:easyexcel:3.3.4")

    // ClickHouse Driver
    runtimeOnly("com.clickhouse:clickhouse-jdbc:0.6.3")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
}

tasks.withType<org.springframework.boot.gradle.tasks.bundling.BootJar> {
    enabled = true
    mainClass.set("com.finance.agent.FinanceAgentApplication")
}
