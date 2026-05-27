dependencies {
    api(project(":finance-agent-api"))

    // Spring AI BOM
    api(platform("org.springframework.ai:spring-ai-bom:${property("springAiVersion")}"))

    // Spring AI Model (ChatModel, EmbeddingModel interfaces)
    api("org.springframework.ai:spring-ai-model")
    api("org.springframework.ai:spring-ai-client-chat")

    // Spring AI - OpenAI (compatible with Ark/Volcengine, DashScope via OpenAI protocol)
    api("org.springframework.ai:spring-ai-openai")

    // Spring AI - DeepSeek
    api("org.springframework.ai:spring-ai-deepseek")

    // Spring AI - Milvus Vector Store
    api("org.springframework.ai:spring-ai-milvus-store")

    implementation("org.springframework.boot:spring-boot-starter")
    implementation("org.springframework.boot:spring-boot-starter-aop")

    // Spring StateMachine - Agentic Workflow
    api("org.springframework.statemachine:spring-statemachine-starter:${property("springStatemachineVersion")}") {
        exclude(group = "org.springframework.boot", module = "spring-boot-actuator-autoconfigure")
        exclude(group = "org.springframework.boot", module = "spring-boot-actuator")
    }

    // Spring Data Redis (optional, for workflow persistence)
    implementation("org.springframework.boot:spring-boot-starter-data-redis")

    // Spring WebFlux (for Flux streaming)
    implementation("org.springframework.boot:spring-boot-starter-webflux")

    // Jackson for JSON processing
    implementation("com.fasterxml.jackson.core:jackson-databind")
}
