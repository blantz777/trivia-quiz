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
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Draws a quiz from a topic's questions: which are asked, and the wrong answers beside each. */
public final class QuizMaker {

  private QuizMaker() {}

  /**
   * A quiz. The same topic, level, seed and questions always make the same one.
   *
   * @param topic the topic's id
   * @param level how hard
   * @param seed what the drawing starts from
   * @param bank the topic's questions, best-known article first, one per article
   * @return the quiz: fewer questions than the level asks when the bank is small, and fewer choices
   *     when it has too few articles
   */
  public static Quiz make(
      final String topic, final Level level, final long seed, final List<Question> bank) {
    // The level is part of the draw, so the same seed is a different quiz at each level.
    final Random random = new Random(seed * 31 + level.id().hashCode());
    final List<Question> pool =
        new ArrayList<>(bank.subList(0, Math.min(level.pool(), bank.size())));
    Collections.shuffle(pool, random);
    final List<Quiz.Item> items = new ArrayList<>();
    for (final Question asked : pool.subList(0, Math.min(level.questions(), pool.size()))) {
      final List<String> choices = new ArrayList<>();
      choices.add(asked.article());
      choices.addAll(wrong(asked, bank, level.choices() - 1, random));
      Collections.shuffle(choices, random);
      items.add(
          new Quiz.Item(asked.text(), choices, choices.indexOf(asked.article()), asked.quote()));
    }
    return new Quiz(topic, level.id(), seed, items);
  }

  /**
   * Wrong answers for a question: other articles of the same kind first, and when those run out,
   * articles of any other kind.
   */
  private static List<String> wrong(
      final Question asked, final List<Question> bank, final int count, final Random random) {
    final List<String> siblings = new ArrayList<>();
    final List<String> others = new ArrayList<>();
    for (final Question q : bank) {
      if (q.article().equals(asked.article())) continue;
      (q.kind().equals(asked.kind()) ? siblings : others).add(q.article());
    }
    Collections.shuffle(siblings, random);
    Collections.shuffle(others, random);
    siblings.addAll(others);
    return siblings.subList(0, Math.min(count, siblings.size()));
  }
}
