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

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.blantz.appcommons.Library;
import net.blantz.cloudchat.CloudHttp;
import net.blantz.trivia.TriviaProperties.Topic;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Not a test: the tool that writes the questions files (README, "Writing the questions"). It runs
 * only when asked to, reads the articles from Qdrant and asks the cluster's models, so it needs the
 * cluster.
 *
 * <pre>
 * cd ~/git/ai/cluster-build
 * TRIVIA_WRITE=star-trek,star-wars ./gradlew :trivia-quiz:test --rerun -PskipFrontend \
 *     --tests '*WriteQuestionsLiveTest' --info
 * </pre>
 *
 * {@code TRIVIA_WRITE} names the topics; {@code TRIVIA_THREADS} how many articles are worked on at
 * once (3); {@code TRIVIA_QUESTIONS} is the setting {@code trivia.questions}. A topic's file is
 * saved after every batch and a later run keeps what is in it.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "TRIVIA_WRITE", matches = ".+")
class WriteQuestionsLiveTest {

  private static final Path FOLDER = Path.of("src/main/resources", QuestionBank.FOLDER);

  @Autowired private TriviaProperties props;

  @Test
  void writeTheQuestions() throws Exception {
    final Library library =
        new Library(
            props.qdrantUrl(),
            props.qdrantApiKey(),
            props.collection(),
            Duration.ofSeconds(props.timeoutSeconds()));
    final QuestionWriter writer =
        new QuestionWriter(
            new OllamaChat(
                props.gatewayUrl(),
                Map.of(
                    props.writeModel(),
                    new OllamaChat.Model(props.writeNumCtx(), props.writeThink()),
                    props.checkModel(),
                    new OllamaChat.Model(props.checkNumCtx(), props.checkThink())),
                Duration.ofSeconds(props.chatTimeoutSeconds()),
                new CloudHttp(new ObjectMapper())),
            props.writeModel(),
            props.checkModel());
    final String threads = System.getenv().getOrDefault("TRIVIA_THREADS", "3");
    try (ExecutorService workers = Executors.newFixedThreadPool(Integer.parseInt(threads))) {
      final QuestionBuilder builder =
          new QuestionBuilder(new Articles(library, props), library, writer, props, workers);
      for (final String id : System.getenv("TRIVIA_WRITE").split(",", -1)) {
        final Topic topic = props.topic(id.strip()).orElseThrow();
        final Path file = FOLDER.resolve(topic.id() + ".json");
        final List<Question> written = builder.build(topic, read(file), q -> save(file, q));
        save(file, written);
        System.out.printf("[trivia] %s: %d questions in %s%n", topic.id(), written.size(), file);
        assertThat(written).isNotEmpty();
      }
    }
  }

  private static List<Question> read(final Path file) throws IOException {
    if (!Files.exists(file)) return List.of();
    try (InputStream in = Files.newInputStream(file)) {
      return QuestionFile.read(in);
    }
  }

  private static void save(final Path file, final List<Question> questions) {
    try {
      Files.createDirectories(file.getParent());
      QuestionFile.write(file, questions);
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
