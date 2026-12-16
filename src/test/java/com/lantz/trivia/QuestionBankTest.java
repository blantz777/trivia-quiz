package com.lantz.trivia;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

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
  void theAppsOwnFilesAreInTheQuestionsFolder() {
    assertThat(QuestionBank.FOLDER).isEqualTo("questions/");
    // Whatever files the app has so far are read without an error.
    final QuestionBank real = new QuestionBank(Fixtures.props());
    assertThat(real.questions("dune")).isEmpty();
  }
}
