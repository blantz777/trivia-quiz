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

import java.util.List;

/**
 * A quiz.
 *
 * @param topic its topic's id
 * @param level its level's id
 * @param seed what it was drawn from: the same topic, level and seed make the same quiz
 * @param items its questions, in order
 */
public record Quiz(String topic, String level, long seed, List<Item> items) {

  /** A list that never changes. */
  public Quiz {
    items = List.copyOf(items);
  }

  /**
   * One question with its answers to choose from.
   *
   * @param question the question
   * @param choices the answers on offer
   * @param answer which of them is right, from 0
   * @param because a sentence of the article that bears the right answer out
   */
  public record Item(String question, List<String> choices, int answer, String because) {

    /** A list that never changes. */
    public Item {
      choices = List.copyOf(choices);
    }
  }
}
