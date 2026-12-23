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

import java.util.ArrayList;
import java.util.List;
import net.blantz.trivia.TriviaProperties.Topic;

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
