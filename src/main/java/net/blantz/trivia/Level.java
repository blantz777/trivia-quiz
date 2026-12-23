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
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** How hard a quiz is: how many questions, how many answers to choose from, how well known. */
public enum Level {
  /** The best-known names only, three answers each. */
  EASY("Easy", 10, 3, 50, "The best-known names"),
  /** Lesser-known names too, four answers each. */
  MEDIUM("Medium", 10, 4, 120, "Lesser-known names too"),
  /** Every question the topic has, five answers each. */
  HARD("Hard", 15, 5, Integer.MAX_VALUE, "Anything in the library");

  private final String label;
  private final int questions;
  private final int choices;
  private final int pool;
  private final String hint;

  Level(
      final String label,
      final int questions,
      final int choices,
      final int pool,
      final String hint) {
    this.label = label;
    this.questions = questions;
    this.choices = choices;
    this.pool = pool;
    this.hint = hint;
  }

  /** The level with this id ("easy"). */
  public static Optional<Level> of(final @Nullable String id) {
    return Arrays.stream(values()).filter(l -> l.id().equals(id)).findFirst();
  }

  public String id() {
    return name().toLowerCase(Locale.ROOT);
  }

  public String label() {
    return label;
  }

  /** How many questions a quiz asks. */
  public int questions() {
    return questions;
  }

  /** How many answers each question offers, the right one among them. */
  public int choices() {
    return choices;
  }

  /** Questions are drawn from this many of the topic's best-known articles. */
  public int pool() {
    return pool;
  }

  public String hint() {
    return hint;
  }
}
