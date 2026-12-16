package com.lantz.trivia;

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
