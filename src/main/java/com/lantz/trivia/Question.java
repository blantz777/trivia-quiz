package com.lantz.trivia;

/**
 * A question about one article, whose answer is the article's name.
 *
 * @param article the answer: the name of what the article is about
 * @param kind what that is ("character", "place"): wrong answers are other articles of this kind
 * @param text the question
 * @param quote a sentence of the article that bears the question out
 */
public record Question(String article, String kind, String text, String quote) {}
