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

import org.junit.jupiter.api.Test;

class LevelTest {

  @Test
  void aLevelIsFoundByItsId() {
    assertThat(Level.of("easy")).contains(Level.EASY);
    assertThat(Level.of("medium")).contains(Level.MEDIUM);
    assertThat(Level.of("hard")).contains(Level.HARD);
    assertThat(Level.of("EASY")).isEmpty();
    assertThat(Level.of("impossible")).isEmpty();
    assertThat(Level.of(null)).isEmpty();
  }

  @Test
  void harderLevelsAskMoreOfferMoreAnswersAndReachFurther() {
    assertThat(Level.EASY.label()).isEqualTo("Easy");
    assertThat(Level.EASY.questions()).isEqualTo(10);
    assertThat(Level.EASY.choices()).isEqualTo(3);
    assertThat(Level.EASY.pool()).isEqualTo(50);
    assertThat(Level.EASY.hint()).isEqualTo("The best-known names");
    assertThat(Level.MEDIUM.choices()).isEqualTo(4);
    assertThat(Level.MEDIUM.pool()).isEqualTo(120);
    assertThat(Level.HARD.questions()).isEqualTo(15);
    assertThat(Level.HARD.choices()).isEqualTo(5);
    assertThat(Level.HARD.pool()).isEqualTo(Integer.MAX_VALUE);
  }
}
