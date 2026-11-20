# LoreApp documentation

LoreApp is a shared timeline for a group of friends: events with photos, a group chat, nicknames and adoptions
decided by vote, a points ranking, and a yearly "Wrapped". This folder explains **how it is built and why**.

The code says *what* it does. These documents say *how the pieces fit together* and *why they were built that way*,
and every one of them links to the code files it talks about.

## How this documentation is organised

| Where | Answers | Changes how |
|---|---|---|
| [architecture.md](architecture.md) | What are the big pieces and how do they talk to each other? | Rarely |
| [backend.md](backend.md) | How is the Spring Boot API structured? What are its conventions? | When conventions change |
| [mobile.md](mobile.md) | How is the Ionic/Angular app structured? What are its conventions? | When conventions change |
| [data-model.md](data-model.md) | Which tables exist and how do they relate? | With every schema change |
| [api.md](api.md) | Which endpoints exist? | With every endpoint change |
| [features/](features/README.md) | **How does each feature work right now?** One file per feature | Whenever the feature changes |
| [decisions/](decisions/README.md) | **Why was it done this way?** One file per important decision | Never rewritten: superseded instead |
| [operations/](operations/README.md) | How do I run it locally? What is missing before production? | When setup changes |
| [roadmap.md](roadmap.md) | What is planned, proposed or only an idea? | Often |

### Features vs. decisions

They are kept apart on purpose:

- A **feature document** describes the present. If the code changes, the document is edited to match.
- A **decision record** (ADR) describes a choice at the moment it was made: the context, the alternatives that were
  discarded and the consequences. It is **never edited to hide history**. If the decision is reversed, a new record is
  written and the old one is marked *Superseded by …*.

A feature document links to the decisions that shaped it, and each decision links back to the features it affects.

## Where to start

- New to the project: read [architecture.md](architecture.md), then [features/README.md](features/README.md).
- Want to run it: [operations/local-development.md](operations/local-development.md).
- Changing a feature: open its file in [features/](features/README.md); the "Code" section lists every file involved.
- Wondering why something looks odd: search [decisions/](decisions/README.md) and the "Known limitations" sections.

## Writing conventions

- Language: English (the user-facing texts of the app are in Catalan; the documentation and code comments are not).
- Links to code are **relative links to files**, never to line numbers (lines move; files move far less).
- Do not paste code into the documents; link to it. Short snippets only when they explain a rule.
- Every feature document follows [features/_template.md](features/_template.md); every decision follows
  [decisions/_template.md](decisions/_template.md).
- Each document should fit in about one screen of reading. If it grows past that, split it.
- Anything that is not true yet is labelled **Proposed** or **Idea**, never written as if it already existed.
- Everything here was written on 2026-11-16 from the state of the code on that day (branch `v1`).
