dependencies {
    api(project(":finance-agent-core"))

    // Spring AI (managed by BOM from core)
    implementation("org.springframework.ai:spring-ai-model")
    implementation("org.springframework.ai:spring-ai-client-chat")

    // MyBatis Plus
    implementation("com.baomidou:mybatis-plus-spring-boot3-starter:${property("mybatisPlusVersion")}")

    // MySQL Driver
    runtimeOnly("com.mysql:mysql-connector-j")

    // Hutool
    implementation("cn.hutool:hutool-all:${property("hutoolVersion")}")

    // Alibaba EasyExcel for Excel export (api for transitive dependency)
    api("com.alibaba:easyexcel:3.3.4")

    // ClickHouse
    runtimeOnly("com.clickhouse:clickhouse-jdbc:0.6.3")

    // Mail
    implementation("org.springframework.boot:spring-boot-starter-mail")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
}
