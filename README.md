# trivia-quiz

Trivia Quiz page + API: pick a world (Star Trek, Star Wars, Marvel, the Arrowverse) and a level,
and get a multiple-choice quiz about that world's people, places, ships and peoples. Answer on the
page (each question shows at once whether it was right, and the sentence of the article it rests
on), print it with its answers in a line at the foot, or ask for the answers. Java app (Spring
Boot, port 8098). New 2026-12-15 (cluster-build#54): in Forgejo, CI and cluster-build's composite
build, and under launchd on defiant (`net.blantz.trivia-quiz`) since
2026-12-16; a container on `mini1` since 2026-12-17.

**Try it: [www.blantz.net/trivia](https://www.blantz.net/trivia/)**

Playing asks no model and no other service: the questions were written ahead of time and come
with the app, one file per world (`src/main/resources/questions/<topic>.json`).

## A question

```json
{
  "article" : "Worf",
  "kind" : "character",
  "text" : "Which Klingon warrior and Starfleet officer, son of Mogh, was the first Klingon in Starfleet?",
  "quote" : "His legacy included being the first Klingon in Starfleet ..."
}
```

Every question is about one article of the document collection, and its answer is the article's
name. That is what makes the wrong answers cheap and fair: they are the names of other articles of
the same `kind` (character, species, place, ship, organization, object, event, other), so a
question about a captain is offered other people, not a planet. When a kind has too few articles,
other kinds fill in. The `quote` is shown once the question is answered. A file lists its
questions best-known article first (the biggest article of the world first), one per article.

## The quiz

`QuizMaker.make(topic, level, seed, questions)` is plain code with a seeded `java.util.Random`:
the same topic, level and seed give the same quiz for as long as the topic's file stays the same,
so a quiz's address (`?topic=star-trek&level=hard&seed=5`) can be shared or printed again.

| Level | Questions | Answers to choose from | Drawn from the topic's best-known |
|---|---|---|---|
| Easy | 10 | 3 | 50 |
| Medium | 10 | 4 | 120 |
| Hard | 15 | 5 | all |

## Writing the questions

Ahead of time, by `WriteQuestionsLiveTest` (test sources; a tool that runs only when
`TRIVIA_WRITE` names the topics). It needs the cluster: Qdrant and two models.

```bash
cd ~/git/ai/cluster-build
TRIVIA_WRITE=star-trek,star-wars,marvel,arrowverse ./gradlew :trivia-quiz:test --rerun \
    -PskipFrontend --tests '*WriteQuestionsLiveTest' --info
```

1. **The articles** (`Articles`, on app-commons' `Library` and `ArticleTitles`, which Word Search
   uses too): the topic's 500 biggest articles, by name, one per name, without lists, works (an
   episode, a film, an issue of a comic), real people (`trivia.real-world-markers`) and the names
   in `trivia.skip` (a name there also skips every name that ends in it: `model` skips "D7 class
   model", the article about the studio model).
2. **Writing** (`QuestionWriter`): the writing model (`cluster.model.brainiac`) reads the
   article's first four chunks (about 4,000 characters, `Library.opening`) and answers with JSON:
   the kind, a question whose answer is the article's name, and a sentence of the text that bears
   it out. An article that is not about one thing inside the story (a list, studio models,
   merchandise) is answered `{"kind": "none"}` and passed over.
3. **Checking**, in code and by a second model:
   - the question is one sentence that begins with Which, Who, What or Where and ends in `?`;
   - it uses no word of the article's name (three letters or more), which would give it away,
     nor another form of one: a word that begins with the same five letters ("Cardassia" in a
     question about the Cardassian);
   - the quote is in the text word for word (case, white space and curly quotes aside);
   - the checking model (`cluster.model.fast`) is given the text and the question, not the
     answer, and must answer with the article's name. A question that fits someone else in the
     text ("Who married a Klingon officer?" in Worf's article) fails here.

   A refused try is told to the next one; after three the article is passed over.
4. **Saving** (`QuestionBuilder`): four articles at a time (`TRIVIA_THREADS`), until the file
   holds `trivia.questions` (150). The file is saved after every batch of 12 articles, and a later
   run keeps the questions already in it, so a run that stopped carries on where it left off. To
   have a question written again, delete it from the file.

The models are asked directly on their node through the router's gateway (`OllamaChat`:
`/ollama/ultra128/api/chat`, `X-Cluster-Priority: background`, the cluster's `num_ctx` for each
model). The router's chat routes are not used: they add document search and tools, and answered
some articles with a painted picture. Thinking is set per model (`trivia.write-think=low`,
`trivia.check-think=false`): with thinking on, the small checking model spent its whole answer
thinking and named nobody.

About 9 seconds an article; roughly four articles in five end in a question. The four files of
150 were written on 2026-12-15 in about 1 h 40 min. Read a new file through once: the checks don't
see an article about the making of the stories that the lists above missed (add its name to
`trivia.skip` and delete its question).

## API

| Request | Answer |
|---|---|
| `GET /api/choices` | `{topics: [{id, label, emoji, questions}], levels: [{id, label, questions, choices, hint}]}` |
| `GET /api/quiz?topic=&level=[&seed=]` | `{topic, level, seed, items: [{question, choices: ["Spock", ...], answer, because}]}` (`answer` is the right choice's place from 0); 404 `{error}` for an unknown topic or level; 503 `{error}` when the topic has fewer than 5 questions |

The answers come with the quiz: it is a game, and the page marks an answer without asking the
server again. The page uses relative paths (`api()` in `frontend/src/app.js`), so it also works
under a path of a reverse proxy.

## Settings

`application.properties` imports `~/ai-env/cluster/cluster.properties` (`cluster.trivia-quiz.port`;
for writing the questions also `cluster.qdrant.rest-url`, `cluster.ollama.ultra128.gateway-url`,
the models and their `num_ctx`) and `~/.config/ai-secrets/` (`qdrant.api-key`, for writing only).
The rest is `trivia.*`, each explained in the file. A new topic is four lines
(`trivia.topics[n].id`, `label`, `emoji` as `\u` escapes, `source`) and a run of the tool for it.

## Build and run

```bash
./gradlew check       # Spotless, PMD, Error Prone, tests, JaCoCo and vitest 95% gates
./gradlew bootJar && java -jar build/libs/trivia-quiz-1.0.0.jar    # http://localhost:8098
cd frontend && npm run dev                                          # the page alone, on :5183
```

A container on `mini1` since 2026-12-17 (cluster-build#56): `cluster-build/ops/container-deploy.sh trivia-quiz` checks, builds the image if it isn't in the registry, starts it and smoke-tests it (`smoke.sh trivia-quiz`); `--rollback` goes back one image, `--list` shows them. The stack is `cluster-build/ops/containers/mini1/trivia-quiz/compose.yml`. The original on defiant is stopped; its `deploy.sh`, `restart.sh` and `deploy/` plist stay only until the week-later clean-up, and `deploy.sh` no longer works.

## Not done

- Questions whose answer is a fact rather than a name ("What species is Worf?"): the wikis'
  infobox lines (`species: Klingon`) would give both the answer and same-field wrong answers.
- A wrong answer can be another name for the right one when the wiki has both (a hero's own name
  and the hero's title as two articles); nothing checks for that.

## Licence

This project is licensed under the GNU General Public License, version 3 or later (GPL-3.0-or-later). See [LICENSE](LICENSE).
