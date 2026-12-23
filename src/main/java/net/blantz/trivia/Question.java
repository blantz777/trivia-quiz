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

/**
 * A question about one article, whose answer is the article's name.
 *
 * @param article the answer: the name of what the article is about
 * @param kind what that is ("character", "place"): wrong answers are other articles of this kind
 * @param text the question
 * @param quote a sentence of the article that bears the question out
 */
public record Question(String article, String kind, String text, String quote) {}
