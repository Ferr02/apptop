package com.loreapp.loreapp.service;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** The languages of the server stay complete: see docs/features/languages.md. */
class MessagesTest {

    private static final Path RESOURCES = Path.of("src/main/resources");

    private static Properties read(Path file) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = new InputStreamReader(Files.newInputStream(file), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    private static List<Path> translations() throws IOException {
        try (Stream<Path> files = Files.list(RESOURCES)) {
            return files.filter(f -> f.getFileName().toString().matches("messages_\\w+\\.properties")).toList();
        }
    }

    private static Set<String> placeholders(String text) {
        Set<String> found = new TreeSet<>();
        Matcher m = Pattern.compile("\\{(\\d+)").matcher(text);
        while (m.find()) found.add(m.group(1));
        return found;
    }

    @Test
    void everyLanguageHasTheSameCodesAndValuesAsEnglish() throws IOException {
        Properties english = read(RESOURCES.resolve("messages.properties"));
        assertFalse(translations().isEmpty());
        for (Path file : translations()) {
            Properties other = read(file);
            assertEquals(new TreeSet<>(english.stringPropertyNames()), new TreeSet<>(other.stringPropertyNames()), file.toString());
            for (String code : english.stringPropertyNames()) {
                assertEquals(placeholders(english.getProperty(code)), placeholders(other.getProperty(code)), file + ": " + code);
                new MessageFormat(other.getProperty(code));   // throws if it is badly written
            }
        }
    }

    @Test
    void everyCodeUsedInTheCodeExists() throws IOException {
        Properties english = read(RESOURCES.resolve("messages.properties"));
        Pattern used = Pattern.compile(
            "(?:new ApiException\\(|messages\\.get\\((?:language, )?|texts\\.get\\(|count\\(texts, )\"([\\w.]+)\"");
        List<String> missing = new ArrayList<>();
        List<Path> sources;
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            sources = files.filter(f -> f.toString().endsWith(".java")).toList();
        }
        for (Path source : sources) {
            Matcher m = used.matcher(Files.readString(source));
            while (m.find()) {
                if (!english.containsKey(m.group(1))) missing.add(source.getFileName() + ": " + m.group(1));
            }
        }
        assertEquals(List.of(), missing);
    }
}
