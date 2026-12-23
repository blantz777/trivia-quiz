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

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

/**
 * The mechanical rules for the questions files that come with the app, so that a later run of the
 * writer can't put back what was taken out by hand (trivia-quiz#1).
 */
class QuestionFilesTest {

  private static final Pattern ABOUT_THE_TEXT =
      Pattern.compile(
          "\\b(articles?|pages?|wiki|in the template|this description|described (here|in))\\b",
          Pattern.CASE_INSENSITIVE);

  private static List<Question> read(final String topic) throws IOException {
    try (InputStream in = new ClassPathResource("questions/" + topic + ".json").getInputStream()) {
      return QuestionFile.read(in);
    }
  }

  private static List<String> skipped() throws IOException {
    final Properties app = new Properties();
    try (InputStream in = new ClassPathResource("application.properties").getInputStream()) {
      app.load(in);
    }
    return List.of(app.getProperty("trivia.skip").split(","));
  }

  @ParameterizedTest
  @ValueSource(strings = {"star-trek", "star-wars", "marvel", "arrowverse"})
  void everyQuestionIsAboutTheThingAndKeepsItsAnswerToItself(final String topic)
      throws IOException {
    final List<String> bad = new ArrayList<>();
    final Set<String> seen = new HashSet<>();
    for (final Question q : read(topic)) {
      if (!seen.add(q.article().toLowerCase(Locale.ROOT))) bad.add(q.article() + ": twice");
      if (ABOUT_THE_TEXT.matcher(q.text()).find()) bad.add(q.article() + ": talks of the article");
      if (!q.text().endsWith("?")) bad.add(q.article() + ": not a question");
      if (QuestionWriter.givenAway(q.article(), q.text()).isPresent()) {
        bad.add(q.article() + ": gives its answer away");
      }
      if (!QuestionWriter.KINDS.contains(q.kind())) bad.add(q.article() + ": kind " + q.kind());
      if (q.quote().isBlank()) bad.add(q.article() + ": no quote");
    }
    assertThat(bad).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"star-trek", "star-wars", "marvel", "arrowverse"})
  void noQuestionIsAboutAnArticleTheSettingsSkip(final String topic) throws IOException {
    final List<String> skipped = skipped();
    final List<String> bad =
        read(topic).stream()
            .map(Question::article)
            .filter(name -> skipped.stream().anyMatch(s -> Articles.skips(s.strip(), name)))
            .toList();
    assertThat(bad).isEmpty();
  }

  @Test
  void theSkippedNamesAreNotBlank() throws IOException {
    assertThat(skipped()).allSatisfy(s -> assertThat(s.strip()).isNotEmpty());
  }
}
