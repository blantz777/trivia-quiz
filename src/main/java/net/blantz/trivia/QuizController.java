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

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongSupplier;
import net.blantz.trivia.TriviaProperties.Topic;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The page's API: the topics and levels on offer, and a quiz. */
@RestController
@RequestMapping("/api")
public class QuizController {

  /** A topic with fewer questions than this makes no quiz. */
  static final int MIN_QUESTIONS = 5;

  static final long MAX_SEED = 1_000_000;

  private final TriviaProperties props;
  private final QuestionBank bank;
  private final LongSupplier seeds;

  @Autowired
  public QuizController(final TriviaProperties props, final QuestionBank bank) {
    this(props, bank, () -> ThreadLocalRandom.current().nextLong(1, MAX_SEED));
  }

  QuizController(final TriviaProperties props, final QuestionBank bank, final LongSupplier seeds) {
    this.props = props;
    this.bank = bank;
    this.seeds = seeds;
  }

  /** What the page offers: the topics and the levels. */
  @GetMapping("/choices")
  public Map<String, Object> choices() {
    final Map<String, Object> view = new LinkedHashMap<>();
    view.put(
        "topics",
        props.topics().stream()
            .map(
                t ->
                    Map.of(
                        "id", t.id(),
                        "label", t.label(),
                        "emoji", t.emoji(),
                        "questions", bank.questions(t.id()).size()))
            .toList());
    view.put(
        "levels",
        Arrays.stream(Level.values())
            .map(
                l ->
                    Map.of(
                        "id", l.id(),
                        "label", l.label(),
                        "questions", l.questions(),
                        "choices", l.choices(),
                        "hint", l.hint()))
            .toList());
    return view;
  }

  /**
   * A quiz. The same topic, level and seed give the same quiz for as long as the topic's questions
   * stay the same; without a seed a new one is drawn.
   */
  @GetMapping("/quiz")
  public ResponseEntity<Object> quiz(
      @RequestParam(required = false) final @Nullable String topic,
      @RequestParam(required = false) final @Nullable String level,
      @RequestParam(required = false) final @Nullable Long seed) {
    final Optional<Topic> chosen = props.topic(topic);
    final Optional<Level> hard = Level.of(level);
    if (chosen.isEmpty() || hard.isEmpty()) {
      return error(HttpStatus.NOT_FOUND, "There is no such topic or level.");
    }
    final List<Question> questions = bank.questions(chosen.get().id());
    if (questions.size() < MIN_QUESTIONS) {
      return error(HttpStatus.SERVICE_UNAVAILABLE, "This topic has too few questions for a quiz.");
    }
    return ResponseEntity.ok(
        QuizMaker.make(
            chosen.get().id(), hard.get(), seed == null ? seeds.getAsLong() : seed, questions));
  }

  private static ResponseEntity<Object> error(final HttpStatus status, final String message) {
    return ResponseEntity.status(status).body(Map.of("error", message));
  }
}
