package com.lantz.trivia;

import com.lantz.trivia.TriviaProperties.Topic;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * Every topic's questions, read once as the app starts from the files that come with it ({@code
 * questions/<topic>.json}). They were written ahead of time, so playing asks no model and no other
 * service.
 */
@Service
public class QuestionBank {

  /** Where the files are on the classpath. */
  static final String FOLDER = "questions/";

  private static final Logger LOG = LoggerFactory.getLogger(QuestionBank.class);

  private final Map<String, List<Question>> byTopic = new HashMap<>();

  @Autowired
  public QuestionBank(final TriviaProperties props) {
    this(props, FOLDER);
  }

  QuestionBank(final TriviaProperties props, final String folder) {
    for (final Topic topic : props.topics()) {
      final String name = folder + topic.id() + ".json";
      final ClassPathResource file = new ClassPathResource(name);
      if (!file.exists()) {
        LOG.warn("{} has no questions file ({})", topic.id(), name);
        continue;
      }
      try (InputStream in = file.getInputStream()) {
        final List<Question> questions = onePerArticle(QuestionFile.read(in));
        byTopic.put(topic.id(), questions);
        LOG.info("{}: {} questions", topic.id(), questions.size());
      } catch (final IOException e) {
        LOG.warn("{} can't be read: {}", name, e.toString());
      }
    }
  }

  /** A topic's questions, best-known article first; none for a topic without a file. */
  public List<Question> questions(final String topic) {
    return byTopic.getOrDefault(topic, List.of());
  }

  /** The first question of each article: an answer is never also a wrong answer beside itself. */
  private static List<Question> onePerArticle(final List<Question> all) {
    final Set<String> seen = new HashSet<>();
    final List<Question> kept = new ArrayList<>();
    for (final Question q : all) {
      if (seen.add(q.article().toLowerCase(Locale.ROOT))) kept.add(q);
    }
    return List.copyOf(kept);
  }
}
