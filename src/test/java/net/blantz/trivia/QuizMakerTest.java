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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class QuizMakerTest {

  private static final String[] EXPECTED = {
    "L31 L18 L21 L28",
    "L34 L6 L10 L31",
    "P12 P1 P21 P4",
    "L28 L2 L20 L27",
    "P17 P8 P15 P16",
    "L33 L3 L11 L21",
    "P35 P13 P31 P1",
    "P33 P23 P11 P36",
    "L27 L37 L22 L13",
    "P19 P5 P32 P8",
  };

  @Test
  void theSameTopicLevelAndSeedMakeTheSameQuiz() {
    final List<Question> bank = Fixtures.bank(40, 40);
    final Quiz quiz = QuizMaker.make("star-trek", Level.MEDIUM, 42, bank);

    assertThat(quiz).isEqualTo(QuizMaker.make("star-trek", Level.MEDIUM, 42, bank));
    assertThat(quiz.topic()).isEqualTo("star-trek");
    assertThat(quiz.level()).isEqualTo("medium");
    assertThat(quiz.seed()).isEqualTo(42);
    assertThat(quiz.items())
        .isNotEqualTo(QuizMaker.make("star-trek", Level.MEDIUM, 43, bank).items());
    // The level is part of the draw: the same seed asks other questions at another level.
    assertThat(QuizMaker.make("star-trek", Level.EASY, 42, Fixtures.bank(10, 0)).items())
        .extracting(Quiz.Item::question)
        .isNotEqualTo(
            QuizMaker.make("star-trek", Level.HARD, 42, Fixtures.bank(10, 0)).items().stream()
                .map(Quiz.Item::question)
                .toList());
  }

  @Test
  void aSeedAndLevelAlwaysDrawTheSameQuestionsInTheSameOrder() {
    final Quiz quiz = QuizMaker.make("t", Level.MEDIUM, 42, Fixtures.bank(40, 40));
    assertThat(quiz.items())
        .extracting(i -> String.join(" ", i.choices()))
        .containsExactly(EXPECTED);
  }

  @Test
  void aQuizAsksAsManyDifferentQuestionsAsItsLevelSays() {
    for (final Level level : Level.values()) {
      final Quiz quiz = QuizMaker.make("t", level, 7, Fixtures.bank(100, 100));
      assertThat(quiz.items()).hasSize(level.questions());
      assertThat(quiz.items()).extracting(Quiz.Item::question).doesNotHaveDuplicates();
      for (final Quiz.Item item : quiz.items()) {
        assertThat(item.choices()).hasSize(level.choices()).doesNotHaveDuplicates();
      }
    }
  }

  @Test
  void theRightAnswerIsAmongTheChoicesWithItsSentence() {
    final Quiz quiz = QuizMaker.make("t", Level.HARD, 1, Fixtures.bank(30, 30));
    final Set<Integer> places = new HashSet<>();
    for (final Quiz.Item item : quiz.items()) {
      final String right = item.choices().get(item.answer());
      assertThat(item.question()).isEqualTo("Which one is " + right + "?");
      assertThat(item.because()).isEqualTo(right + " is this one.");
      places.add(item.answer());
    }
    // The right answer is not always in the same place.
    assertThat(places).hasSizeGreaterThan(1);
  }

  @Test
  void wrongAnswersAreDrawnFromAllTheOthersNotTheFirstOnes() {
    // Many of one kind: the wrong answers are not just the first of that kind in the file.
    final List<Question> people = Fixtures.bank(40, 0);
    assertThat(wrongAnswers(QuizMaker.make("t", Level.HARD, 5, people)))
        .anyMatch(name -> people.stream().skip(6).anyMatch(q -> q.article().equals(name)));

    // One of a kind among many of another: its wrong answers are not the first of the others.
    final List<Question> mixed = new ArrayList<>(Fixtures.bank(0, 40));
    mixed.add(0, Fixtures.question("Alone", "ship"));
    final List<String> offered = new ArrayList<>();
    for (int seed = 1; seed <= 20; seed++) {
      QuizMaker.make("t", Level.HARD, seed, mixed).items().stream()
          .filter(item -> "Alone".equals(item.choices().get(item.answer())))
          .forEach(item -> offered.addAll(item.choices()));
    }
    assertThat(offered)
        .anyMatch(name -> mixed.stream().skip(6).anyMatch(q -> q.article().equals(name)));
  }

  private static List<String> wrongAnswers(final Quiz quiz) {
    return quiz.items().stream()
        .flatMap(
            item ->
                item.choices().stream()
                    .filter(name -> !name.equals(item.choices().get(item.answer()))))
        .toList();
  }

  @Test
  void wrongAnswersAreOtherArticlesOfTheSameKind() {
    final Quiz quiz = QuizMaker.make("t", Level.HARD, 3, Fixtures.bank(30, 30));
    for (final Quiz.Item item : quiz.items()) {
      final char kind = item.choices().get(item.answer()).charAt(0);
      assertThat(item.choices()).allMatch(c -> c.charAt(0) == kind);
    }
  }

  @Test
  void whenAKindRunsOutOtherKindsFillIn() {
    // One place among characters: its wrong answers can only be characters.
    final Quiz quiz = QuizMaker.make("t", Level.EASY, 5, Fixtures.bank(9, 1));
    final Quiz.Item place =
        quiz.items().stream()
            .filter(i -> i.choices().get(i.answer()).equals("L0"))
            .findFirst()
            .orElseThrow();
    assertThat(place.choices()).hasSize(3).doesNotHaveDuplicates();
    assertThat(place.choices()).filteredOn(c -> c.startsWith("P")).hasSize(2);

    // Two places and many characters: a place's wrong answers start with the other place.
    for (final Quiz.Item item : QuizMaker.make("t", Level.EASY, 5, Fixtures.bank(8, 2)).items()) {
      if (item.choices().get(item.answer()).startsWith("L")) {
        assertThat(item.choices()).contains("L0", "L1");
      }
    }
  }

  @Test
  void easyQuestionsComeFromTheBestKnownArticlesOnly() {
    final List<Question> bank = Fixtures.bank(200, 0);
    for (long seed = 1; seed <= 20; seed++) {
      for (final Quiz.Item item : QuizMaker.make("t", Level.EASY, seed, bank).items()) {
        final String right = item.choices().get(item.answer());
        assertThat(Integer.parseInt(right.substring(1))).isLessThan(Level.EASY.pool());
      }
    }
    // The pool's last article can be asked about, and hard reaches past easy's pool.
    final Set<String> asked = new HashSet<>();
    final Set<String> askedHard = new HashSet<>();
    for (long seed = 1; seed <= 300; seed++) {
      QuizMaker.make("t", Level.EASY, seed, bank)
          .items()
          .forEach(i -> asked.add(i.choices().get(i.answer())));
      QuizMaker.make("t", Level.HARD, seed, bank)
          .items()
          .forEach(i -> askedHard.add(i.choices().get(i.answer())));
    }
    assertThat(asked).contains("P0", "P49").hasSize(50);
    assertThat(askedHard).contains("P199");
  }

  @Test
  void aSmallBankMakesAShorterQuizWithFewerChoices() {
    final Quiz quiz = QuizMaker.make("t", Level.HARD, 1, Fixtures.bank(2, 1));
    assertThat(quiz.items()).hasSize(3);
    for (final Quiz.Item item : quiz.items()) {
      assertThat(item.choices()).containsExactlyInAnyOrder("P0", "P1", "L0");
    }
    assertThat(QuizMaker.make("t", Level.EASY, 1, List.of()).items()).isEmpty();
  }
}
