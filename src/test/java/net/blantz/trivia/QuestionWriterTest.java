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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.blantz.cloudchat.CloudChatException;
import net.blantz.cloudchat.CloudChatProvider;
import net.blantz.cloudchat.CloudChatRequest;
import net.blantz.cloudchat.CloudChatResponse;
import org.junit.jupiter.api.Test;

class QuestionWriterTest {

  private static final String TEXT =
      "# Worf\n\nspecies: Klingon\n\nWorf was the first Klingon in Starfleet.\n"
          + "He served aboard the USS Enterprise-D   and “Deep Space 9” – for years.";

  private static final String GOOD =
      "{\"kind\": \"Character\", \"question\": \"Who was the first Klingon to serve in"
          + " Starfleet?\", \"quote\": \"Worf was the first Klingon in Starfleet.\"}";

  /** Answers with what it is given, in turn; an exception given is thrown. */
  private static final class Chat implements CloudChatProvider {
    private final Deque<Object> replies = new ArrayDeque<>();
    private final List<CloudChatRequest> asked = new ArrayList<>();

    Chat(final Object... replies) {
      this.replies.addAll(List.of(replies));
    }

    @Override
    public String name() {
      return "test";
    }

    @Override
    public CloudChatResponse send(final CloudChatRequest request) {
      asked.add(request);
      final Object reply = replies.remove();
      if (reply instanceof CloudChatException e) throw e;
      return new CloudChatResponse((String) reply, "stop");
    }
  }

  private static QuestionWriter writer(final Chat chat) {
    return new QuestionWriter(chat, "writer", "checker");
  }

  @Test
  void aQuestionIsWrittenByOneModelAndAnsweredByAnotherAsACheck() {
    final Chat chat =
        new Chat("Here it is:\n```json\n" + GOOD + "\n```\n**Sources:** Worf", "Worf");

    assertThat(writer(chat).write("Worf", TEXT))
        .contains(
            new Question(
                "Worf",
                "character",
                "Who was the first Klingon to serve in Starfleet?",
                "Worf was the first Klingon in Starfleet."));

    assertThat(chat.asked).hasSize(2);
    final CloudChatRequest write = chat.asked.get(0);
    assertThat(write.model()).isEqualTo("writer");
    assertThat(write.system()).contains("one JSON object");
    assertThat(write.userPrompt())
        .contains("article titled \"Worf\"")
        .contains("answer is exactly \"Worf\"")
        .contains("one of: character, species, place, ship, organization, object, event, other.")
        .contains("{\"kind\": \"none\"}")
        .contains("Text:\n" + TEXT)
        .doesNotContain("An earlier try");
    assertThat(write.maxTokens()).isEqualTo(4000);
    assertThat(write.temperature()).isEqualTo(0.4);
    final CloudChatRequest check = chat.asked.get(1);
    assertThat(check.model()).isEqualTo("checker");
    assertThat(check.system()).contains("the name only");
    assertThat(check.userPrompt())
        .startsWith("Question: Who was the first Klingon to serve in Starfleet?\n")
        .contains("Text:\n" + TEXT);
    assertThat(check.maxTokens()).isEqualTo(1000);
    assertThat(check.temperature()).isEqualTo(0.0);
  }

  @Test
  void aRefusedTryIsToldToTheNextOne() {
    final Chat chat = new Chat("no json here", GOOD, "It is Worf.");

    assertThat(writer(chat).write("Worf", TEXT)).isPresent();

    assertThat(chat.asked).hasSize(3);
    assertThat(chat.asked.get(1).userPrompt())
        .contains("An earlier try was refused: the answer was not a JSON object.\n");
  }

  @Test
  void afterThreeRefusedTriesTheArticleIsGivenUpOn() {
    final Chat chat = new Chat("{", "}{", "{\"question\": 1");
    assertThat(writer(chat).write("Worf", TEXT)).isEmpty();
    assertThat(chat.asked).hasSize(3);
    assertThat(QuestionWriter.ATTEMPTS).isEqualTo(3);
  }

  @Test
  void anArticleThatIsNotAboutOneThingInsideTheStoryIsGivenUpOnAtOnce() {
    final Chat chat = new Chat("{\"kind\": \" None \"}");
    assertThat(writer(chat).write("Studio models", TEXT)).isEmpty();
    assertThat(chat.asked).hasSize(1);
  }

  @Test
  void whenAModelCantBeAskedThereIsNoQuestion() {
    final Chat down = new Chat(new CloudChatException("router error (connection failed)", null));
    assertThat(writer(down).write("Worf", TEXT)).isEmpty();
    assertThat(down.asked).hasSize(1);

    final Chat checkDown = new Chat(GOOD, new CloudChatException("router error (HTTP 500)", null));
    assertThat(writer(checkDown).write("Worf", TEXT)).isEmpty();
    assertThat(checkDown.asked).hasSize(2);
  }

  private static String draft(final String kind, final String question, final String quote) {
    return "{\"kind\": \""
        + kind
        + "\", \"question\": \""
        + question
        + "\", \"quote\": \""
        + quote
        + "\"}";
  }

  /** What the second try is told about the first, which is given this draft. */
  private static String refusal(final String firstDraft, final String... checkAnswer) {
    final List<Object> replies = new ArrayList<>(List.of(firstDraft));
    replies.addAll(List.of(checkAnswer));
    replies.add("{\"kind\": \"none\"}");
    final Chat chat = new Chat(replies.toArray());
    assertThat(writer(chat).write("Worf", TEXT)).isEmpty();
    final String told = chat.asked.get(chat.asked.size() - 1).userPrompt();
    return told.substring(
        told.indexOf("An earlier try was refused: ") + 28, told.indexOf(".\n\nJSON"));
  }

  @Test
  void aQuestionMustBeOneShortSentenceThatAsks() {
    final String quote = "Worf was the first Klingon in Starfleet.";
    final String shape =
        "the question must be one sentence of at most 30 words that begins with Which, Who, What"
            + " or Where and ends in ?";
    assertThat(refusal(draft("character", "Who is he?", quote))).isEqualTo(shape);
    // One letter over the longest, though it begins and ends as a question should.
    final String tooLong = "Who " + "x".repeat(QuestionWriter.MAX_QUESTION - 4) + "?";
    assertThat(tooLong).hasSize(QuestionWriter.MAX_QUESTION + 1);
    assertThat(refusal(draft("character", tooLong, quote))).isEqualTo(shape);
    assertThat(refusal(draft("character", "Who " + "was ".repeat(60) + "he?", quote)))
        .isEqualTo(shape);
    assertThat(refusal(draft("character", "Who was the first Klingon in Starfleet.", quote)))
        .isEqualTo(shape);
    assertThat(refusal(draft("character", "He was the first Klingon in Starfleet?", quote)))
        .isEqualTo(shape);
    assertThat(refusal(draft("character", "Whoever was the first Klingon there?", quote)))
        .isEqualTo(shape);
    assertThat(refusal("{\"kind\": \"character\"}")).isEqualTo(shape);
  }

  @Test
  void aQuestionMayNotBeAboutTheArticleOrItsPage() {
    final String quote = "Worf was the first Klingon in Starfleet.";
    final String why =
        "the question must be about the thing in the story, and may not mention an article, a"
            + " page, a wiki or a description";
    for (final String question :
        List.of(
            "Which article tells of the first Klingon in Starfleet?",
            "Who is the first Klingon in Starfleet, as the page says?",
            "Which Klingon from the wiki served in Starfleet?",
            "Who is the first Klingon in Starfleet, described in the text?",
            "Which Klingon in Starfleet fits this description?")) {
      assertThat(refusal(draft("character", question, quote))).as(question).isEqualTo(why);
    }
    // "Pages" and "articles" inside other words, and the other words of the list, are fine.
    assertThat(QuestionWriter.givenAway("Gus", "Who is a pageant host?")).isEmpty();
  }

  @Test
  void theShortestAndLongestQuestionsArePassed() {
    final String quote = "Worf was the first Klingon in Starfleet.";
    final String shortest = "Who was the first K?";
    assertThat(shortest).hasSize(QuestionWriter.MIN_QUESTION);
    final String longest = "Who " + "x".repeat(QuestionWriter.MAX_QUESTION - 5) + "?";
    assertThat(longest).hasSize(QuestionWriter.MAX_QUESTION);
    for (final String question : List.of(shortest, longest, "Whose son joined Starfleet first?")) {
      assertThat(writer(new Chat(draft("character", question, quote), "Worf")).write("Worf", TEXT))
          .map(Question::text)
          .contains(question);
    }
  }

  @Test
  void aQuestionMayNotGiveItsAnswerAway() {
    assertThat(
            refusal(
                draft(
                    "character",
                    "Who is WORF, the first Klingon in Starfleet?",
                    "Worf was the first Klingon in Starfleet.")))
        .isEqualTo("the question used the word \"worf\"");

    assertThat(QuestionWriter.givenAway("Jean-Luc Picard", "Who is called Luc by friends?"))
        .contains("luc");
    assertThat(QuestionWriter.givenAway("Qo'noS", "Which world do Klingons call Nos?"))
        .contains("nos");
    // A word with the name inside it gives it away; a short name inside a longer word does not.
    assertThat(QuestionWriter.givenAway("Frost", "Who became Hellfrost and absorbed Deathstorm?"))
        .contains("frost");
    // Part of another word is not the word; small words and initials give nothing away.
    assertThat(QuestionWriter.givenAway("Data", "Who keeps a database of poems?")).isEmpty();
    assertThat(QuestionWriter.givenAway("James T. Kirk", "Who had a T as a middle initial?"))
        .isEmpty();
    assertThat(QuestionWriter.givenAway("Q", "Who said Q was here?")).isEmpty();
    assertThat(QuestionWriter.givenAway("The Doctor", "Who is the hologram of Voyager?")).isEmpty();
    assertThat(QuestionWriter.givenAway("The Doctor", "Who is the holographic doctor?"))
        .contains("doctor");
    assertThat(QuestionWriter.givenAway("Sons of Mogh", "Who are of the house and for it?"))
        .isEmpty();
    assertThat(QuestionWriter.givenAway("Tom and Van for Von", "Who are and for van von?"))
        .isEmpty();
    assertThat(QuestionWriter.givenAway("Tom and Van for Von", "Who is Tom?")).contains("tom");
    // Another form of a longer word gives it away too.
    assertThat(QuestionWriter.givenAway("Cardassian", "Which people live on Cardassia Prime?"))
        .contains("cardassian");
    assertThat(QuestionWriter.givenAway("Worf", "Who met the Klingon worfs?")).isEmpty();
    assertThat(QuestionWriter.givenAway("Bajoran", "Who lives on Bajor?")).contains("bajoran");
    assertThat(QuestionWriter.givenAway("Trill", "Who trims the hedge?")).isEmpty();
  }

  @Test
  void theQuoteMustBeInTheTextWordForWord() {
    final String asks = "Who was the first Klingon to serve in Starfleet?";
    final String copied = "the quote must be one sentence copied from the text exactly";
    assertThat(refusal(draft("character", asks, "Worf was the best Klingon in Starfleet.")))
        .isEqualTo(copied);
    assertThat(refusal(draft("character", asks, "Worf was"))).isEqualTo(copied);
    assertThat(refusal("{\"question\": \"" + asks + "\"}")).isEqualTo(copied);

    // Case, runs of white space, and curly quotes and long dashes written plainly don't matter.
    final String loose =
        "he served aboard the uss  enterprise-d and \\\"Deep Space 9\\\" - for years.";
    assertThat(writer(new Chat(draft("x", asks, loose), "Worf")).write("Worf", TEXT))
        .map(Question::quote)
        .contains("he served aboard the uss enterprise-d and \"Deep Space 9\" - for years.");
    assertThat(QuestionWriter.plain(" ‘A’  “B”\n–\t— C ")).isEqualTo("'a' \"b\" - - c");
    // The shortest quote passed.
    final String shortest = "the first Klingon in";
    assertThat(shortest).hasSize(QuestionWriter.MIN_QUOTE);
    assertThat(writer(new Chat(draft("x", asks, shortest), "Worf")).write("Worf", TEXT))
        .isPresent();
  }

  @Test
  void aQuestionThatAReaderAnswersWithAnotherNameIsRefused() {
    final String asks = "Who was the first Klingon to serve in Starfleet?";
    final String good = draft("character", asks, "Worf was the first Klingon in Starfleet.");
    assertThat(refusal(good, "Jadzia   Dax\n"))
        .isEqualTo("a reader of the text answered \"Jadzia Dax\", so it fits another");
    assertThat(refusal(good, "")).startsWith("a reader of the text answered \"\"");

    assertThat(QuestionWriter.same("Worf", "**Worf**, son of Mogh")).isTrue();
    assertThat(QuestionWriter.same("James T. Kirk", "kirk")).isTrue();
    assertThat(QuestionWriter.same("James T. Kirk", "James Kirk")).isFalse();
    assertThat(QuestionWriter.same("Qo'noS", "Qonos")).isTrue();
    // A part must be at least four letters: "Q" is not "Quark".
    assertThat(QuestionWriter.same("Quark", "Q")).isFalse();
    assertThat(QuestionWriter.same("Quark", "Qua")).isFalse();
    assertThat(QuestionWriter.same("Q", "Q")).isTrue();
    assertThat(QuestionWriter.same("Worf", "?!")).isFalse();
  }

  @Test
  void aKindThatIsNotOnTheListIsOther() {
    final String asks = "Who was the first Klingon to serve in Starfleet?";
    final String quote = "Worf was the first Klingon in Starfleet.";
    assertThat(writer(new Chat(draft("warrior", asks, quote), "Worf")).write("Worf", TEXT))
        .map(Question::kind)
        .contains("other");
    assertThat(writer(new Chat(draft(" SHIP ", asks, quote), "Worf")).write("Worf", TEXT))
        .map(Question::kind)
        .contains("ship");
    assertThat(QuestionWriter.KINDS).contains("other").doesNotContain("none");
  }

  @Test
  void theJsonObjectIsFoundAmongOtherWords() {
    assertThat(QuestionWriter.json("x {\"a\": {\"b\": 1}} y").path("a").path("b").asInt())
        .isEqualTo(1);
    assertThat(QuestionWriter.json("{}")).isNotNull();
    assertThat(QuestionWriter.json("no braces")).isNull();
    assertThat(QuestionWriter.json("} before {")).isNull();
    assertThat(QuestionWriter.json("only {")).isNull();
    assertThat(QuestionWriter.json("only }")).isNull();
    assertThat(QuestionWriter.json("{not json}")).isNull();
  }
}
