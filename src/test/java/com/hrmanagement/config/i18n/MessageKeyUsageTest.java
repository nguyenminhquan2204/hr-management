package com.hrmanagement.config.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Guards ADR-006 by reading the source code (no Spring context, no database):
 * no sentence written in code, every key used in code exists, no key is left unused.
 */
class MessageKeyUsageTest {

    private static final Path SOURCE_ROOT = Path.of("src/main/java");

    // ApiResponse.success / created whose first argument is not messages.get(...)  (also across lines)
    private static final Pattern RESPONSE_WITHOUT_KEY =
            Pattern.compile("ApiResponse\\.(?:success|created)\\((?!\\s*messages\\.get\\()");

    // An exception that carries a message, built from a plain string
    private static final Pattern EXCEPTION_WITH_TEXT = Pattern.compile(
            "new (?:InvalidRequest|Conflict|InvalidToken|FileUpload)Exception\\(\\s*\"");

    // message = "text" in a validation annotation (a key looks like "{validation.x}")
    private static final Pattern VALIDATION_WITH_TEXT = Pattern.compile("message\\s*=\\s*\"(?!\\{)");

    // Keys written as a string, or as {validation.x} inside an annotation
    private static final Pattern KEY_LITERAL = Pattern.compile(
            "\"\\{?((?:error|success|validation)\\.[A-Za-z0-9.]+)\\}?\"");

    private static Map<Path, String> sources() throws IOException {
        try (Stream<Path> files = Files.walk(SOURCE_ROOT)) {
            Map<Path, String> result = new TreeMap<>();
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                result.put(file, Files.readString(file));
            }
            return result;
        }
    }

    // Comments are removed first: a commented line must not count
    private static String withoutComments(String code) {
        return code.replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
    }

    private static Set<String> bundleKeys() throws IOException {
        try (var in = MessageKeyUsageTest.class.getResourceAsStream("/messages.properties")) {
            Properties properties = new Properties();
            properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            return properties.stringPropertyNames().stream()
                    .filter(k -> k.startsWith("error.") || k.startsWith("success.") || k.startsWith("validation."))
                    .collect(Collectors.toCollection(TreeSet::new));
        }
    }

    private static Set<String> findings(Pattern pattern) throws IOException {
        Set<String> found = new TreeSet<>();
        for (var entry : sources().entrySet()) {
            Matcher matcher = pattern.matcher(withoutComments(entry.getValue()));
            while (matcher.find()) {
                found.add(entry.getKey().getFileName() + ": " + matcher.group().strip());
            }
        }
        return found;
    }

    @Test
    @DisplayName("every ApiResponse.success / created takes its message from messages.get(...)")
    void responses_useMessageKeys() throws IOException {
        // ApiResponse.java defines the factory methods, so it is not a caller
        Set<String> found = findings(RESPONSE_WITHOUT_KEY);
        found.removeIf(f -> f.startsWith("ApiResponse.java"));
        assertThat(found).as("success responses with a hardcoded or missing message").isEmpty();
    }

    @Test
    @DisplayName("no exception or validation message is written as a sentence in code")
    void exceptionsAndValidation_useKeys() throws IOException {
        assertThat(findings(EXCEPTION_WITH_TEXT)).as("exceptions built from a plain string").isEmpty();
        assertThat(findings(VALIDATION_WITH_TEXT)).as("validation messages that are not keys").isEmpty();
    }

    @Test
    @DisplayName("every key used in code exists in messages.properties")
    void usedKeys_existInBundle() throws IOException {
        Set<String> bundle = bundleKeys();
        Set<String> missing = new TreeSet<>();
        for (var entry : sources().entrySet()) {
            Matcher matcher = KEY_LITERAL.matcher(withoutComments(entry.getValue()));
            while (matcher.find()) {
                if (!bundle.contains(matcher.group(1))) {
                    missing.add(entry.getKey().getFileName() + ": " + matcher.group(1));
                }
            }
        }
        assertThat(missing).as("keys used in code but missing in messages.properties").isEmpty();
    }

    @Test
    @DisplayName("every error / success / validation key in messages.properties is used in code")
    void bundleKeys_areUsed() throws IOException {
        Set<String> used = new TreeSet<>();
        for (String code : sources().values()) {
            Matcher matcher = KEY_LITERAL.matcher(withoutComments(code));
            while (matcher.find()) {
                used.add(matcher.group(1));
            }
        }
        Set<String> unused = bundleKeys();
        unused.removeAll(used);
        assertThat(unused).as("keys in messages.properties that no code uses").isEmpty();
    }
}
