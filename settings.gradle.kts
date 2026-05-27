rootProject.name = "finance-agent"

include(
    "finance-agent-common",
    "finance-agent-api",
    "finance-agent-core",
    "finance-agent-service",
    "finance-agent-web"
)

// 设置子模块目录
project(":finance-agent-common").projectDir = file("finance-agent-common")
project(":finance-agent-api").projectDir = file("finance-agent-api")
project(":finance-agent-core").projectDir = file("finance-agent-core")
project(":finance-agent-service").projectDir = file("finance-agent-service")
project(":finance-agent-web").projectDir = file("finance-agent-web")
