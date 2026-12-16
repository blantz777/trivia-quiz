package com.lantz.trivia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class QuizControllerTest {

  private static final List<Question> BANK = Fixtures.bank(20, 20);

  private final QuestionBank bank = mock(QuestionBank.class);
  private QuizController controller;

  @BeforeEach
  void setUp() {
    when(bank.questions("star-trek")).thenReturn(BANK);
    when(bank.questions("star-wars")).thenReturn(BANK.subList(0, 4));
    when(bank.questions("marvel")).thenReturn(BANK.subList(0, 5));
    controller = new QuizController(Fixtures.props(), bank, () -> 777L);
  }

  @Test
  void offersTheTopicsAndTheLevels() {
    final Map<String, Object> choices = controller.choices();
    assertThat(choices.get("topics"))
        .isEqualTo(
            List.of(
                Map.of("id", "star-trek", "label", "Star Trek", "emoji", "🖖", "questions", 40),
                Map.of("id", "star-wars", "label", "Star Wars", "emoji", "🌌", "questions", 4),
                Map.of("id", "marvel", "label", "Marvel", "emoji", "🦸", "questions", 5)));
    assertThat((List<?>) choices.get("levels"))
        .hasSize(3)
        .first()
        .isEqualTo(
            Map.of(
                "id", "easy",
                "label", "Easy",
                "questions", 10,
                "choices", 3,
                "hint", "The best-known names"));
  }

  @Test
  void makesAQuizFromTheTopicsQuestions() {
    final ResponseEntity<Object> res = controller.quiz("star-trek", "easy", 5L);
    assertThat(res.getStatusCode().value()).isEqualTo(200);
    assertThat(res.getBody()).isEqualTo(QuizMaker.make("star-trek", Level.EASY, 5, BANK));
  }

  @Test
  void withoutASeedOneIsDrawn() {
    assertThat(controller.quiz("star-trek", "hard", null).getBody())
        .isEqualTo(QuizMaker.make("star-trek", Level.HARD, 777, BANK));
  }

  @Test
  void theAppsOwnSeedsAreSmallAndPositive() {
    final QuizController real = new QuizController(Fixtures.props(), bank);
    for (int i = 0; i < 50; i++) {
      final Quiz quiz = (Quiz) real.quiz("star-trek", "easy", null).getBody();
      assertThat(quiz.seed()).isBetween(1L, QuizController.MAX_SEED - 1);
    }
  }

  @Test
  void anUnknownTopicOrLevelIsNotFound() {
    for (final ResponseEntity<Object> res :
        List.of(
            controller.quiz("dune", "easy", 1L),
            controller.quiz(null, "easy", 1L),
            controller.quiz("star-trek", "impossible", 1L),
            controller.quiz("star-trek", null, 1L))) {
      assertThat(res.getStatusCode().value()).isEqualTo(404);
      assertThat(res.getBody()).isEqualTo(Map.of("error", "There is no such topic or level."));
    }
  }

  @Test
  void aTopicWithTooFewQuestionsMakesNoQuiz() {
    final ResponseEntity<Object> res = controller.quiz("star-wars", "easy", 1L);
    assertThat(res.getStatusCode().value()).isEqualTo(503);
    assertThat(res.getBody())
        .isEqualTo(Map.of("error", "This topic has too few questions for a quiz."));
    // Five is enough.
    assertThat(controller.quiz("marvel", "easy", 1L).getStatusCode().value()).isEqualTo(200);
  }
}
