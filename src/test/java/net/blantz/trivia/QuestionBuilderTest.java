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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.blantz.appcommons.Library;
import net.blantz.appcommons.testing.DirectExecutorService;
import net.blantz.trivia.Articles.Article;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class QuestionBuilderTest {

  private final Articles articles = mock(Articles.class);
  private final Library library = mock(Library.class);
  private final QuestionWriter writer = mock(QuestionWriter.class);
  private final List<List<Question>> saved = new ArrayList<>();

  private QuestionBuilder builder(final int questions) {
    return new QuestionBuilder(
        articles, library, writer, Fixtures.props(questions), new DirectExecutorService());
  }

  /** Articles A0, A1, ...: each has text, and the writer writes a question about each. */
  private void articles(final int count) throws Exception {
    final List<Article> picked =
        IntStream.range(0, count).mapToObj(i -> new Article("m/A" + i + ".md", "A" + i)).toList();
    when(articles.of(Fixtures.TREK)).thenReturn(picked);
    when(library.opening(anyString(), any(Integer.class)))
        .thenAnswer(call -> "text of " + call.getArgument(0));
    when(writer.write(anyString(), anyString()))
        .thenAnswer(call -> Optional.of(Fixtures.question(call.getArgument(0), "character")));
  }

  @Test
  void aQuestionIsWrittenForEachArticleFromItsOpeningChunks() throws Exception {
    articles(2);

    assertThat(builder(10).build(Fixtures.TREK, List.of(), saved::add))
        .containsExactly(
            Fixtures.question("A0", "character"), Fixtures.question("A1", "character"));

    verify(library).opening("m/A0.md", 4);
    verify(writer).write("A0", "text of m/A0.md");
    verify(writer).write("A1", "text of m/A1.md");
    assertThat(saved).hasSize(1);
    assertThat(saved.get(0)).hasSize(2);
  }

  @Test
  void questionsWrittenBeforeAreKeptAndNotWrittenAgain() throws Exception {
    articles(3);
    final Question before = new Question("a1", "place", "Which one was written before?", "A1.");
    final Question gone = Fixtures.question("No longer picked", "other");

    assertThat(
            builder(10)
                .build(
                    Fixtures.TREK, List.of(before, gone, Fixtures.question("A1", "x")), saved::add))
        .containsExactly(
            Fixtures.question("A0", "character"), before, Fixtures.question("A2", "character"));

    verify(writer, never()).write("A1", "text of m/A1.md");
    verify(library, never()).opening("m/A1.md", 4);
  }

  @Test
  void aSaveInTheMiddleOfARunHoldsTheKeptQuestionsNotReachedYet() throws Exception {
    final int last = QuestionBuilder.BATCH + 1;
    articles(last + 1);
    final Question kept = new Question("A" + last, "ship", "Which one waits its turn?", "It.");

    final List<Question> built = builder(100).build(Fixtures.TREK, List.of(kept), saved::add);

    assertThat(saved).hasSize(2);
    // A run that stopped after its first batch would still have the question of the last article.
    assertThat(saved.get(0)).hasSize(QuestionBuilder.BATCH + 1).endsWith(kept);
    assertThat(saved.get(1)).isEqualTo(built).hasSize(last + 1).endsWith(kept);
  }

  @Test
  void theLastSaveOfAFullRunIsWhatWasBuiltWithoutTheQuestionsNeverReached() throws Exception {
    articles(QuestionBuilder.BATCH + 5);
    final Question beyond =
        new Question("A" + (QuestionBuilder.BATCH + 2), "ship", "Which one is too far?", "It.");

    final List<Question> built =
        builder(QuestionBuilder.BATCH).build(Fixtures.TREK, List.of(beyond), saved::add);

    assertThat(built).hasSize(QuestionBuilder.BATCH).doesNotContain(beyond);
    assertThat(saved).containsExactly(built);
  }

  @Test
  void anArticleWithoutTextOrWithoutAQuestionIsPassedOver() throws Exception {
    articles(5);
    when(library.opening("m/A0.md", 4)).thenReturn("  \n");
    when(library.opening("m/A1.md", 4)).thenThrow(new IOException("Qdrant error: HTTP 500"));
    when(writer.write("A2", "text of m/A2.md")).thenReturn(Optional.empty());

    assertThat(builder(10).build(Fixtures.TREK, List.of(), saved::add))
        .extracting(Question::article)
        .containsExactly("A3", "A4");
    verify(writer, never()).write("A0", "  \n");
  }

  @Test
  void eachBatchSaysHowManyArticlesHaveBeenWorkedThrough() throws Exception {
    articles(QuestionBuilder.BATCH + 2);
    final Logger log = (Logger) LoggerFactory.getLogger(QuestionBuilder.class);
    final ListAppender<ILoggingEvent> events = new ListAppender<>();
    events.start();
    log.addAppender(events);
    try {
      builder(100).build(Fixtures.TREK, List.of(), saved::add);
    } finally {
      log.detachAppender(events);
    }
    assertThat(events.list)
        .extracting(ILoggingEvent::getFormattedMessage)
        .contains(
            "star-trek: "
                + QuestionBuilder.BATCH
                + " questions from the first "
                + QuestionBuilder.BATCH
                + " articles",
            "star-trek: "
                + (QuestionBuilder.BATCH + 2)
                + " questions from the first "
                + (QuestionBuilder.BATCH + 2)
                + " articles");
  }

  @Test
  void itStopsAtAsManyQuestionsAsAskedForAndSavesAfterEveryBatch() throws Exception {
    articles(3 * QuestionBuilder.BATCH);

    // One more than a batch: the second batch is worked on, and only its first question kept.
    final int wanted = QuestionBuilder.BATCH + 1;
    final List<Question> built = builder(wanted).build(Fixtures.TREK, List.of(), saved::add);

    assertThat(built).hasSize(wanted);
    assertThat(built).extracting(Question::article).last().isEqualTo("A" + QuestionBuilder.BATCH);
    assertThat(saved).hasSize(2);
    assertThat(saved.get(0)).hasSize(QuestionBuilder.BATCH);
    assertThat(saved.get(1)).isEqualTo(built);
    verify(library, never()).opening("m/A" + 2 * QuestionBuilder.BATCH + ".md", 4);
  }

  @Test
  void exactlyABatchOfQuestionsNeedsNoSecondBatch() throws Exception {
    articles(3 * QuestionBuilder.BATCH);
    assertThat(builder(QuestionBuilder.BATCH).build(Fixtures.TREK, List.of(), saved::add))
        .hasSize(QuestionBuilder.BATCH);
    assertThat(saved).hasSize(1);
    verify(library, never()).opening("m/A" + QuestionBuilder.BATCH + ".md", 4);
  }

  @Test
  void whenTheArticlesRunOutThereAreFewerQuestions() throws Exception {
    articles(QuestionBuilder.BATCH + 2);
    assertThat(builder(100).build(Fixtures.TREK, List.of(), saved::add))
        .hasSize(QuestionBuilder.BATCH + 2);
    assertThat(saved).hasSize(2);

    when(articles.of(Fixtures.WARS)).thenReturn(List.of());
    assertThat(builder(100).build(Fixtures.WARS, List.of(), saved::add)).isEmpty();
    assertThat(saved).hasSize(2);
  }

  @Test
  void aWriterThatBreaksStopsTheRun() throws Exception {
    articles(1);
    when(writer.write("A0", "text of m/A0.md")).thenThrow(new IllegalArgumentException("broken"));
    assertThatThrownBy(() -> builder(10).build(Fixtures.TREK, List.of(), saved::add))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("writing a question failed")
        .hasRootCauseInstanceOf(IllegalArgumentException.class);
    assertThat(saved).isEmpty();
  }
}
