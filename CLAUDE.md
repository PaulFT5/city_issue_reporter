# CEBP Stage 2: City Issue Reporter

University lab project (CEBP, Stage 2): a distributed software application on the Java platform. It must be buildable in **about 7 days**, so keep the scope minimal and don't add components unless asked.

## Project idea
Citizens report city problems (potholes, broken street lights, overflowing bins). They **pin the location manually on a map** and attach a **photo**. Every morning an AI agent finds duplicate reports and proposes a crew and priority for each problem. An admin approves or rejects the proposals.

Status: proposal written, **waiting for supervisor approval**. Implementation started (see tracker).

## Components
| Component | Role |
|---|---|
| **Report Service** | Reports, photos, crews, statuses and proposals. **The only service that writes the main DB** (PostgreSQL). Publishes events to Kafka. |
| **City Dashboard Service** | Read copy (H2) built **only from Kafka events**; it can rebuild itself by replaying the topic. Serves nearby reports, stats and crew load. |
| **Web Application** | Static HTML/JS page with a Leaflet + OpenStreetMap map. Citizen tab: pin, photo, type, submit. Admin tab: approve or reject AI proposals. |
| **MCP Server** | Spring AI MCP server, remote over HTTP. Calls the services over REST; **never writes the DB itself**. |
| **Triage Agent** | Spring AI + MCP client + Gemini (free tier). `@Scheduled` every morning, plus `POST /api/run` ("Triage now" button) for demos. Triages every NEW report not already in a pending proposal. |

## Communication
- Web App ↔ services: REST (two-way).
- Report Service → Kafka → Dashboard: events (one-way): `ReportCreated`, `ReportStatusChanged`, `ReportsMerged`, `CrewAssigned`, `ReportDeleted` (admin removal of test/spam reports).
- MCP Server ↔ Report Service (proposals) and ↔ Dashboard (queries): REST.
- Agent ↔ MCP Server: MCP. Agent ↔ Gemini: LLM API.

## MCP tools
- Read: `list_new_reports(since)`, `find_nearby_reports(report_id, radius_m)`, `get_report(report_id)`, `get_crew_load()`
- Propose (creates a **pending** proposal): `propose_merge(report_ids, reason)`, `propose_dispatch(report_id, crew, priority, severity?, reason)` (severity optional; applied on approval)

**Agent task:** every morning, take yesterday's reports, merge duplicates, and propose a crew and priority for each remaining report while balancing crew workload.

## Decisions
- Broker: **Apache Kafka** (official image, KRaft mode, no ZooKeeper) + Kafka UI. Not Redpanda.
- **No GPS and no mobile app**: the location is a manual map pin.
- **Issue types:** the user picks one from a short list: Road hazard, Pedestrian hazard, Lighting, Waste & cleanliness, Other. Each type maps to a crew (Roads, Lighting, Sanitation). AI may only *suggest* the type.
- **Severity** (low/medium/high): suggested by AI; defaults to medium without AI. The AI sets it through a dispatch proposal; map markers are coloured by severity.
- **AI photo categorization (Gemini vision) is optional**, to be done last if time allows.
- **Duplicates:** Haversine distance + same type, then the agent's LLM compares the descriptions.
- Photos are stored on a Docker volume; the DB keeps only the path.
- **Every HTTP API except MCP is documented with OpenAPI** (springdoc), including the Agent's `/run`.
- Deployment: one shared multi-stage `Dockerfile` (build arg `MODULE`) + one `docker-compose.yml`. API keys go in `.env` (git-ignored; template in `.env.example`).
- Possible extras if the supervisor wants more complexity: Notification Service (another Kafka consumer), dead-letter topic + `list_failed_events` tool.

## Tech stack
Java 21, Spring Boot 4.1.2, Spring AI 2.0.2, springdoc 3.2.0, Spring Data JPA, PostgreSQL, H2, Spring Kafka, springdoc-openapi, Spring AI (MCP server/client), Gemini, Leaflet, nginx, Docker Compose. Multi-module Maven: `events`, `report-service`, `dashboard-service`, `mcp-server`, `agent`, plus `web`.

## Implementation tracker
Progress, open issues and decisions per phase are tracked in **`docs/IMPLEMENTATION.md`**. Read it first, work on one phase at a time, and update it as you go.

## 7-day build order
1. Skeleton + compose (Postgres, Kafka) → 2. Report Service → 3. Dashboard Service → 4. Web UI → 5. MCP Server (test with MCP Inspector) → 6. Agent → 7. Optional photo AI, README, demo script.

## Docs folders
- `docs/`: Claude's space for essential project details, e.g. `docs/proposal.html`, the source of the PDF.
- `docs/presenation/` (the typo in the folder name is intentional; keep it): human-readable PDFs and descriptions for the supervisor. **Edit only with the user's explicit permission.** The PDF is rendered from `docs/proposal.html` with headless Edge (Python is not installed).

## Tooling notes
- Skills in this project: `karpathy-guidelines`, `impeccable` (front-end design; run `/impeccable init` before UI work).
- Plugins installed globally: superpowers, GSD, frontend-design, skill-creator, gopls-lsp, github (needs `GITHUB_PERSONAL_ACCESS_TOKEN`).
- No JDK/Maven on PATH: build via Docker; Maven wrapper for IntelliJ.
