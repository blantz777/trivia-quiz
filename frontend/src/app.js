// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Brian Lantz

// Trivia Quiz's page: pick a topic and a level, then answer the questions (each shows at once
// whether it was right, and the sentence it rests on), print the quiz, or ask for the answers. A
// quiz's address (topic, level, seed) brings the same quiz back.

const el = id => document.getElementById(id)

/**
 * A path of this app, from the folder its page is served in: "/api/quiz" at the top of a site,
 * "/trivia/api/quiz" behind a reverse proxy that serves the app under "/trivia/".
 */
export function api(path, base = document.baseURI) {
  const url = new URL(path, base)
  return url.pathname + url.search
}

function escHtml(s) {
  return String(s)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;')
    .replace(/>/g, '&gt;').replace(/"/g, '&quot;')
}

async function getJson(path) {
  let res
  try {
    res = await fetch(api(path))
  } catch {
    throw new Error('The server can’t be reached. Try again in a moment.')
  }
  const body = await res.json().catch(() => ({}))
  if (!res.ok) throw new Error(body.error || `Something went wrong (${res.status}).`)
  return body
}

function showError(message) {
  el('error-box').textContent = message
  el('error-box').classList.remove('hidden')
}

function show(panel) {
  for (const p of ['form', 'quiz']) el(`panel-${p}`).classList.toggle('hidden', p !== panel)
}

// ── Choosing ─────────────────────────────────────────────────────────────────

let choices = { topics: [], levels: [] }
let topic = ''
let level = ''

function renderChoices() {
  el('topics').innerHTML = choices.topics.map(t =>
    `<button type="button" class="choice${t.id === topic ? ' selected' : ''}" data-id="${escHtml(t.id)}">` +
    `<span class="choice-emoji">${escHtml(t.emoji)}</span>${escHtml(t.label)}` +
    `<span class="choice-count">${t.questions} questions</span></button>`).join('')
  el('levels').innerHTML = choices.levels.map(l =>
    `<button type="button" class="choice${l.id === level ? ' selected' : ''}" data-id="${escHtml(l.id)}">` +
    `${escHtml(l.label)}</button>`).join('')
  const l = choices.levels.find(x => x.id === level)
  el('level-hint').textContent = l ? `${l.questions} questions, ${l.choices} answers to choose from. ${l.hint}.` : ''
}

function choose(e, set) {
  const button = e.target.closest('.choice')
  if (!button) return
  set(button.dataset.id)
  renderChoices()
}

// ── The quiz ─────────────────────────────────────────────────────────────────

let quiz = null
/** What was chosen for each question, by its number from 0: a choice's number, or -1 for "shown". */
let picked = new Map()

/** The letter of a choice: A, B, C ... */
export const letter = i => String.fromCharCode(65 + i)

/** How many pieces of paper fall when every answer is right, and how many colours they have. */
export const PIECES = 60
export const TINTS = 8

const right = () => quiz.items.filter((item, i) => picked.get(i) === item.answer).length

function status() {
  el('status').textContent =
    `Quiz ${quiz.seed} · ${picked.size} of ${quiz.items.length} answered · ${right()} right`
}

/** What is said once every question is answered, by how many were right. */
export function verdict(got, all) {
  if (got === all) return { emoji: '🏆', title: 'A perfect score!' }
  if (got * 2 >= all) return { emoji: '🎉', title: 'Well done!' }
  return { emoji: '📚', title: 'Good try!' }
}

/** Where a finished quiz is told: above the questions, and again below them, over the buttons. */
const DONE = ['done', 'done-foot']

/** Every question is answered: says how it went, twice, and drops paper over the page for a perfect score. */
function finished() {
  const got = right()
  const all = quiz.items.length
  const said = verdict(got, all)
  for (const id of DONE) {
    el(`${id}-emoji`).textContent = said.emoji
    el(`${id}-title`).textContent = said.title
    el(`${id}-sub`).textContent = `You got ${got} of ${all} right.`
    el(id).classList.remove('hidden')
  }
  if (got < all) return
  // Spread by the piece's number, not by chance: across the page, a few at a time.
  el('confetti').innerHTML = Array.from({ length: PIECES }, (_, i) =>
    `<i data-tint="${i % TINTS}" style="left:${(i * 37) % 100}%;animation-delay:${(i % 12) * 70}ms;animation-duration:${1800 + (i % 7) * 220}ms"></i>`).join('')
}

/** A new quiz, or none: nothing is finished. */
function unfinished() {
  for (const id of DONE) el(id).classList.add('hidden')
  el('confetti').innerHTML = ''
}

function renderQuiz() {
  const t = choices.topics.find(x => x.id === quiz.topic)
  const l = choices.levels.find(x => x.id === quiz.level)
  el('quiz-title').textContent = `${t.label} · ${l.label}`
  el('items').innerHTML = quiz.items.map((item, i) =>
    `<li class="item" data-item="${i}"><div class="item-question">${escHtml(item.question)}</div>` +
    `<div class="answers">${item.choices.map((c, j) =>
      `<button type="button" class="answer" data-choice="${j}">` +
      `<span class="answer-letter">${letter(j)}</span><span>${escHtml(c)}</span></button>`).join('')}</div>` +
    `<div class="because hidden"></div></li>`).join('')
  el('key').textContent =
    `Answers: ${quiz.items.map((item, i) => `${i + 1} ${letter(item.answer)}`).join(' · ')}`
  el('btn-answers').disabled = false
  status()
}

/** Settles a question: the right answer is marked, a wrong pick too, and its sentence is shown. */
function settle(i, choice) {
  const item = quiz.items[i]
  const card = el('items').querySelector(`[data-item="${i}"]`)
  picked.set(i, choice)
  for (const button of card.querySelectorAll('.answer')) {
    const j = Number(button.dataset.choice)
    button.disabled = true
    if (j === item.answer) button.classList.add('right')
    else if (j === choice) button.classList.add('wrong')
  }
  const because = card.querySelector('.because')
  because.textContent = item.because
  because.classList.remove('hidden')
}

function answer(e) {
  const button = e.target.closest('.answer')
  if (!button || button.disabled) return
  settle(Number(button.closest('.item').dataset.item), Number(button.dataset.choice))
  status()
  if (picked.size === quiz.items.length) finished()
}

/** Shows the answers of the questions not yet answered; they count as not right. */
function answers() {
  quiz.items.forEach((_, i) => {
    if (!picked.has(i)) settle(i, -1)
  })
  el('btn-answers').disabled = true
  status()
  finished()
}

async function load(seed) {
  el('error-box').classList.add('hidden')
  const q = new URLSearchParams({ topic, level })
  if (seed) q.set('seed', seed)
  try {
    quiz = await getJson(`api/quiz?${q}`)
  } catch (e) {
    showError(e.message)
    show('form')
    return
  }
  picked = new Map()
  unfinished()
  renderQuiz()
  show('quiz')
  history.replaceState(null, '', `?topic=${quiz.topic}&level=${quiz.level}&seed=${quiz.seed}`)
  window.scrollTo(0, 0)
}

function change() {
  unfinished()
  show('form')
  history.replaceState(null, '', location.pathname)
}

export async function start() {
  el('topics').addEventListener('click', e => choose(e, id => { topic = id }))
  el('levels').addEventListener('click', e => choose(e, id => { level = id }))
  el('btn-make').addEventListener('click', () => load())
  el('btn-new').addEventListener('click', () => load())
  el('btn-again').addEventListener('click', () => load())
  el('btn-print').addEventListener('click', () => window.print())
  el('btn-answers').addEventListener('click', answers)
  el('btn-change').addEventListener('click', change)
  el('items').addEventListener('click', answer)

  try {
    choices = await getJson('api/choices')
  } catch (e) {
    showError(e.message)
    return
  }
  const asked = new URLSearchParams(location.search)
  topic = asked.get('topic') || choices.topics[0].id
  level = asked.get('level') || choices.levels[0].id
  renderChoices()
  if (asked.get('topic')) await load(asked.get('seed'))
}
