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
| 0 | Project setup | ✅ done | 2026-11-04 |
| 1 | Report Service (single writer) | ✅ done | 2026-11-04 |
| 2 | City Dashboard Service (read model) | ✅ done | 2026-11-04 |
| 3 | Web Application | ✅ done | 2026-11-04 |
| 4 | MCP Server | ✅ done | 2026-11-04 |
| 5 | Triage Agent | ✅ done | 2026-11-04 |
| 6 | End-to-end and hardening | ⬜ todo | |
| 7 | Optional extras | ⬜ todo | |
| 7a | Regional servers (closest wins) | 🔄 in progress | 2026-12-13 |
| 8 | Documentation and demo | ⬜ todo | |

Legend: ⬜ todo · 🔄 in progress · ✅ done · ⏭ skipped

---

## Phase 0: Project setup
**Goal:** an empty but runnable skeleton. Every app and the infrastructure start with one command.

**Issues to decide**
- ✅ **JDK/Maven:** neither is on PATH. → **Decided:** build inside Docker (multi-stage Maven image), plus a Maven wrapper (`mvnw`) so IntelliJ can build and run locally with a JDK 21 it downloads.
- ✅ **Java version:** → **Decided:** Java 21 LTS.
- ✅ **Spring Boot + Spring AI versions:** → **Decided:** Spring Boot 4.1.2 + Spring AI 2.0.2 (Spring AI 2.0.2 is built against Boot 4.1.2); springdoc 3.2.0.
- ✅ **Git:** → **Decided:** local git + a GitHub repo (you create the empty repo; we push). `.gitignore` covers `.env`, `.impeccable/`, `target/`, `.idea/workspace.xml` and IDE caches.
- ✅ Remove the IntelliJ `src/Main.java` stub. → **Decided:** yes, the module folders replace it.

**Tasks**
- ✅ Multi-module Maven: `events`, `report-service`, `dashboard-service`, `mcp-server`, `agent` (+ `web` folder)
- ✅ `docker-compose.yml`: Postgres, Kafka (KRaft), Kafka UI (kafbat), nginx for `web`
- ✅ One shared multi-stage `Dockerfile` (build arg `MODULE`) used by every app
- ✅ `.env.example` (+ local `.env`, git-ignored)
- ✅ Health endpoint in every app (`/actuator/health`)
- ✅ Maven wrapper (`mvnw`), generated via Docker
- ✅ Verified with `docker compose up --build`: all 8 containers up, 4 apps healthy, web + Kafka UI return 200
- ✅ First commit + push to GitHub (github.com/PaulFT5/city_issue_reporter)

**Done when:** `docker compose up --build` shows every container running or healthy.

---

## Phase 1: Report Service (the single writer)
**Goal:** the only service that writes the DB. It publishes events to Kafka.

**Issues to decide**
- ✅ **Data model** → **Decided:**
  - **Report:** type, description, pin, optional photo, severity (default MEDIUM), status, crew, priority 1–3, merged-into id, created time.
  - **Crews:** a fixed list: ROADS, LIGHTING, SANITATION.
  - **Type → crew:** Road and Pedestrian hazards → Roads, Lighting → Lighting, Waste & cleanliness → Sanitation, Other → no default.
  - **Status:** NEW → ASSIGNED → FIXED, or NEW/ASSIGNED → MERGED.
  - **Proposal:** MERGE (first report is kept) or DISPATCH (crew + priority), with a reason. PENDING → APPROVED or REJECTED; approving applies the change.
- ✅ **Photo upload** → **Decided:** optional; JPEG, PNG or WebP (checked by file content, not by header); at most 5 MB (413 if larger). Stored on the `photos` volume under a random name; served at `/api/reports/{id}/photo`.
- ✅ **Event publishing** → **Decided:** sent after the DB transaction commits. No outbox (an event is lost if Kafka is down at that moment); outbox stays a possible extra.
- ✅ **Event format** → **Decided:** JSON records in `events` with a `type` field. One topic, `city-reports`: keyed by report id, 1 partition (global order), unlimited retention.
- ✅ **Schema management** → **Decided:** Flyway (`V1__init.sql`); JPA only validates.
- ✅ **Seed data** → **Decided:** 30 reports in **Timișoara**, spread over yesterday, with 5 duplicate clusters plus one same-place-different-type decoy. `POST /api/seed` works only on an empty DB.
- ✅ **City scope** → **Decided:** Timișoara only; pins outside the city box are rejected (400).

**Tasks**
- ✅ Entities + repositories
- ✅ REST endpoints + Swagger (springdoc): `localhost:8081/swagger-ui.html`
- ✅ Photo upload
- ✅ Proposals: create / list / approve / reject (approving applies the change)
- ✅ Kafka publishing of all events
- ✅ Seed endpoint
- ✅ Verified: report with photo → `ReportCreated` on `city-reports`; merge + dispatch approvals → `ReportsMerged`, `CrewAssigned`; mark fixed → `ReportStatusChanged`; bad input returns 400/409/413

**Done when:** a report created through Swagger appears as a message in Kafka UI.

---

## Phase 2: City Dashboard Service (read model)
**Goal:** a copy of the data built only from events, used for fast queries.

**Issues to decide**
- ✅ **Rebuild on restart** → **Decided (1A):** in-memory H2; on every start the consumer seeks to the first event and rebuilds everything. A replay-status endpoint shows the events applied. The Dashboard never auto-creates the topic (the Report Service owns its unlimited retention).
- ✅ **Duplicate / out-of-order events** → **Decided (2A):** order comes from the single partition. Every update is safe to apply twice (a repeated "created" is ignored; the others set fixed values). Unreadable messages and events for unknown reports are logged and skipped.
- ✅ **Nearby query** → **Decided:** a lat/lon box pre-filter in H2, then exact Haversine distance, nearest first, distance in metres. Defaults: **radius 100 m** (max 2000; was 200 m until the Phase 3 UI review), same type only, open only; the report itself is excluded. 200 m because citizens can pin from memory, which puts their pins 50–150 m off.
- ✅ **Stats** → **Decided:** total; counts by status and by type; created today and yesterday (Timișoara time). Crew load: assigned reports per crew (total + per priority) plus NEW reports waiting for that crew.

**Tasks**
- ✅ Kafka consumer
- ✅ H2 read model
- ✅ Endpoints + Swagger (`localhost:8082/swagger-ui.html`): reports (filters), report, nearby, crew load, stats, replay status
- ✅ Verified: Dashboard matches the Report Service after the first replay, after a live update, and after a container restart; nearby finds the seed duplicates and skips the Opera lamp decoy

**Done when:** the data matches the Report Service, and is rebuilt correctly after a container restart.

---

## Phase 3: Web Application
**Goal:** a map UI for citizens and an admin tab for proposals.

**Issues to decide**
- ✅ **CORS or proxy** → **Decided:** nginx reverse proxy, one origin (`localhost:8080`). `/api/…` → Report Service; `/dashboard/api/…` → Dashboard (prefix stripped, since both services use `/api`). No CORS config.
- ✅ **Admin access** → **Decided:** a plain tab, no auth (demo only; noted as a known limitation).
- ✅ **Map default** → **Decided:** centred on Timișoara, zoom 14.
- ✅ **Photos in popups** → **Decided:** a small thumbnail in the popup; click opens it full size.
- ✅ Ran `/impeccable init` → `PRODUCT.md` (UI in English with a Romanian selector; desktop + phone browser)

**Tasks**
- ✅ Citizen tab: pin, photo, type, description, submit
- ✅ Map markers: icon = type, ring colour = status; status filter; photo thumbnail in popups
- ✅ Admin tab: pending proposals with approve / reject, map highlight, crew load
- ✅ Language selector: English (default) / Romanian (also `?lang=ro`)
- ✅ Stats strip, live refresh every 5 s, activity log of changes
- ✅ End-to-end in a real browser: submit (TM-034, TM-035), approve (#3, #4, #5), reject (#6)
- ✅ Photo upload from the browser (TM-036, PNG, served at its photo URL; test report then deleted)
- ✅ Map markers coloured by severity (icon = type, form = status); DESIGN.md written from the build
- ✅ Citizen page `/` (concept C), console moved to `/admin`, settings page `/settings` (only Language works)
- [ ] Mobile layout for the citizen page (basic only; to be designed)
- Note: impeccable finish review ended on "fix" with all scored items resolved; the Admin tab with pending proposals was not re-checked after the last basemap/legend fixes (open for a later polish pass).
- ✅ nginx proxy config for both APIs (verified: page, /api, /dashboard/api return 200)

**Done when:** the citizen flow and the approve flow work end to end in the browser.

---

## Phase 4: MCP Server
**Goal:** a remote MCP server with 6 tools; it never writes the DB itself.

**Issues to decide**
- ✅ **Transport** → **Decided:** Streamable HTTP at `/mcp` (Spring AI 2.0.2; SSE is deprecated).
- ✅ **Tool shapes** → **Decided:** compact records for the LLM. `list_new_reports` includes each report's nearby same-type candidates (fewer model calls). `propose_dispatch` takes an optional severity. `crew` and `severity` are checked against the enums before any HTTP call.
- ✅ **Errors** → **Decided:** a service error (400/404/409) becomes a short message with a hint ("do not retry, continue"); an unreachable service becomes "stop and report".
- ✅ **Protection** → **Decided:** open (demo only), like the Admin tab.

**Tasks**
- ✅ Read tools: `list_new_reports`, `find_nearby_reports`, `get_report`, `get_crew_load` (marked read-only)
- ✅ Propose tools: `propose_merge`, `propose_dispatch`
- ✅ Report Service guard: at most one PENDING proposal per report and kind (409)
- ✅ Tested over Streamable HTTP with a curl JSON-RPC client: all tools, bad crew, merged report (409), unknown id (404), dashboard stopped (unreachable)

**Done when:** every tool works from MCP Inspector.

---

## Phase 5: Triage Agent
**Goal:** a morning job that uses the MCP tools to propose merges and dispatches.

**Issues to decide**
- ✅ **Model** → **Decided:** `GEMINI_MODEL` (default gemini-3.8-flash) with `GEMINI_FALLBACK_MODELS` (default gemini-3.6-flash, gemini-3.5-flash). A busy (503) or quota (429) answer moves to the next model; up to 3 attempts. A model that stays silent for 60 s (`triage.first-response-timeout`) also moves to the next one; the 180 s timeout covers the whole run, and a stopped attempt can no longer call tools.
- ✅ **Prompt + guards** → **Decided:** merge first (same type, nearby, same problem; keep the assigned or oldest report), then dispatch with crew, priority and severity. Guarded by the enum checks in the tools, the Report Service checks, the pending-proposal guard, a 120-tool-call budget and a 180 s timeout.
- ✅ **Duplicates** → **Decided:** "needs triage" = NEW and not in any pending proposal (so a report added a minute ago is included); one run at a time (409).
- ✅ **Schedule** → **Decided:** 07:00 Europe/Bucharest, same code as the button.

**Tasks**
- ✅ Spring AI ChatClient + MCP client (pre-fetches the reports and crew load, then one model conversation)
- ✅ System prompt (`agent/src/main/resources/prompts/triage-system.st`)
- ✅ `@Scheduled` job + `POST /api/run` (async, 202) + `GET /api/runs/latest`, `GET /api/runs` (Swagger: `localhost:8084/swagger-ui.html`)
- ✅ Run log: every tool call, the model used, counts, summary or error (last 10 runs, in memory)
- ✅ "Triage now" button on the Admin tab (`/agent/api/` via nginx)
- ✅ Verified on 32 open reports: 6 merges (all seed clusters plus the user's duplicate test reports), 23 dispatches, the Opera lamp decoy kept separate, 2 OTHER reports skipped with reasons; 80 s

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

## Phase 7a: Regional servers, closest one wins (grade-10 task, 2026-12-13)
Requirement: several instances simulating servers in different places; the client uses the closest; it must be shown working.

- 🔄 Dashboard copied into 3 regions in compose: `dashboard-eu` (20 ms), `dashboard-us` (120 ms), `dashboard-asia` (250 ms); host ports 8082/8085/8086
- ✅ Each copy: own Kafka consumer group (gets the whole topic), region name, simulated delay on every `/api` response, `X-Served-By` header, one log line per request
- ✅ `GET /api/ping` (region, delay, report count) and `PUT /api/admin/delay?ms=` (simulate moving), both in OpenAPI
- ✅ nginx: `/region/<eu|us|asia>/api/...`; `/dashboard/api/` stays, pointing at EU; MCP server reads from EU
- ✅ `web/region.js`: pings all regions every 10 s and after a failed read, reads from the fastest, header badge + table (time, report count per region)
- [ ] Run the demo end to end (Docker Desktop failed to start on 2026-12-13)

**Demo**
1. Open `/`: badge shows "EU · ~25 ms"; click it for the table; DevTools shows `X-Served-By: eu`.
2. `curl -X PUT "localhost:8082/api/admin/delay?ms=400"`: within 10 s the badge switches to US.
3. `docker compose stop dashboard-us`: switches to the next fastest; `start` it again: it replays Kafka and is picked again.
4. Submit a report: the report count rises in all three regions.

**Done when:** steps 1-4 work from a clean `docker compose up`.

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
| 2026-11-04 | 0 | Repo: github.com/PaulFT5/city_issue_reporter (private), branch `main` | Created by the user |
| 2026-11-04 | 0 | From `.claude/`, commit only `skills/` + `settings.json`; GSD and other installed tooling stay git-ignored | Teammates get the same skills without ~600 tooling files |
| 2026-11-04 | 0 | `.gitattributes` forces LF for `mvnw` and `*.sh` | Windows line endings break shell scripts inside Linux containers |
| 2026-11-04 | – | UI stays Phase 3 | It needs the Report + Dashboard APIs; no rework against mock data |
| 2026-11-04 | – | Own tracker, not the GSD workflow | GSD duplicates this file and is too heavy for 7 days |
| 2026-11-04 | 1 | Timișoara only; pins outside the city are rejected | Keeps the demo focused |
| 2026-11-04 | 1 | Publish after commit, no outbox | Simple; outbox only if the supervisor wants more |
| 2026-11-04 | 1 | One topic `city-reports`, 1 partition, unlimited retention | Global order makes replay rebuild the read model exactly |
| 2026-11-04 | 1 | Flyway for the schema | Versioned SQL, easy to show |
| 2026-11-04 | 1 | Separate merge and dispatch proposal endpoints | Matches the two MCP propose tools |
| 2026-11-04 | 2 | In-memory H2, full replay on every start | Rebuild is automatic and can never drift from Kafka |
| 2026-11-04 | 2 | Repeat-safe updates; skip unreadable events | No extra table; the consumer never gets stuck |
| 2026-11-04 | 2 | Nearby default radius 200 m, same type, open only | Pins placed from memory can be 50–150 m off |
| 2026-11-04 | 2 | The MCP server reads from the Dashboard | That is the read copy's job |
| 2026-11-04 | 2 | Report times truncated to microseconds | Postgres and the events must carry the same value |
| 2026-11-04 | 3 | nginx reverse proxy, one origin | No CORS; simple to show in the architecture |
| 2026-11-04 | 3 | Admin tab without auth | Demo only; keeps the scope small |
| 2026-11-04 | 3 | Photo thumbnails in marker popups | Admins see the problem at a glance |
| 2026-11-04 | 3 | Dark console look, monochrome + lime palette (chosen on the impeccable decision page) | Credible, not template or toy-like; one accent keeps the demo calm |
| 2026-11-04 | 3 | OpenStreetMap tiles darkened with a CSS filter | CARTO dark tiles now need an API key |
| 2026-11-04 | 3 | Polling every 5 s instead of WebSockets | Simple; the activity log still shows events within seconds |
| 2026-11-04 | 3 | Marker colour = severity (low green, medium yellow, high red); icon = type; form = status | User request; severity is what an admin scans for |
| 2026-11-04 | 3 | A dispatch proposal may set severity (optional); approving applies it and `CrewAssigned` carries it | Severity is AI-suggested, so it needs a write path; citizens still cannot set it |
| 2026-11-04 | 3 | Seed data gets varied severities (keyword rule); only applies to a fresh seed | The demo map shows all three levels before the first triage run |
| 2026-11-04 | 4 | MCP over Streamable HTTP, open, tools return compact records | Current Spring AI transport; demo scope |
| 2026-11-04 | 4 | One pending proposal per report and kind, enforced in the Report Service | The single writer is the only place that stops duplicates across runs |
| 2026-11-04 | 5 | "Needs triage" = NEW and not in a pending proposal | "Triage now" in a live demo must include a report added a minute ago |
| 2026-11-04 | 5 | `POST /api/run` is async; the web app polls `/api/runs/latest` | Runs take ~1–2 min; nginx times out at 60 s |
| 2026-11-04 | 5 | Pre-fetch reports and crew load through MCP before calling Gemini | Fewer model requests (free tier); an empty queue costs nothing |
| 2026-11-04 | 5 | Fallback models on 503/429 | Free-tier models are often busy or over quota |
| 2026-11-10 | 5 | Silent model counts as busy; stopped attempts cannot call tools | gemini-3.8-flash hung without an error, so runs hit the 180 s timeout, and the abandoned calls kept making tool calls |
| 2026-11-05 | 3 | Separate pages: `/` citizen app (map, filters, pin-first reporting, report details, "My reports"), `/admin` console, `/settings` (USER / ADMIN) | Citizens and admins see different things; chosen from the impeccable layout gallery (concept C) |
| 2026-11-05 | 3 | "My reports" = ids remembered in the citizen's browser (no accounts) | No login in scope; enough for the demo |
| 2026-11-05 | 3 | Citizens see Pending, Assigned and Fixed (filterable) but never Merged | Merged reports live on inside the kept report |
| 2026-11-04 | 3 | Duplicate search radius 200 m → **100 m** (200 m across), in the Dashboard default, the MCP tools and the agent prompt | User decision; the map shows the same circle the system checks |
| 2026-11-04 | 3 | UI calls NEW reports "Pending" (grey on the map); the API value stays NEW | Pending = no human decision yet; label-only change, no migration |
| 2026-11-04 | 3 | Severity is empty until triage (V3 migration); the AI proposes it, the admin approves it or changes it | A default "medium" pretended someone had assessed the report |
| 2026-11-04 | 3 | Admin may change severity and priority when approving a dispatch (`POST /api/proposals/{id}/approve` with an optional body) | Human stays in control of the AI's judgement |
| 2026-11-04 | 3 | Proposals heading renamed "AI proposals to review" | Avoids two meanings of "pending" on one screen |
| 2026-11-04 | 3 | Admin `DELETE /api/reports/{id}` + new `ReportDeleted` event; 409 if the report is in a proposal or has reports merged into it | Remove test/spam reports; the read model drops them, also on replay |
| 2026-12-13 | 7a | Copy the Dashboard (not the Report Service) into 3 regions; writes stay central | The read copy already rebuilds from Kafka; one writer keeps the data consistent |
| 2026-12-13 | 7a | "Closest" = lowest measured round trip, chosen by the browser; distance simulated by a per-region delay | How CDNs and geo-routing decide; on one laptop all containers are equally close |

## Open blockers
- GitHub plugin needs `GITHUB_PERSONAL_ACCESS_TOKEN` (optional; plain `git push` already works).
