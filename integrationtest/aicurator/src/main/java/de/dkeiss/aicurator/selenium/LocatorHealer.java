package de.dkeiss.aicurator.selenium;

import de.dkeiss.aicurator.config.CodeChangeEventPublisher;
import de.dkeiss.aicurator.config.PromptClient;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.ObjectFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor(onConstructor = @__(@Autowired))
public class LocatorHealer {

    private static final String BY_PREFIX = "By.";

    private final PromptClient promptClient;
    private final CodeChangeEventPublisher codeChangeEventPublisher;
    private final ObjectFactory<LocatorPromptCreator> locatorFactory;

    @SneakyThrows
    public Optional<By> createAlternativeLocator(WebDriver webDriver, By brokenLocator, Exception exception) {

        LocatorPromptCreator locatorPromptCreator = locatorFactory.getObject();
        locatorPromptCreator.analyseException(exception);
        locatorPromptCreator.loadPageSourceCode();
        locatorPromptCreator.loadStepSourceCode();
        locatorPromptCreator.extractHtmlBody(webDriver);
        locatorPromptCreator.setBrokenLocator(brokenLocator);

        Prompt prompt = locatorPromptCreator.createPrompt();
        String content = promptClient.call(prompt);

        Map<String, Object> result = locatorPromptCreator.getMapOutputConverter().convert(content);
        assert result != null;
        if (locatorPromptCreator.getPageSourceCodePath().isPresent() && result.containsKey("locator")) {
            codeChangeEventPublisher.publishCodeChange(locatorPromptCreator.getPageSourceCodePath().get(), result.get("locator").toString());
        }

        if (!result.containsKey("locator")) {
            throw new RuntimeException("No fixed locator found");
        }
        String fixedLocator = result.get("locator").toString();
        return constructLocator(fixedLocator);
    }

    private Optional<By> constructLocator(String fixedLocator) {
        String trimmed = fixedLocator.trim();
        if (trimmed.startsWith(BY_PREFIX)) {
            return Optional.of(createBy(trimmed));
        }
        return Optional.empty();
    }

    /**
     * Parses {@code By.<method>(<quote>value<quote>)}. The outer quote (single or double) delimits the value, so
     * XPath/CSS values may contain the other quote type and even the same one (e.g. {@code //button[@class="x"]}).
     * LLMs sometimes drop the quotes entirely ({@code By.xpath(//form//button)}); the bare value is accepted as well.
     * Plain string handling instead of a regex: the value is arbitrary LLM output (no backtracking risk).
     */
    @SneakyThrows
    public By createBy(String byString) {
        String locator = byString.trim();
        int open = locator.indexOf('(');
        if (!locator.startsWith(BY_PREFIX) || open < 0 || !locator.endsWith(")")) {
            throw new IllegalArgumentException("Invalid By string: " + byString);
        }
        String methodName = locator.substring(BY_PREFIX.length(), open).trim();
        String value = unquote(locator.substring(open + 1, locator.length() - 1).trim());
        if (methodName.isEmpty() || value.isEmpty()) {
            throw new IllegalArgumentException("Invalid By string: " + byString);
        }

        Method method = By.class.getMethod(methodName, String.class);
        return (By) method.invoke(null, value);
    }

    private static String unquote(String value) {
        if (value.length() >= 2) {
            char first = value.charAt(0);
            if ((first == '"' || first == '\'') && value.charAt(value.length() - 1) == first) {
                return value.substring(1, value.length() - 1);
            }
        }
        return value;
    }

}
