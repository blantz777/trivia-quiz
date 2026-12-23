/*
 * Copyright (C) 2026 Brian Lantz
 *
 * This program is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software
 * Foundation, either version 3 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY
 * WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
 * PARTICULAR PURPOSE. See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with
 * this program. If not, see <https://www.gnu.org/licenses/>.
 */
package net.blantz.trivia;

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
