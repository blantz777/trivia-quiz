// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Brian Lantz

import { describe, expect, it, vi } from 'vitest'
import { $, CHOICES, QUIZ, QUIZ_URL, boot, card, choice, flush, make, marks, reply, text, visible } from './helpers.js'

describe('the form', () => {
  it('offers the topics and levels, the first of each chosen', async () => {
    await boot()
    expect([...$('topics').children].map(b => b.textContent)).toEqual(['🖖Star Trek150 questions', '🦸Marvel <&">90 questions'])
    expect($('topics').querySelector('.selected').dataset.id).toBe('star-trek')
    expect($('levels').querySelector('.selected').dataset.id).toBe('easy')
    expect(text('level-hint')).toBe('10 questions, 3 answers to choose from. The best-known names.')
    expect(visible('panel-form')).toBe(true)
    expect(visible('panel-quiz')).toBe(false)
  })

  it('takes another topic and level', async () => {
    const { fetchMock } = await boot({ 'GET /api/quiz?topic=marvel&level=hard': reply({ ...QUIZ, topic: 'marvel', level: 'hard' }) })
    $('topics').querySelector('[data-id="marvel"] .choice-emoji').click()
    $('levels').querySelector('[data-id="hard"]').click()
    $('topics').click() // between the buttons: nothing changes
    expect($('topics').querySelector('.selected').dataset.id).toBe('marvel')
    expect(text('level-hint')).toBe('15 questions, 5 answers to choose from. Anything in the library.')
    await make()
    expect(fetchMock).toHaveBeenLastCalledWith('/api/quiz?topic=marvel&level=hard')
    expect(text('quiz-title')).toBe('Marvel <&"> · Hard')
  })

  it('says so when the server can’t be reached', async () => {
    await boot({ 'GET /api/choices': new Error('offline') })
    expect(text('error-box')).toBe('The server can’t be reached. Try again in a moment.')
    expect(visible('error-box')).toBe(true)
    expect($('topics').children).toHaveLength(0)
  })

  it('shows the server’s own error, or its status', async () => {
    await boot({ [QUIZ_URL]: [reply({ error: 'Too few questions.' }, { status: 503 }), reply(new Error('not json'), { status: 500 }), reply(QUIZ)] })
    await make()
    expect(text('error-box')).toBe('Too few questions.')
    expect(visible('panel-form')).toBe(true)
    await make()
    expect(text('error-box')).toBe('Something went wrong (500).')
    await make()
    expect(visible('error-box')).toBe(false)
    expect(visible('panel-quiz')).toBe(true)
  })

  it('finds its API under the folder the page is served in', async () => {
    const { app } = await boot()
    expect(app.api('api/quiz?topic=a', 'https://www.example.net/trivia/')).toBe('/trivia/api/quiz?topic=a')
    expect(app.api('api/choices')).toBe('/api/choices')
  })
})

describe('a quiz', () => {
  it('shows the questions, their lettered choices and its address', async () => {
    await boot()
    await make()
    expect(visible('panel-quiz')).toBe(true)
    expect(visible('panel-form')).toBe(false)
    expect(text('quiz-title')).toBe('Star Trek · Easy')
    expect(text('status')).toBe('Quiz 7 · 0 of 3 answered · 0 right')
    expect($('items').children).toHaveLength(3)
    expect(card(0).querySelector('.item-question').textContent).toBe('Who was the first Klingon in Starfleet?')
    expect([...card(0).querySelectorAll('.answer')].map(b => b.textContent)).toEqual(['ASpock', 'BWorf', 'CData'])
    // What the server sends is shown as text, never as markup.
    expect(card(1).querySelector('.item-question').textContent).toBe('Which planet is <home> to logic?')
    expect(choice(1, 2).textContent).toBe('CBajor & co')
    expect(card(0).querySelector('.because').classList.contains('hidden')).toBe(true)
    expect(location.search).toBe('?topic=star-trek&level=easy&seed=7')
    expect(window.scrollTo).toHaveBeenCalledWith(0, 0)
    expect(visible('done')).toBe(false)
  })

  it('comes back from its address', async () => {
    const { fetchMock } = await boot(
      { 'GET /api/quiz?topic=marvel&level=hard&seed=42': reply({ ...QUIZ, topic: 'marvel', level: 'hard', seed: 42 }) },
      '?topic=marvel&level=hard&seed=42')
    expect(fetchMock).toHaveBeenLastCalledWith('/api/quiz?topic=marvel&level=hard&seed=42')
    expect(text('status')).toBe('Quiz 42 · 0 of 3 answered · 0 right')
    expect($('topics').querySelector('.selected').dataset.id).toBe('marvel')
    expect($('levels').querySelector('.selected').dataset.id).toBe('hard')
  })

  it('an address with a topic only gets the first level and a new seed', async () => {
    const { fetchMock } = await boot({}, '?topic=star-trek')
    expect(fetchMock).toHaveBeenLastCalledWith('/api/quiz?topic=star-trek&level=easy')
    expect(visible('panel-quiz')).toBe(true)
  })

  it('an address with a level only stays on the form with that level chosen', async () => {
    const { fetchMock } = await boot({}, '?level=hard')
    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect($('levels').querySelector('.selected').dataset.id).toBe('hard')
    expect(visible('panel-form')).toBe(true)
  })

  it('prints its answers in a line for the foot of the page', async () => {
    await boot()
    await make()
    expect(text('key')).toBe('Answers: 1 B · 2 A · 3 C')
    const print = vi.spyOn(window, 'print').mockImplementation(() => {})
    $('btn-print').click()
    expect(print).toHaveBeenCalledTimes(1)
  })
})

describe('answering', () => {
  it('a right answer is marked, with the sentence it rests on', async () => {
    await boot()
    await make()
    choice(0, 1).querySelector('.answer-letter').click()
    expect(marks(0)).toEqual(['', 'right', ''])
    expect(card(0).querySelector('.because').textContent).toBe('Worf was the first Klingon in Starfleet.')
    expect(card(0).querySelector('.because').classList.contains('hidden')).toBe(false)
    expect([...card(0).querySelectorAll('.answer')].every(b => b.disabled)).toBe(true)
    expect(text('status')).toBe('Quiz 7 · 1 of 3 answered · 1 right')
    expect(marks(1)).toEqual(['', '', ''])
    expect(visible('done')).toBe(false)
  })

  it('a wrong answer is marked beside the right one', async () => {
    await boot()
    await make()
    choice(0, 2).click()
    expect(marks(0)).toEqual(['', 'right', 'wrong'])
    expect(text('status')).toBe('Quiz 7 · 1 of 3 answered · 0 right')
  })

  it('a question is answered once', async () => {
    await boot()
    await make()
    choice(0, 2).click()
    choice(0, 1).click()
    choice(0, 1).dispatchEvent(new MouseEvent('click', { bubbles: true }))
    card(0).querySelector('.item-question').click() // not on a choice: nothing happens
    expect(marks(0)).toEqual(['', 'right', 'wrong'])
    expect(text('status')).toBe('Quiz 7 · 1 of 3 answered · 0 right')
  })

  it('every answer right is a perfect score, with paper falling', async () => {
    const { app } = await boot()
    await make()
    choice(0, 1).click()
    choice(1, 0).click()
    expect(visible('done')).toBe(false)
    expect(visible('done-foot')).toBe(false)
    choice(2, 2).click()
    expect(visible('done')).toBe(true)
    expect(text('done-emoji')).toBe('🏆')
    expect(text('done-title')).toBe('A perfect score!')
    expect(text('done-sub')).toBe('You got 3 of 3 right.')
    // The same again at the foot, between the questions and the buttons
    expect(visible('done-foot')).toBe(true)
    expect(text('done-foot-emoji')).toBe('🏆')
    expect(text('done-foot-title')).toBe('A perfect score!')
    expect(text('done-foot-sub')).toBe('You got 3 of 3 right.')
    expect($('done-foot').previousElementSibling.id).toBe('key')
    expect($('done-foot').nextElementSibling.className).toBe('action-row')
    const paper = [...$('confetti').children]
    expect(paper).toHaveLength(app.PIECES)
    expect(paper[9].dataset.tint).toBe('1')
    expect(paper[3].style.left).toBe('11%')
    expect(paper[13].style.animationDelay).toBe('70ms')
    expect(paper[8].style.animationDuration).toBe('2020ms')
  })

  it('most answers right is well done, without paper', async () => {
    await boot()
    await make()
    choice(0, 1).click()
    choice(1, 0).click()
    choice(2, 0).click()
    expect(text('done-emoji')).toBe('🎉')
    expect(text('done-title')).toBe('Well done!')
    expect(text('done-sub')).toBe('You got 2 of 3 right.')
    expect($('confetti').children).toHaveLength(0)
  })

  it('says how a score reads: perfect, half or more, less', async () => {
    const { app } = await boot()
    expect(app.verdict(10, 10).title).toBe('A perfect score!')
    expect(app.verdict(9, 10).title).toBe('Well done!')
    expect(app.verdict(5, 10).title).toBe('Well done!')
    expect(app.verdict(4, 10)).toEqual({ emoji: '📚', title: 'Good try!' })
    expect(app.verdict(0, 3).title).toBe('Good try!')
    expect(app.letter(0) + app.letter(4)).toBe('AE')
  })

  it('shows the answers of the questions left, which count as not right', async () => {
    await boot()
    await make()
    choice(0, 1).click()
    $('btn-answers').click()
    expect(marks(0)).toEqual(['', 'right', ''])
    expect(marks(1)).toEqual(['right', '', ''])
    expect(marks(2)).toEqual(['', '', 'right'])
    expect(card(2).querySelector('.because').textContent).toBe('Kirk commanded the Enterprise.')
    expect($('btn-answers').disabled).toBe(true)
    expect(text('status')).toBe('Quiz 7 · 3 of 3 answered · 1 right')
    expect(text('done-title')).toBe('Good try!')
    expect(text('done-sub')).toBe('You got 1 of 3 right.')
  })
})

describe('moving on', () => {
  it('a new quiz starts unanswered', async () => {
    const { fetchMock } = await boot({ [QUIZ_URL]: [reply(QUIZ), reply({ ...QUIZ, seed: 8 })] })
    await make()
    choice(0, 1).click()
    choice(1, 0).click()
    choice(2, 2).click()
    $('btn-answers').click()
    $('btn-again').click()
    await flush()
    expect(fetchMock).toHaveBeenLastCalledWith('/api/quiz?topic=star-trek&level=easy')
    expect(text('status')).toBe('Quiz 8 · 0 of 3 answered · 0 right')
    expect(visible('done')).toBe(false)
    expect(visible('done-foot')).toBe(false)
    expect($('confetti').children).toHaveLength(0)
    expect($('btn-answers').disabled).toBe(false)
    expect(marks(0)).toEqual(['', '', ''])
    expect(location.search).toBe('?topic=star-trek&level=easy&seed=8')

    $('btn-new').click()
    await flush()
    expect(fetchMock).toHaveBeenCalledTimes(4)
  })

  it('changing the topic goes back to the form and clears the address', async () => {
    await boot()
    await make()
    choice(0, 1).click()
    choice(1, 0).click()
    choice(2, 2).click()
    $('btn-change').click()
    expect(visible('panel-form')).toBe(true)
    expect(visible('panel-quiz')).toBe(false)
    expect(visible('done')).toBe(false)
    expect(visible('done-foot')).toBe(false)
    expect($('confetti').children).toHaveLength(0)
    expect(location.search).toBe('')
    expect(CHOICES.topics).toHaveLength(2)
  })
})
