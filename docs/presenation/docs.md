# City Issue Reporter

*Project proposal: Stage 2, distributed Java application*

## The problem
Citizens notice potholes, broken street lights, overflowing bins and similar problems, but reporting them is slow. The city receives many duplicate reports and has to sort them and assign them to work crews by hand.

## The solution
A web platform where citizens report a problem by **pinning it on a city map**, attaching a **photo** and choosing a category. An **AI agent** reviews the new reports every morning: it finds duplicates and proposes which crew should fix each problem, and with what priority. A city administrator then approves or rejects each proposal.

## Components

| Component | What it does |
|---|---|
| **Report Service** | Receives reports and photos, manages crews and status changes, and applies approved proposals. It is the **only service that writes to the main database**. |
| **City Dashboard Service** | Keeps its own copy of the data, built only from events. Answers queries such as nearby reports, statistics per category and crew workload. |
| **Web Application** | A map interface. Citizens pin and submit reports; administrators see all reports and approve or reject the AI proposals. |
| **MCP Server** | Exposes the system to AI agents through tools (see below). |
| **Triage Agent** | An AI agent that runs every morning and uses the MCP tools to organize the new reports. |

## How the parts communicate
- The Web Application talks to the services over **REST APIs documented with OpenAPI** (Swagger).
- Every change in the Report Service is published as an event to **Apache Kafka** (for example: report created, status changed, reports merged, crew assigned).
- The Dashboard Service consumes these events to build its own copy of the data, and can rebuild it by replaying the events.
- The MCP Server reads data from the services and sends proposals to the Report Service. It never writes to the database itself.

```
Web App ──REST──► Report Service ──events──► Kafka ──► Dashboard Service
                        ▲                                   ▲
                        │ proposals                         │ reads
                        └──────────── MCP Server ───────────┘
                                         ▲
                                         │ MCP
                                    Triage Agent (AI)
```

## AI and agentic part

**MCP tools**
- `list_new_reports`: reports submitted since a given time
- `find_nearby_reports`: reports close to a given one (possible duplicates)
- `get_report`: the details of one report
- `get_crew_load`: open jobs for each crew
- `propose_merge`: proposes merging duplicate reports
- `propose_dispatch`: proposes a crew and priority for a report

**Agent task:** *Every morning, take yesterday's reports, merge the duplicates, then propose a crew and a priority for each remaining problem while balancing the crews' workload.*

All proposals stay **pending** until an administrator approves them, so a human always has the final decision.

**Optional:** when a photo is uploaded, an AI vision service suggests the problem category automatically.

## Technologies
- **Java 21, Spring Boot**: all services
- **PostgreSQL**: main database (written only by the Report Service)
- **Apache Kafka**: event streaming between services
- **Spring AI**: MCP server and AI agent, using a free-tier LLM (Google Gemini)
- **Leaflet + OpenStreetMap**: the map in the web application
- **OpenAPI / Swagger**: API documentation
- **Docker / Docker Compose**: the whole system starts with one command

## How the requirements are met

| Requirement | Covered by |
|---|---|
| At least 3 distinct components | Report Service, Dashboard Service, Web Application |
| HTTP APIs documented with OpenAPI | Every REST service |
| Message broker | Apache Kafka |
| Single source of truth | Only the Report Service writes to the database; the others use events |
| Containerization | Docker Compose |
| Remote MCP server, at least 3 tools (read and propose) | 6 tools: 4 read, 2 propose |
| Agent with a concrete task | Morning triage of new reports |
| AI integration | The LLM-based agent, plus optional photo categorization |

## Possible extensions
- A Notification Service that informs citizens when their report is assigned or fixed
- Monitoring of failed events, with an extra MCP tool for an operations agent
