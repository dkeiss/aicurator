package de.dkeiss.aicurator.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.mistralai.MistralAiChatModel;
import org.springframework.ai.mistralai.MistralAiChatOptions;
import org.springframework.ai.mistralai.api.MistralAiApi;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * One {@link ChatClient} per LLM provider, selected via Spring profile ({@code -Dspring.profiles.active=...}).
 * API keys come from the environment; the standard SDK variable wins, the legacy name is the fallback.
 */
@Slf4j
@Configuration
public class ChatClientConfig {

    static final String MISSING_KEY = "missing-api-key";

    static final String CLAUDE_MODEL = "claude-sonnet-5-5";
    static final String OPENAI_MODEL = "gpt-5.4-mini";
    static final String MISTRAL_MODEL = "codestral-latest";
    static final String LOCAL_MISTRAL_MODEL = "mistralai/codestral-22b-v0.1";

    private static final String LOCATOR_SCHEMA = """
            {
              "type": "object",
              "properties": {
                "pageSourceCode": { "type": "string" },
                "explanation": { "type": "string" },
                "locator": { "type": "string" }
              },
              "required": ["pageSourceCode", "explanation", "locator"],
              "additionalProperties": false
            }
            """;

    @Bean
    @Profile({"default", "claude"})
    public ChatClient claude() {
        // Claude 5.5 models reject any non-default temperature (HTTP 400), so none is set. Adaptive thinking counts
        // against max-tokens, hence the generous cap.
        AnthropicChatOptions chatOptions = AnthropicChatOptions.builder()
                .apiKey(apiKey("ANTHROPIC_API_KEY", "ANTHROPIC_KEY"))
                .model(CLAUDE_MODEL)
                .maxTokens(16000)
                .timeout(Duration.ofMinutes(5))
                .build();
        return ChatClient.create(AnthropicChatModel.builder().options(chatOptions).build());
    }

    @Bean
    @Profile({"chatgpt"})
    public ChatClient chatgpt() {
        // GPT-5 family: temperature is locked to the API default, max_completion_tokens covers reasoning tokens too.
        OpenAiChatOptions chatOptions = OpenAiChatOptions.builder()
                .apiKey(apiKey("OPENAI_API_KEY", "OPENAI_KEY", "CHATGPT_KEY"))
                .model(OPENAI_MODEL)
                .maxCompletionTokens(8000)
                .outputSchema(LOCATOR_SCHEMA)
                .build();
        return ChatClient.create(OpenAiChatModel.builder().options(chatOptions).build());
    }

    @Bean
    @Profile({"mistral"})
    public ChatClient mistral() {
        MistralAiChatOptions chatOptions = MistralAiChatOptions.builder()
                .model(MISTRAL_MODEL)
                .maxTokens(4000)
                .temperature(0.4)
                .build();
        MistralAiChatModel chatModel = MistralAiChatModel.builder()
                .mistralAiApi(MistralAiApi.builder()
                        .apiKey(apiKey("MISTRAL_API_KEY", "MISTRAL_KEY"))
                        .restClientBuilder(bufferingRestClient())
                        .build())
                .options(chatOptions)
                .build();
        return ChatClient.create(chatModel);
    }

    /*
     * Use LM Studio to load chat model locally.
     */
    @Bean
    @Profile({"local-mistral"})
    public ChatClient localMistral() {
        MistralAiChatOptions chatOptions = MistralAiChatOptions.builder()
                .model(LOCAL_MISTRAL_MODEL)
                .temperature(0.4)
                .build();
        MistralAiChatModel chatModel = MistralAiChatModel.builder()
                .mistralAiApi(MistralAiApi.builder()
                        .baseUrl("http://localhost:1234")
                        .apiKey("1234")
                        .restClientBuilder(bufferingRestClient())
                        .build())
                .options(chatOptions)
                .build();
        return ChatClient.create(chatModel);
    }

    private static RestClient.Builder bufferingRestClient() {
        return RestClient.builder()
                .requestFactory(new BufferingClientHttpRequestFactory(new SimpleClientHttpRequestFactory()));
    }

    static String apiKey(String... envNames) {
        for (String envName : envNames) {
            String value = System.getenv(envName);
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        // Do not fail the context: Healenium runs and the non-healing scenarios never call the LLM.
        log.warn("No API key set, expected one of the environment variables {}", String.join(", ", envNames));
        return MISSING_KEY;
    }

}
