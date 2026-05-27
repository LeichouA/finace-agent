package com.finance.agent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 业财一体智能体启动类
 */
@SpringBootApplication
@EnableScheduling
@MapperScan({"com.finance.agent.service.mapper", "com.finance.agent.service.memory.mapper"})
public class FinanceAgentApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(FinanceAgentApplication.class, args);
    }
}
