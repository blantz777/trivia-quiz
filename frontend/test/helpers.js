// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Brian Lantz

import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { vi } from 'vitest'

const html = readFileSync(resolve(__dirname, '../index.html'), 'utf8')
const markup = html.slice(html.indexOf('<body>') + 6, html.indexOf('<script'))

export const CHOICES = {
  topics: [
    { id: 'star-trek', label: 'Star Trek', emoji: '🖖', questions: 150 },
    { id: 'marvel', label: 'Marvel <&">', emoji: '🦸', questions: 90 },
  ],
  levels: [
    { id: 'easy', label: 'Easy', questions: 10, choices: 3, hint: 'The best-known names' },
    { id: 'hard', label: 'Hard', questions: 15, choices: 5, hint: 'Anything in the library' },
  ],
}

/** Three questions; the right answers are B, A and C. */
export const QUIZ = {
  topic: 'star-trek',
  level: 'easy',
  seed: 7,
  items: [
    { question: 'Who was the first Klingon in Starfleet?', choices: ['Spock', 'Worf', 'Data'], answer: 1, because: 'Worf was the first Klingon in Starfleet.' },
    { question: 'Which planet is <home> to logic?', choices: ['Vulcan', 'Qo\'noS', 'Bajor & co'], answer: 0, because: 'Vulcan was the homeworld.' },
    { question: 'Which ship did Kirk command?', choices: ['Voyager', 'Defiant', 'Enterprise'], answer: 2, because: 'Kirk commanded the Enterprise.' },
  ],
}

export const QUIZ_URL = 'GET /api/quiz?topic=star-trek&level=easy'

/** A fetch Response stand-in. */
export function reply(body, { status = 200 } = {}) {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: () => (body instanceof Error ? Promise.reject(body) : Promise.resolve(body)),
  }
}

/**
 * Fresh page + fresh module state, at the address "/" + search. `routes` maps "METHOD path" to a
 * reply, an Error (the fetch fails) or an array of those used in turn (the last one repeats).
 * /api/choices and the Star Trek easy quiz are answered unless a route says otherwise.
 */
export async function boot(routes = {}, search = '') {
  document.body.innerHTML = markup
  history.replaceState(null, '', `/${search}`)
  const all = { 'GET /api/choices': reply(CHOICES), [QUIZ_URL]: reply(QUIZ), ...routes }
  const turns = {}
  const fetchMock = vi.fn(async url => {
    const key = `GET ${url}`
    if (!(key in all)) throw new Error(`unexpected fetch ${key}`)
    let r = all[key]
    if (Array.isArray(r)) {
      turns[key] = turns[key] ?? 0
      r = r[Math.min(turns[key]++, r.length - 1)]
    }
    if (r instanceof Error) throw r
    return r
  })
  vi.stubGlobal('fetch', fetchMock)
  // jsdom has no scrolling.
  window.scrollTo = vi.fn()
  vi.resetModules()
  const app = await import('../src/app.js')
  await app.start()
  return { app, fetchMock }
}

export const $ = id => document.getElementById(id)
export const visible = id => !$(id).classList.contains('hidden')
export const text = id => $(id).textContent

/** Lets pending promise callbacks run. */
export const flush = async () => {
  for (let i = 0; i < 20; i++) await Promise.resolve()
}

/** The card of a question, by its number from 0. */
export const card = i => document.querySelector(`#items [data-item="${i}"]`)

/** A choice's button: question i, choice j. */
export const choice = (i, j) => card(i).querySelector(`[data-choice="${j}"]`)

/** The classes that mark a question's choices, in order: "right", "wrong" or "". */
export const marks = i =>
  [...card(i).querySelectorAll('.answer')].map(b => ['right', 'wrong'].find(c => b.classList.contains(c)) ?? '')

/** Starts the default quiz from the form. */
export async function make() {
  $('btn-make').click()
  await flush()
}
