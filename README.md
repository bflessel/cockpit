# Cockpit

A couple's shared cockpit: both calendars, shared tasks, who works where, planning conflicts, and an
assistant you can talk to in plain French.

It is also a showcase project: **Kafka** as the event log, **Java 25 / Spring Boot 4**, **guard-railed
generative AI** (Spring AI + Claude) and a **Kubernetes** deployment on a personal server. Two people use
it every day, so every technical choice had to survive real life.

## Features

| Screen | What it does |
|---|---|
| **Week** | Appointments from both calendars (Google, iCloud… through their secret ICS link), recurring events included |
| **Tasks** | A shared list, updated live on both phones |
| **Planning** | Home / office / away, unavailability slots, detected conflicts, reminders before each appointment |
| **What's new** | A feed of what the other person added or completed |
| **Capture** | "dentiste mardi 18h, c'est moi" → a structured proposal, confirmed with one tap |
| **Ask** | "do we have a free evening this week?" → an answer that cites its sources, or admits it doesn't know |

## Architecture

```mermaid
flowchart LR
    subgraph Browsers
        W[React 19 + Vite]
    end
    subgraph API[api — Spring Boot 4, Java 25]
        C[REST controllers]
        CMD[Commands]
        P[Projections]
        AI[Assistant<br/>Spring AI]
        IMP[ICS import<br/>every 10 min]
        REM[Reminders<br/>every minute]
        LIVE[LiveHub SSE]
    end
    K[(Kafka<br/>event log)]
    PG[(PostgreSQL<br/>read models)]
    ICS[ICS calendars]
    CL[Claude API]

    W -- REST --> C
    C --> CMD -- publishes a fact --> K
    IMP -- reads --> ICS
    IMP --> K
    REM --> K
    K -- consumed by --> P -- writes --> PG
    P -- NOTIFY on commit --> PG
    PG -- LISTEN --> LIVE -- SSE "changed" --> W
    C -- reads --> PG
    AI -- read-only tools --> PG
    AI <--> CL
```

**The rule: state is never written directly.** A click publishes a *fact* to Kafka ("task created",
"presence set"). Projections read those facts and maintain PostgreSQL tables shaped for display. Kafka is
the source of truth; PostgreSQL is a view that can be rebuilt.

### Topics

| Topic | Key | Content | Retention | Consumer groups |
|---|---|---|---|---|
| `cockpit.tasks` | task id | `CREATED`, `COMPLETED` | **infinite** | `tasks-projection`, `activity` |
| `cockpit.planning` | person | `PRESENCE_SET`, `UNAVAILABLE_ADDED` | **infinite** | `planning-projection` |
| `cockpit.calendar` | owner | one appointment each, then `FEED_SYNCED` | 7 days | `calendar-projection` |
| `cockpit.reminders` | owner | one reminder | 7 days | `reminders` |
| `*.dlt` | — | rejected messages | same as source | — |

- **The key defines ordering.** All events of one task land in the same partition: "completed" is never
  seen before "created".
- **Infinite retention on the logs that are the source of truth** (tasks, planning): otherwise Kafka
  deletes them after 7 days and a projection can no longer be rebuilt. No compaction either: it would keep
  only the last event of each task. Calendars are re-imported every 10 minutes and don't need it.
- **Two readers, two groups.** `tasks-projection` maintains task state, `activity` tells the story. Their
  offsets are independent: one can lag without slowing the other.

### Design decisions

**Exactly-once on the read side.** Kafka delivers *at least* once: a message can come back after a
failure, so every projection is idempotent:
- tasks and planning: the event id is inserted into `processed_events` **in the same transaction** as the
  update. A duplicate finds its id already there and does nothing;
- calendars: the import is a snapshot. Writing the same appointment twice changes nothing, and the
  database decides whether anything changed (`on conflict … where … is distinct from …`);
- reminders and activity feed: a deterministic id (`UUID.nameUUIDFromBytes`) as primary key.

**Errors: retry what can heal, set aside the rest.** An unavailable database is retried (exponential
backoff, 3 attempts). An unreadable or invalid message raises `InvalidEventException`, which is not
retryable: it goes straight to the topic's `.dlt` and the following messages keep flowing. Tested with
real failures in `CalendarRecoveryTest`.

**Calendars: a snapshot, then a sync.** The import publishes every appointment in the window
[yesterday, +28 days], then a `FEED_SYNCED` event listing the ids still present, on the same key so after
them. The projection deletes whatever disappeared from the source calendar and recomputes conflicts for
the affected days — including the former day of a moved appointment. The ICS parser is hand-written
(`IcsParser`): recurrence rules (daily to yearly, BYDAY, BYMONTHDAY, BYSETPOS…), excluded dates, moved or
cancelled occurrences, time zones and daylight-saving changes.

**Live updates go through PostgreSQL, not memory.** With several replicas, a Kafka event is consumed by
only one of them while browsers are connected to all of them. The projection therefore sends a `NOTIFY`;
every replica `LISTEN`s and relays to its own browsers over SSE. Sent inside the transaction, the signal
only leaves on commit: a screen never reloads before the data is visible. A heartbeat every 25 s keeps
proxies from closing idle connections. HTTP sessions are stored in the database too (Spring Session JDBC):
any replica recognises any login, and a deployment logs nobody out.

**The AI proposes, the code decides.** The assistant is constrained by code, not by pleading in the prompt:
- it only has **read-only** tools (appointments, tasks, free evenings);
- an answer given **without calling a single tool** is discarded: it is not grounded in anything;
- when it searched and found nothing, the code writes that answer, not the model;
- in capture, the model returns a structure (`Proposal`) that the code validates (past date, unknown
  person, reversed hours…) twice: before showing it, and again on confirmation — the browser is not trusted;
- user text is wrapped as data, against prompt injection;
- a daily quota per person (`ai_usage`) and a global kill switch.

In tests the model is replaced by a fake (`ScriptedChatModel`) that returns a scripted reply: the tests
check the guardrails, not the model.

**Hexagonal architecture, enforced by a test.** The domain knows neither Spring, Kafka nor PostgreSQL; the
application layer doesn't know the adapters. This is not a convention: `HexagonalArchitectureTest`
(ArchUnit) fails otherwise. Business rules are pure functions (`Conflicts`, `Slots`, `IcsParser`,
`Proposal`) tested in milliseconds.

## Running locally

Requirements: Java 25, Node 22+, Docker.

```bash
docker compose up -d                                   # PostgreSQL 17 + Kafka 3.9 (KRaft)

cd api
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run      # http://localhost:8080

cd web
npm ci && npm run dev                                  # http://localhost:5173 (proxies /api to 8080)
```

The `dev` profile creates two accounts, `toi` and `elle`, password `cockpit`.

Useful variables:

| Variable | Purpose |
|---|---|
| `ANTHROPIC_API_KEY` | Enables the assistant (Capture, Ask). Without it, the assistant politely says it doesn't know. |
| `COCKPIT_CALENDARS_0_OWNER`, `COCKPIT_CALENDARS_0_URL` | A calendar to import: its owner (`toi`, `elle`) and its secret ICS link. `_1_`, `_2_`… for more. |
| `COCKPIT_AI_DAILY_LIMIT` | AI calls per person per day (default 50). |

## Tests

```bash
cd api && ./mvnw verify          # unit + integration tests (Testcontainers: real PostgreSQL and Kafka)
cd web && npm test               # vitest
```

Integration tests start one real PostgreSQL and one real Kafka shared by all test classes
(`IntegrationTest`). They check what actually matters: a duplicate creates only one task, a database
outage is recovered, an unreadable message goes to `.dlt` without blocking the next ones, an appointment
deleted at the source disappears, a signal sent by "another replica" arrives, a signal from a rolled-back
transaction never leaves.

## Deployment

A personal Kubernetes node (k3s, Traefik, cert-manager / Let's Encrypt). Manifests live in `deploy/`: api
and web as Deployments, PostgreSQL and Kafka as StatefulSets, an Ingress sending `/api` to the api and
everything else to the web. Actuators are not exposed: the Ingress only routes `/api` and `/`.

On every push to `main`, GitHub Actions builds both images (`ghcr.io/bflessel/cockpit/{api,web}`) and
updates the cluster.

## Layout

```
api/                         Spring Boot
  src/main/java/dev/cockpit/api/
    tasks/                   domain · application (+ ports) · adapter/in (web, kafka) · adapter/out (jdbc, kafka)
    calendar/                ICS import, projection, week view
    planning/                presence, unavailability, conflicts, reminders
    activity/                "what's new" feed
    assistant/               natural-language capture and questions
    live/                    SSE + PostgreSQL LISTEN/NOTIFY
    security/                accounts, session
  src/main/resources/db/migration/   schema (Flyway)
web/                         React 19 + Vite + TypeScript
  src/<screen>/              a hook (state, calls) + a view (markup) + tested pure logic
deploy/                      Kubernetes manifests
```

## Roadmap

- **Architecture**: hexagonal in every domain, typed events (`sealed interface` + pattern matching) with
  tested backward compatibility.
- **Kafka**: replaying a projection from offset 0, dead-letter tooling (list, replay), Kafka Streams to
  enrich the activity feed (stream-table join).
- **AI**: weekly evals against the real model, assistant-proposed actions confirmed with one tap, cost and
  tokens per call.
- **Kubernetes**: GitOps (Flux), Kustomize, secrets encrypted in git (SOPS + age), Strimzi, pod hardening,
  Prometheus / Grafana / Loki.
- **Everyday use**: installable app with push notifications, shopping list, editable and recurring tasks,
  who is where during the week, voice input, Sunday evening digest.
