package de.dkeiss.aicurator.selenium;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openqa.selenium.By;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocatorHealerTest {

    private final LocatorHealer healer = new LocatorHealer(null, null, null);

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', value = {
            "By.id(\"loginButton\")                                   | By.id: loginButton",
            "By.name('email')                                        | By.name: email",
            "By.cssSelector(\"button.btn-success\")                   | By.cssSelector: button.btn-success",
            "By.xpath(\"//button[@class='fancy-button']\")            | By.xpath: //button[@class='fancy-button']",
            "By.xpath('//button[@class=\"fancy-button\"]')            | By.xpath: //button[@class=\"fancy-button\"]",
            "By.xpath(\"//form[@class=\"f\"]//button[text()=\"Go\"]\") | By.xpath: //form[@class=\"f\"]//button[text()=\"Go\"]",
            "` By.className( \"btn-primary\" ) `                      | By.className: btn-primary",
            "By.xpath(//form//button[@type='submit' and normalize-space(.)='Search']) | By.xpath: //form//button[@type='submit' and normalize-space(.)='Search']",
            "By.id(loginButton)                                      | By.id: loginButton"
    })
    void createsLocatorFromLlmOutput(String llmLocator, String expected) {
        assertThat(healer.createBy(llmLocator)).hasToString(expected);
    }

    @Test
    void rejectsMalformedLocator() {
        assertThatThrownBy(() -> healer.createBy("By.id loginButton"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createsByWithSeleniumFactory() {
        assertThat(healer.createBy("By.linkText(\"Sign up\")")).isEqualTo(By.linkText("Sign up"));
    }
}
