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

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.blantz.appcommons.Words;
import net.blantz.cloudchat.CloudChatException;
import net.blantz.cloudchat.CloudChatProvider;
import net.blantz.cloudchat.CloudChatRequest;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Writes one question about an article, ahead of time. A model writes it from the article's start;
 * then it is checked: the question may not give its answer away, the sentence it rests on must be
 * in the text word for word, and a second model that reads the text and the question, but not the
 * answer, must come up with the article's name.
 */
public class QuestionWriter {

  /** What an article can be about. Wrong answers are drawn from articles of the same kind. */
  static final List<String> KINDS =
      List.of("character", "species", "place", "ship", "organization", "object", "event", "other");

  static final String OTHER = "other";

  /** The writer's answer for an article that is not about one thing inside the story. */
  static final String NONE = "none";

  /** How often a question is asked for before the article is given up on. */
  static final int ATTEMPTS = 3;

  static final int MIN_QUESTION = 20;
  static final int MAX_QUESTION = 240;
  static final int MIN_QUOTE = 20;
  static final int MAX_QUOTE = 400;

  /** A name's words shorter than this give nothing away ("of", "T."). */
  static final int MIN_WORD = 3;

  /** Two words that begin with the same this many letters are taken as forms of one word. */
  static final int STEM = 5;

  /** A check's answer this short must be the whole name, not a part of it. */
  static final int MIN_PART = 4;

  private static final Logger LOG = LoggerFactory.getLogger(QuestionWriter.class);
  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final Pattern NOT_WORD = Pattern.compile("[^\\p{L}\\p{N}]+");
  private static final Pattern OPENING = Pattern.compile("^(Which|Who|Whose|What|Where)\\b");

  /** Words of a question about the article or its page, not about the thing in the story. */
  private static final Pattern ABOUT_THE_TEXT =
      Pattern.compile(
          "\\b(articles?|pages?|wiki|in the template|this description|described (here|in))\\b",
          Pattern.CASE_INSENSITIVE);

  private static final Pattern SPACES = Pattern.compile("\\s+");
  private static final Set<String> SMALL_WORDS = Set.of("the", "and", "for", "von", "van");

  private static final String WRITE_SYSTEM =
      "You write trivia questions for a family quiz. Answer with one JSON object and nothing"
          + " else.";

  private static final String CHECK_SYSTEM =
      "You answer quiz questions from a text. Answer with the name only: no sentence, no"
          + " explanation.";

  private final CloudChatProvider chat;
  private final String writeModel;
  private final String checkModel;

  /** One try: a question, or why there is none. */
  private record Try(@Nullable Question question, String refused) {}

  /**
   * @param chat where the models are asked
   * @param writeModel the model that writes
   * @param checkModel the model that answers the question as a check
   */
  public QuestionWriter(
      final CloudChatProvider chat, final String writeModel, final String checkModel) {
    this.chat = chat;
    this.writeModel = writeModel;
    this.checkModel = checkModel;
  }

  /**
   * A question about an article.
   *
   * @param name what the article is about: the answer
   * @param text the article's start
   * @return the question, or empty when no try passed its checks or a model couldn't be asked
   */
  public Optional<Question> write(final String name, final String text) {
    String refused = "";
    for (int i = 0; i < ATTEMPTS; i++) {
      final Try attempt;
      try {
        attempt = attempt(name, text, refused);
      } catch (final CloudChatException e) {
        LOG.warn("{}: no question, {}", name, e.getMessage());
        return Optional.empty();
      }
      if (attempt.question() != null) return Optional.of(attempt.question());
      refused = attempt.refused();
      if (NONE.equals(refused)) {
        LOG.info("{}: not about one thing inside the story", name);
        return Optional.empty();
      }
      LOG.info("{}: try {} refused, {}", name, i + 1, refused);
    }
    return Optional.empty();
  }

  private Try attempt(final String name, final String text, final String refusedBefore) {
    final String again =
        refusedBefore.isEmpty() ? "" : "An earlier try was refused: " + refusedBefore + ".\n";
    final String reply =
        chat.send(
                CloudChatRequest.of(
                        writeModel, WRITE_SYSTEM, List.of(), writePrompt(name, again, text))
                    .withMaxTokens(4000)
                    .withTemperature(0.4))
            .text();
    final JsonNode draft = json(reply);
    if (draft == null) return refused("the answer was not a JSON object");
    final String kind = draft.path("kind").asText().strip().toLowerCase(Locale.ROOT);
    if (NONE.equals(kind)) return new Try(null, NONE);

    final String question = Words.clean(draft.path("question").asText(), MAX_QUESTION + 1);
    if (question.length() < MIN_QUESTION
        || question.length() > MAX_QUESTION
        || !question.endsWith("?")
        || !OPENING.matcher(question).find()) {
      return refused(
          "the question must be one sentence of at most 30 words that begins with Which, Who,"
              + " What or Where and ends in ?");
    }
    if (ABOUT_THE_TEXT.matcher(question).find()) {
      return refused(
          "the question must be about the thing in the story, and may not mention an article, a"
              + " page, a wiki or a description");
    }
    final Optional<String> given = givenAway(name, question);
    if (given.isPresent()) return refused("the question used the word \"" + given.get() + "\"");

    final String quote = Words.clean(draft.path("quote").asText(), MAX_QUOTE);
    if (quote.length() < MIN_QUOTE || !plain(text).contains(plain(quote))) {
      return refused("the quote must be one sentence copied from the text exactly");
    }

    final String answer =
        chat.send(
                CloudChatRequest.of(
                        checkModel, CHECK_SYSTEM, List.of(), checkPrompt(question, text))
                    .withMaxTokens(1000)
                    .withTemperature(0.0))
            .text();
    if (!same(name, answer)) {
      return refused(
          "a reader of the text answered \"" + Words.clean(answer, 60) + "\", so it fits another");
    }
    return new Try(new Question(name, KINDS.contains(kind) ? kind : OTHER, question, quote), "");
  }

  private static String writePrompt(final String name, final String again, final String text) {
    return """
      Below is the start of an encyclopedia article titled "%1$s".

      Write one trivia question whose answer is exactly "%1$s".
      - The question must not use the name "%1$s" or any word of it.
      - It begins with Which, Who, What or Where.
      - It gives two or three facts from the text, enough that nothing else fits.
      - Only facts from inside the story: no actors, writers, episodes, films or how it was made.
      - One sentence, at most 30 words, ending with a question mark.
      Also give "kind", what "%1$s" is, one of: %2$s.
      If the article is not about one thing inside the story (it is a list, or about the making of
      the stories, their models, props or merchandise, or it is about a company, a magazine, a
      book, a game, another show, an actor, or something of the real world such as a holiday, a war
      or a country), answer only {"kind": "none"}.
      Never write about "the article" or "the page": the question is about the thing itself.
      Also give "quote": one sentence copied word for word from the text that bears the question out.
      %3$s
      JSON: {"kind": "...", "question": "...", "quote": "..."}

      Text:
      %4$s
      """
        .formatted(name, String.join(", ", KINDS), again, text);
  }

  private static String checkPrompt(final String question, final String text) {
    return """
      Question: %s

      Answer from this text alone, with the name of the one person, place or thing asked for.

      Text:
      %s
      """
        .formatted(question, text);
  }

  private static Try refused(final String why) {
    return new Try(null, why);
  }

  /** The JSON object in a model's answer, which may come with words or a code fence around it. */
  static @Nullable JsonNode json(final String reply) {
    final int from = reply.indexOf('{');
    final int to = reply.lastIndexOf('}');
    if (from < 0 || to < from) return null;
    try {
      return MAPPER.readTree(reply.substring(from, to + 1));
    } catch (final JsonProcessingException e) {
      return null;
    }
  }

  /**
   * The first word of the name that the question uses, which would give the answer away. A longer
   * word is also given away by a word that begins as it does ("Cardassia" for "Cardassian") or that
   * has it inside ("Hellfrost" for "Frost").
   */
  static Optional<String> givenAway(final String name, final String question) {
    final Set<String> used = words(question).collect(Collectors.toSet());
    final Set<String> stems =
        used.stream()
            .filter(w -> w.length() >= STEM)
            .map(w -> w.substring(0, STEM))
            .collect(Collectors.toSet());
    final List<String> parts =
        words(name).filter(w -> w.length() >= MIN_WORD && !SMALL_WORDS.contains(w)).toList();
    // A name of one word can be hidden inside a longer one; a name of several is not looked for
    // inside other words ("mission" is in "permission").
    final boolean alone = parts.size() == 1;
    return parts.stream()
        .filter(
            w ->
                used.contains(w)
                    || (w.length() >= STEM
                        && (stems.contains(w.substring(0, STEM))
                            || (alone && used.stream().anyMatch(u -> u.contains(w))))))
        .findFirst();
  }

  /** Whether a check's answer names the article: the name, more than it, or a good part of it. */
  static boolean same(final String name, final String answer) {
    final String wanted = letters(name);
    final String got = letters(answer);
    return got.contains(wanted) || (got.length() >= MIN_PART && wanted.contains(got));
  }

  private static Stream<String> words(final String text) {
    return Arrays.stream(NOT_WORD.split(text.toLowerCase(Locale.ROOT)));
  }

  private static String letters(final String text) {
    return NOT_WORD.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("");
  }

  /** Text for comparing: lower case, one space between words, plain quotes and dashes. */
  static String plain(final String text) {
    return SPACES
        .matcher(
            text.toLowerCase(Locale.ROOT)
                .replace('’', '\'')
                .replace('‘', '\'')
                .replace('“', '"')
                .replace('”', '"')
                .replace('–', '-')
                .replace('—', '-'))
        .replaceAll(" ")
        .strip();
  }
}
