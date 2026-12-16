package com.lantz.trivia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuestionFileTest {

  @TempDir Path dir;

  @Test
  void whatIsWrittenIsReadBack() throws Exception {
    final Path file = dir.resolve("star-trek.json");
    final List<Question> questions =
        List.of(
            new Question("Qo'noS", "place", "Which world is the Klingons' home?", "“Home” – Q."),
            Fixtures.question("Worf", "character"));

    QuestionFile.write(file, List.of(Fixtures.question("Old", "other")));
    QuestionFile.write(file, questions);

    try (InputStream in = Files.newInputStream(file)) {
      assertThat(QuestionFile.read(in)).isEqualTo(questions);
    }
    // One field a line, so a change to one question is one small change in git; nothing left over.
    assertThat(Files.readString(file))
        .contains("\"article\" : \"Qo'noS\"")
        .contains("“Home” – Q.")
        .endsWith("]\n");
    try (Stream<Path> files = Files.list(dir)) {
      assertThat(files).containsExactly(file);
    }
  }

  @Test
  void aFileThatIsNotAListOfQuestionsIsAnError() {
    assertThatThrownBy(
            () ->
                QuestionFile.read(
                    new ByteArrayInputStream("{\"a\":1}".getBytes(StandardCharsets.UTF_8))))
        .isInstanceOf(IOException.class);
  }
}
