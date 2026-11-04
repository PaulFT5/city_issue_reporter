# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Stack

Static HTML/CSS/JS served by nginx (no framework, no build step). Leaflet + OpenStreetMap for the map. nginx also reverse-proxies the APIs on one origin: `/api/…` → Report Service, `/dashboard/api/…` → City Dashboard Service.

## Users

- **Citizen** of Timișoara: notices a city problem (pothole, broken street light, overflowing bin) and reports it, on a desktop or on a phone browser while standing in the street.
- **City admin**: reviews the AI triage proposals each morning (merge duplicates, dispatch a crew with a priority) and approves or rejects them.
- **Primary audience in practice:** the university supervisor watching a lab demo (CEBP, Stage 2). The UI must make the distributed system's flow easy to see and convincing in a few minutes.

## Product Purpose

City Issue Reporter collects citizen reports with a manual map pin and an optional photo. Every morning an AI agent finds duplicates and proposes a crew and priority for each problem; an admin approves or rejects. Success = a clean end-to-end demo: report on the map → event flows → AI proposal → admin approval → map updates.

## Positioning

Humans stay in control: the AI only proposes (merges, dispatches, suggested type/severity); nothing changes until an admin approves.

## Operating Context

- Two tabs on one page: **Citizen** (pin, photo, type, description, submit; see existing reports on the map) and **Admin** (pending proposals with approve / reject).
- Map centred on Timișoara, zoom 14. Pins outside the city are rejected by the server (400).
- Markers reflect issue type and status; popups show a photo thumbnail (click for full size).
- Admin tab has no authentication (demo only; known limitation).

## Capabilities and Constraints

- **Issue types (fixed list):** Road hazard, Pedestrian hazard, Lighting, Waste & cleanliness, Other. Crews: Roads, Lighting, Sanitation.
- **Status:** NEW → ASSIGNED → FIXED, or NEW/ASSIGNED → MERGED. Severity low/medium/high (default medium). Priority 1–3.
- **Photos:** optional, JPEG/PNG/WebP, max 5 MB (413 if larger).
- No GPS, no mobile app: location is always a manual pin.
- **Languages:** English by default, with a language selector for Romanian.
- **Responsive:** must work on desktop and phone browsers.
- Must be buildable within the 7-day project; keep scope minimal.

## Evidence on Hand

- Seed data: 30 reports in Timișoara from "yesterday", with 5 duplicate clusters and one same-place-different-type decoy (`POST /api/seed`).
- No real users, testimonials or city partnerships: do not fabricate any.

## Product Principles

1. Reporting a problem takes seconds: pin, pick a type, submit.
2. The AI suggests, the human decides.
3. Show the system working: state changes are visible on the map right after they happen.
4. Demo clarity over feature breadth.
