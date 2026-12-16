package com.lantz.trivia;

import com.lantz.appcommons.ArticleTitles;
import com.lantz.appcommons.Library;
import com.lantz.trivia.TriviaProperties.Topic;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** Picks the articles of a topic that questions are written about: its biggest, by name. */
public class Articles {

  /**
   * An article to write a question about.
   *
   * @param path its path in the collection
   * @param name what it is about: the question's answer
   */
  public record Article(String path, String name) {}

  private final Library library;
  private final TriviaProperties props;

  public Articles(final Library library, final TriviaProperties props) {
    this.library = library;
    this.props = props;
  }

  /**
   * A topic's articles, best known (biggest) first: one per name, none about the real world (an
   * actor, an episode), none that the settings skip.
   *
   * @throws IOException if Qdrant refused, failed or took too long
   * @throws InterruptedException if interrupted while waiting
   */
  public List<Article> of(final Topic topic) throws IOException, InterruptedException {
    final Map<String, String> nameByPath = new HashMap<>();
    final Map<String, String> seen = new HashMap<>();
    final List<String> named = new ArrayList<>();
    for (final String path : library.biggestArticles(topic.source(), props.articles())) {
      final Optional<String> name = ArticleTitles.name(path);
      if (name.isPresent()
          && props.skip().stream().noneMatch(skipped -> skips(skipped, name.get()))
          && seen.putIfAbsent(name.get().toLowerCase(Locale.ROOT), path) == null) {
        nameByPath.put(path, name.get());
        named.add(path);
      }
    }
    return library.without(named, props.realWorldMarkers()).stream()
        .map(path -> new Article(path, nameByPath.getOrDefault(path, path)))
        .toList();
  }

  /** Whether a name is one to skip: it is that name, or ends in it as its last words. */
  static boolean skips(final String skipped, final String name) {
    final String wanted = skipped.toLowerCase(Locale.ROOT);
    final String given = name.toLowerCase(Locale.ROOT);
    return given.equals(wanted) || given.endsWith(" " + wanted);
  }
}
