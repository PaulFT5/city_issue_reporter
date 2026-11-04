# Implementation Tracker: City Issue Reporter

## Workflow (for every phase)
1. **Review the issues** listed for the phase together.
2. **Decide**: write each decision under the issue and in the Decision log.
3. **Implement** the tasks.
4. **Verify** using the "Done when" check.
5. **Tick** the boxes and update the status table.

Only one phase is in progress at a time.

## Status

| # | Phase | Status | Date |
|---|---|---|---|
| 0 | Project setup | 🔄 in progress | 2026-11-04 |
| 1 | Report Service (single writer) | ⬜ todo | |
| 2 | City Dashboard Service (read model) | ⬜ todo | |
| 3 | Web Application | ⬜ todo | |
| 4 | MCP Server | ⬜ todo | |
| 5 | Triage Agent | ⬜ todo | |
| 6 | End-to-end and hardening | ⬜ todo | |
| 7 | Optional extras | ⬜ todo | |
| 8 | Documentation and demo | ⬜ todo | |

Legend: ⬜ todo · 🔄 in progress · ✅ done · ⏭ skipped

---

## Phase 0: Project setup
**Goal:** an empty but runnable skeleton. Every app and the infrastructure start with one command.

**Issues to decide**
- [x] **JDK/Maven:** neither is on PATH. → **Decided:** build inside Docker (multi-stage Maven image), plus a Maven wrapper (`mvnw`) so IntelliJ can build and run locally with a JDK 21 it downloads.
- [x] **Java version:** → **Decided:** Java 21 LTS.
- [x] **Spring Boot + Spring AI versions:** → **Decided:** Spring Boot 4.1.2 + Spring AI 2.0.2 (Spring AI 2.0.2 is built against Boot 4.1.2); springdoc 3.2.0.
- [x] **Git:** → **Decided:** local git + a GitHub repo (you create the empty repo; we push). `.gitignore` covers `.env`, `.impeccable/`, `target/`, `.idea/workspace.xml` and IDE caches.
- [x] Remove the IntelliJ `src/Main.java` stub. → **Decided:** yes, the module folders replace it.

**Tasks**
- [x] Multi-module Maven: `events`, `report-service`, `dashboard-service`, `mcp-server`, `agent` (+ `web` folder)
- [x] `docker-compose.yml`: Postgres, Kafka (KRaft), Kafka UI (kafbat), nginx for `web`
- [x] One shared multi-stage `Dockerfile` (build arg `MODULE`) used by every app
- [x] `.env.example` (+ local `.env`, git-ignored)
- [x] Health endpoint in every app (`/actuator/health`)
- [ ] Maven wrapper (`mvnw`) - needs Docker running
- [ ] Verified with `docker compose up --build`
- [ ] First commit + push to GitHub

**Done when:** `docker compose up --build` shows every container running or healthy.

---

## Phase 1: Report Service (the single writer)
**Goal:** the only service that writes the DB. It publishes events to Kafka.

**Issues to decide**
- [ ] Data model: report, crew, proposal; issue types; severity; status flow (NEW → ASSIGNED → FIXED, MERGED)
- [ ] Photo upload: size limit, allowed formats, storage path on the Docker volume, how photos are served
- [ ] Event publishing: send after commit, or a simple outbox table
- [ ] Event format (JSON schema in `events`) and topic names
- [ ] Schema management: Flyway, or JPA auto-DDL
- [ ] Seed data: about 30 reports around a chosen city, with a few deliberate duplicates

**Tasks**
- [ ] Entities + repositories
- [ ] REST endpoints + Swagger (springdoc)
- [ ] Photo upload
- [ ] Proposals: create / list / approve / reject (approving applies the change)
- [ ] Kafka publishing of all events
- [ ] Seed endpoint

**Done when:** a report created through Swagger appears as a message in Kafka UI.

---

## Phase 2: City Dashboard Service (read model)
**Goal:** a copy of the data built only from events, used for fast queries.

**Issues to decide**
- [ ] Rebuild on restart: replay the topic from the beginning (unlimited retention, offset reset)
- [ ] Duplicate or out-of-order events: idempotent upserts
- [ ] Nearby query in H2 (Haversine)
- [ ] Which stats to serve

**Tasks**
- [ ] Kafka consumers
- [ ] H2 read model
- [ ] Endpoints: reports (filters), nearby, stats, crew load + Swagger

**Done when:** the data matches the Report Service, and is rebuilt correctly after a container restart.

---

## Phase 3: Web Application
**Goal:** a map UI for citizens and an admin tab for proposals.

**Issues to decide**
- [ ] CORS, or an nginx reverse proxy (one origin)
- [ ] Admin access: a simple tab with no auth, or a basic password
- [ ] Map default city and zoom
- [ ] Showing photos in marker popups
- [ ] Run `/impeccable init` before starting

**Tasks**
- [ ] Citizen tab: pin, photo, type, description, submit
- [ ] Map markers colored by type and status
- [ ] Admin tab: pending proposals with approve / reject

**Done when:** the citizen flow and the approve flow work end to end in the browser.

---

## Phase 4: MCP Server
**Goal:** a remote MCP server with 6 tools; it never writes the DB itself.

**Issues to decide**
- [ ] Transport: Streamable HTTP or SSE (whichever the Spring AI version supports)
- [ ] Tool parameter and return shapes
- [ ] Error handling when a service is down
- [ ] Protection: an API key, or open (demo only)

**Tasks**
- [ ] Read tools: `list_new_reports`, `find_nearby_reports`, `get_report`, `get_crew_load`
- [ ] Propose tools: `propose_merge`, `propose_dispatch`
- [ ] Test with MCP Inspector and Claude Code

**Done when:** every tool works from MCP Inspector.

---

## Phase 5: Triage Agent
**Goal:** a morning job that uses the MCP tools to propose merges and dispatches.

**Issues to decide**
- [ ] Gemini model and free-tier rate limits
- [ ] Prompt design; guarding against invalid proposals (unknown IDs, wrong crews)
- [ ] Avoiding duplicate runs and repeated proposals
- [ ] Schedule time and time zone

**Tasks**
- [ ] Spring AI ChatClient + MCP client
- [ ] System prompt for the triage task
- [ ] `@Scheduled` job + `POST /run` (documented with OpenAPI)
- [ ] Run log (what the agent did and why)

**Done when:** `POST /run` on seeded data creates sensible pending proposals.

---

## Phase 6: End-to-end and hardening
**Issues to decide**
- [ ] Startup order: healthchecks + `depends_on`
- [ ] Final seed data with deliberate duplicates
- [ ] Demo script (step-by-step)

**Done when:** the full demo runs from a clean `docker compose up`.

---

## Phase 7: Optional extras
- [ ] Gemini photo categorization (suggests type + severity)
- [ ] Anything the supervisor asks for: notification service, dead-letter topic + `list_failed_events`

---

## Phase 8: Documentation and demo
- [ ] README: how to run it, architecture diagram, links to API docs
- [ ] Update the presentation (only with permission: `docs/presenation/`)

---

## Decision log

| Date | Phase | Decision | Reason |
|---|---|---|---|
| 2026-11-04 | – | Apache Kafka (KRaft) instead of Redpanda | Best-known name; same code either way |
| 2026-11-04 | – | No GPS or mobile app; manual map pin | Keeps it to ~7 days |
| 2026-11-04 | – | User picks the issue type; AI only suggests | Wrong AI guesses do no harm |
| 2026-11-04 | – | Spring AI + Gemini for the agent (not the Claude Agent SDK) | Java-only, free tier, provider can be switched later |
| 2026-11-04 | 0 | Build in Docker + Maven wrapper; no system-wide JDK/Maven install | Nothing to install; IntelliJ still works |
| 2026-11-04 | 0 | Java 21 LTS | Best library support |
| 2026-11-04 | 0 | Local git + GitHub remote | Backup and sharing with teammates |
| 2026-11-04 | 0 | Spring Boot 4.1.2 + Spring AI 2.0.2 + springdoc 3.2.0 | Latest stable compatible set |
| 2026-11-04 | 0 | One shared Dockerfile with a `MODULE` build arg | Less duplication than one per app |
| 2026-11-04 | 0 | Ports: web 8080, report 8081, dashboard 8082, mcp 8083, agent 8084, Kafka UI 8090, Kafka 29092 (host), Postgres 5432 | Fixed and easy to remember |
