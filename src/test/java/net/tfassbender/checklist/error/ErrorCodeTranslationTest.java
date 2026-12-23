package net.tfassbender.checklist.error;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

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
}
