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

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class QuestionBankTest {

  /** star-trek.json has four questions, marvel.json is broken, star-wars has no file. */
  private final QuestionBank bank = new QuestionBank(Fixtures.props(), "test-questions/");

  @Test
  void aTopicsQuestionsAreReadInOrderOnePerArticle() {
    assertThat(bank.questions("star-trek"))
        .extracting(Question::article)
        .containsExactly("Spock", "Worf", "Vulcan");
    assertThat(bank.questions("star-trek").get(0))
        .isEqualTo(
            new Question(
                "Spock",
                "character",
                "Which science officer was half Vulcan?",
                "Spock was a male Human/Vulcan hybrid."));
  }

  @Test
  void aTopicWithoutAFileOrWithABrokenOneHasNoQuestions() {
    assertThat(bank.questions("star-wars")).isEmpty();
    assertThat(bank.questions("marvel")).isEmpty();
    assertThat(bank.questions("dune")).isEmpty();
  }

  @Test
  void aTopicWithoutAFileIsSaidSoAndOneWithABrokenFileIsSaidToBeUnreadable() {
    final Logger log = (Logger) LoggerFactory.getLogger(QuestionBank.class);
    final ListAppender<ILoggingEvent> events = new ListAppender<>();
    events.start();
    log.addAppender(events);
    try {
      new QuestionBank(Fixtures.props(), "test-questions/");
    } finally {
      log.detachAppender(events);
    }
    final List<String> warnings =
        events.list.stream()
            .filter(e -> e.getLevel() == Level.WARN)
            .map(ILoggingEvent::getFormattedMessage)
            .toList();
    assertThat(warnings)
        .anyMatch(m -> m.equals("star-wars has no questions file (test-questions/star-wars.json)"))
        .anyMatch(m -> m.startsWith("test-questions/marvel.json can't be read: "))
        .noneMatch(m -> m.startsWith("test-questions/star-wars.json can't be read"));
  }

  @Test
  void theAppsOwnFilesAreInTheQuestionsFolder() {
    assertThat(QuestionBank.FOLDER).isEqualTo("questions/");
    // Whatever files the app has so far are read without an error.
    final QuestionBank real = new QuestionBank(Fixtures.props());
    assertThat(real.questions("dune")).isEmpty();
  }
}
