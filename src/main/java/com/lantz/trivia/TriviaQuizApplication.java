package com.lantz.trivia;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/** Trivia Quiz: multiple-choice questions about the worlds in the document collection. */
@SpringBootApplication
@EnableConfigurationProperties(TriviaProperties.class)
// Not a utility class: Spring instantiates (and CGLIB-proxies) it as a @Configuration, so it needs
// a non-private constructor. Same targeted suppression as the other apps in this workspace.
@SuppressWarnings("PMD.UseUtilityClass")
public class TriviaQuizApplication {

  public static void main(final String[] args) {
    SpringApplication.run(TriviaQuizApplication.class, args);
  }
}
