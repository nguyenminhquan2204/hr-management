package com.hrmanagement.config.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Checks the message bundles are complete. No Spring context, no database. */
class MessagesBundleTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{[^}]+\\}");

    private static Set<String> placeholders(String text) {
        Matcher matcher = PLACEHOLDER.matcher(text);
        return matcher.results().map(r -> r.group()).collect(Collectors.toCollection(TreeSet::new));
    }

    private static Properties load(String file) throws IOException {
        try (InputStream in = MessagesBundleTest.class.getResourceAsStream("/" + file)) {
            assertThat(in).as(file).isNotNull();
            Properties properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return properties;
        }
    }

    @Test
    @DisplayName("en and vi bundles have exactly the same keys")
    void bundles_sameKeys() throws IOException {
        Set<String> en = new TreeSet<>(load("messages.properties").stringPropertyNames());
        Set<String> vi = new TreeSet<>(load("messages_vi.properties").stringPropertyNames());

        assertThat(vi).as("keys missing in messages_vi.properties").containsAll(en);
        assertThat(en).as("keys missing in messages.properties").containsAll(vi);
    }

    @Test
    @DisplayName("en and vi messages use the same placeholders and none is blank")
    void bundles_samePlaceholders() throws IOException {
        Properties en = load("messages.properties");
        Properties vi = load("messages_vi.properties");

        for (String key : en.stringPropertyNames()) {
            String enText = en.getProperty(key);
            String viText = vi.getProperty(key);
            assertThat(enText).as(key).isNotBlank();
            assertThat(viText).as(key).isNotBlank();
            assertThat(placeholders(viText)).as("placeholders of " + key).isEqualTo(placeholders(enText));
        }
    }
}
