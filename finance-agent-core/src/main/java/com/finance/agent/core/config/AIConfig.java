package com.finance.agent.core.config;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;

/**
 * AI model configuration for Spring AI.
 */
@Slf4j
@Configuration
public class AIConfig {

    @Bean
    @Primary
    @ConditionalOnProperty(name = "spring.ai.provider", havingValue = "deepseek", matchIfMissing = true)
    public ChatModel deepSeekChatModel(DeepSeekProperties props) {
        log.info("Using DeepSeek model: {}", props.getModelName());

        OpenAiApi api = buildOpenAiApi(props.getApiKey(), props.getBaseUrl(), props.getTimeoutSeconds());

        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(props.getModelName())
                .temperature(props.getTemperature())
                .maxTokens(props.getMaxTokens())
                .build();

        return OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(options)
                .build();
    }

    @Bean
    @Primary
    @ConditionalOnProperty(name = "spring.ai.provider", havingValue = "openai")
    public ChatModel openAiCompatibleChatModel(OpenAiCompatibleProperties props) {
        log.info("Using OpenAI-compatible model: {} (base: {})", props.getModelName(), props.getBaseUrl());

        OpenAiApi api = buildOpenAiApi(props.getApiKey(), props.getBaseUrl(), props.getTimeoutSeconds());

        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(props.getModelName())
                .temperature(props.getTemperature())
                .maxTokens(props.getMaxTokens())
                .build();

        return OpenAiChatModel.builder()
                .openAiApi(api)
                .defaultOptions(options)
                .build();
    }

    private OpenAiApi buildOpenAiApi(String apiKey, String baseUrl, Integer timeoutSeconds) {
        Duration timeout = normalizeTimeout(timeoutSeconds);
        log.info("AI HTTP timeout configured: {}s, baseUrl={}", timeout.toSeconds(), baseUrl);

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                java.net.http.HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .build());
        requestFactory.setReadTimeout(timeout);

        RestClient.Builder restClientBuilder = RestClient.builder()
                .requestFactory(requestFactory);

        WebClient.Builder webClientBuilder = WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(
                        HttpClient.create().responseTimeout(timeout)));

        return OpenAiApi.builder()
                .apiKey(apiKey)
                .baseUrl(baseUrl)
                .restClientBuilder(restClientBuilder)
                .webClientBuilder(webClientBuilder)
                .build();
    }

    private Duration normalizeTimeout(Integer timeoutSeconds) {
        int seconds = timeoutSeconds == null ? 300 : timeoutSeconds;
        if (seconds < 10) {
            seconds = 10;
        }
        return Duration.ofSeconds(seconds);
    }

    @Data
    @Configuration
    @ConfigurationProperties(prefix = "spring.ai.deepseek")
    public static class DeepSeekProperties {
        private String apiKey;
        private String baseUrl = "https://api.deepseek.com";
        private String modelName = "deepseek-chat";
        private Double temperature = 0.7;
        private Integer maxTokens = 4096;
        private Integer timeoutSeconds = 300;
    }

    @Data
    @Configuration
    @ConfigurationProperties(prefix = "spring.ai.openai")
    public static class OpenAiCompatibleProperties {
        private String apiKey;
        private String baseUrl = "https://api.openai.com/v1";
        private String modelName = "gpt-4o-mini";
        private Double temperature = 0.7;
        private Integer maxTokens = 4096;
        private Integer timeoutSeconds = 300;
    }
}
