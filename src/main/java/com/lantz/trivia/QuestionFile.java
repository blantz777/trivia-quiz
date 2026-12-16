package com.lantz.trivia;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** A topic's questions as a file: a JSON list, best-known article first. */
public final class QuestionFile {

  private static final ObjectMapper MAPPER =
      new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

  private QuestionFile() {}

  /**
   * Reads a questions file.
   *
   * @throws IOException if it can't be read or isn't a list of questions
   */
  public static List<Question> read(final InputStream in) throws IOException {
    return List.copyOf(MAPPER.readValue(in, new TypeReference<List<Question>>() {}));
  }

  /**
   * Writes a questions file, whole or not at all: to a file beside it first, then moved into place.
   *
   * @throws IOException if it can't be written
   */
  public static void write(final Path file, final List<Question> questions) throws IOException {
    final Path beside = file.resolveSibling(file.getFileName() + ".tmp");
    Files.writeString(beside, MAPPER.writeValueAsString(questions) + "\n", StandardCharsets.UTF_8);
    Files.move(beside, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
  }
}
