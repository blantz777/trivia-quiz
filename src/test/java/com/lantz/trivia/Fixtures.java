package com.lantz.trivia;

import com.lantz.trivia.TriviaProperties.Topic;
import java.util.ArrayList;
import java.util.List;

/** Settings, topics and questions for tests. */
final class Fixtures {

  static final Topic TREK = new Topic("star-trek", "Star Trek", "🖖", "memory-alpha");
  static final Topic WARS = new Topic("star-wars", "Star Wars", "🌌", "wookieepedia");
  static final Topic MARVEL = new Topic("marvel", "Marvel", "🦸", "marvel-database");

  private Fixtures() {}

  static TriviaProperties props() {
    return props(3);
  }

  /** Settings that ask for this many questions. */
  static TriviaProperties props(final int questions) {
    return new TriviaProperties(
        List.of(TREK, WARS, MARVEL),
        "http://x",
        "",
        "documents",
        2,
        50,
        questions,
        4,
        List.of("birthday:"),
        List.of("Trekkie"),
        "http://x/ollama/node",
        "writer",
        32_768,
        "low",
        "checker",
        16_384,
        "false",
        5);
  }

  static Question question(final String article, final String kind) {
    return new Question(article, kind, "Which one is " + article + "?", article + " is this one.");
  }

  /** A bank of {@code people} characters (P0, P1, ...) and then {@code places} places (L0, ...). */
  static List<Question> bank(final int people, final int places) {
    final List<Question> bank = new ArrayList<>();
    for (int i = 0; i < people; i++) bank.add(question("P" + i, "character"));
    for (int i = 0; i < places; i++) bank.add(question("L" + i, "place"));
    return bank;
  }
}
