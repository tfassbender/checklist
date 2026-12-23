package net.tfassbender.checklist.error;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The clients translate errors by their code, so every code needs a text in every language. */
class ErrorCodeTranslationTest {

    @ParameterizedTest
    @ValueSource(strings = {"en", "de"})
    void testWebFrontendTranslatesAllErrorCodes(String language) throws IOException {
        JsonNode texts = new ObjectMapper().readTree(Path.of("frontend/src/i18n", language + ".json").toFile());

        List<String> missing = Arrays.stream(ErrorCode.values())
                .map(ErrorCode::name)
                .filter(code -> !texts.path("errors").hasNonNull(code))
                .toList();

        assertEquals(List.of(), missing);
    }

    /** The app also has to map the code to the text, see SERVER_ERROR_TEXTS in its ErrorTexts.kt. */
    @ParameterizedTest
    @ValueSource(strings = {"values", "values-de"})
    void testAndroidAppTranslatesAllErrorCodes(String folder) throws IOException {
        String texts = Files.readString(Path.of("android/app/src/main/res", folder, "strings.xml"));

        List<String> missing = Arrays.stream(ErrorCode.values())
                .map(code -> "error_" + code.name().toLowerCase(Locale.ROOT))
                .filter(name -> !texts.contains("name=\"" + name + "\""))
                .toList();

        assertEquals(List.of(), missing);
    }
}
