---
name: City Issue Reporter
description: A dark city-operations console. Graphite panels, one lime signal, and a full-colour map.
colors:
  graphite-ground: "#111213"
  graphite-panel: "#1a1b1d"
  graphite-elevated: "#222326"
  seam: "#2c2d31"
  text: "#ececec"
  muted: "#9a9ca0"
  on-lime: "#111213"
  signal-lime: "#c6f432"
  signal-lime-hover: "#d4ff52"
  state-assigned: "#e3b341"
  state-fixed: "#5fd27a"
  state-danger: "#ff5c5c"
  severity-high: "#ff6b4a"
  severity-medium: "#ffd166"
  severity-low: "#6fcf97"
typography:
  display:
    fontFamily: "'Geist Mono', ui-monospace, monospace"
    fontSize: "28px"
    fontWeight: 500
    lineHeight: 1.2
    fontFeature: "tnum"
  headline:
    fontFamily: "Geist, system-ui, sans-serif"
    fontSize: "20px"
    fontWeight: 600
    lineHeight: 1.5
    letterSpacing: "-0.01em"
  title:
    fontFamily: "Geist, system-ui, sans-serif"
    fontSize: "15px"
    fontWeight: 600
    lineHeight: 1.35
  body:
    fontFamily: "Geist, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: 1.5
  body-sm:
    fontFamily: "Geist, system-ui, sans-serif"
    fontSize: "13px"
    fontWeight: 400
    lineHeight: 1.5
  label:
    fontFamily: "Geist, system-ui, sans-serif"
    fontSize: "11px"
    fontWeight: 500
    lineHeight: 1.5
    letterSpacing: "0.1em"
  mono:
    fontFamily: "'Geist Mono', ui-monospace, monospace"
    fontSize: "12px"
    fontWeight: 400
    lineHeight: 1.5
    fontFeature: "tnum"
rounded:
  sm: "4px"
  md: "6px"
  lg: "8px"
  pill: "10px"
  full: "50%"
spacing:
  xs: "4px"
  sm: "6px"
  md: "8px"
  lg: "12px"
  xl: "16px"
  gutter: "18px"
  section: "24px"
components:
  top-bar:
    backgroundColor: "{colors.graphite-panel}"
    textColor: "{colors.text}"
    height: "52px"
    padding: "0 20px"
  tab:
    backgroundColor: "transparent"
    textColor: "{colors.muted}"
    rounded: "{rounded.md}"
    padding: "6px 12px"
  tab-selected:
    backgroundColor: "{colors.graphite-elevated}"
    textColor: "{colors.text}"
  count-badge:
    backgroundColor: "{colors.graphite-elevated}"
    textColor: "{colors.muted}"
    rounded: "{rounded.pill}"
    padding: "0 6px"
  count-badge-on:
    backgroundColor: "{colors.signal-lime}"
    textColor: "{colors.on-lime}"
  button-primary:
    backgroundColor: "{colors.signal-lime}"
    textColor: "{colors.on-lime}"
    rounded: "{rounded.md}"
    padding: "9px 16px"
  button-primary-hover:
    backgroundColor: "{colors.signal-lime-hover}"
  button-primary-submit:
    backgroundColor: "{colors.signal-lime}"
    textColor: "{colors.on-lime}"
    rounded: "{rounded.md}"
    padding: "12px 16px"
  button-secondary:
    backgroundColor: "{colors.graphite-elevated}"
    textColor: "{colors.text}"
    rounded: "{rounded.md}"
    padding: "9px 16px"
  button-danger:
    backgroundColor: "transparent"
    textColor: "{colors.state-danger}"
    rounded: "{rounded.md}"
    padding: "9px 16px"
  filter-chip:
    backgroundColor: "{colors.graphite-panel}"
    textColor: "{colors.muted}"
    typography: "{typography.body-sm}"
    rounded: "{rounded.md}"
    padding: "5px 10px"
  filter-chip-checked:
    backgroundColor: "{colors.graphite-panel}"
    textColor: "{colors.text}"
  type-option:
    backgroundColor: "{colors.graphite-panel}"
    textColor: "{colors.muted}"
    rounded: "{rounded.md}"
    padding: "9px 10px"
  type-option-checked:
    backgroundColor: "{colors.graphite-elevated}"
    textColor: "{colors.text}"
  textarea:
    backgroundColor: "{colors.graphite-panel}"
    textColor: "{colors.text}"
    rounded: "{rounded.md}"
    padding: "10px 12px"
  tag:
    backgroundColor: "transparent"
    textColor: "{colors.muted}"
    rounded: "{rounded.sm}"
    padding: "1px 8px"
  map-overlay:
    backgroundColor: "{colors.graphite-panel}"
    textColor: "{colors.text}"
    rounded: "{rounded.md}"
    padding: "10px 12px"
  map-popup:
    backgroundColor: "{colors.graphite-elevated}"
    textColor: "{colors.text}"
    rounded: "{rounded.lg}"
    width: "280px"
  marker:
    backgroundColor: "{colors.graphite-ground}"
    rounded: "{rounded.full}"
    size: "28px"
  proposal-row-selected:
    backgroundColor: "{colors.graphite-elevated}"
    textColor: "{colors.text}"
    padding: "12px 18px"
  crew-bar:
    backgroundColor: "{colors.graphite-elevated}"
    rounded: "3px"
    height: "6px"
---

# Design System: City Issue Reporter

## Overview

**Creative North Star: "The Night Dispatch Console"**

A dark-first city operations console. The ground is graphite, surfaces are divided by 1px hairline seams instead of cards, and every machine fact (report codes, figures, timestamps, distances) is set in a monospaced face with tabular numerals. The side column is monochrome. One lime signal marks whatever is primary, selected or live. The map is the only place with full colour: a darkened OpenStreetMap basemap with issue markers coloured by severity.

Density is that of a working tool. The layout is a full-bleed map with a fixed 440px column, 13-14px text, uppercase tracked labels for sections and fields, and short key/value fact rows. The world rejects the white-card civic template with a blue pin and a sidebar form. Depth comes from stepping up one graphite tone, never from drop shadows.

Motion is quiet and meaningful. A long-tail ease-out (cubic-bezier(.16, 1, .3, 1)) runs crew-bar fills, new activity lines sliding in, and a lime pulse ring on a marker that just changed. Everything collapses to no motion under reduced-motion.

**Key Characteristics:**
- Graphite ground with four tonal steps and a 1px seam, no drop shadows
- Lime is the single accent: primary action, selection, highlight, live data
- State hues (amber, green, red) appear only where they mean state
- The map carries the colour: severity hue on the marker, issue type as its icon, status as its form
- Geist for words, Geist Mono for codes, figures and timestamps
- A lifecycle pipeline stepper (New, Assigned, Fixed, with Merged drawn as a branch)

## Colors

A monochrome graphite console with one lime signal, three state hues, and a three-step severity scale that lives only on the map.

### Primary
- **Signal Lime** (signal-lime): primary buttons (Submit report, Approve), the pending-count badge when there is something to decide, the selected issue type's border and icon, the selected proposal's kind label, the highlight ring on map markers, the draft pin, the map-hint icon, the set-pin icon, the "live" dot, the newest activity line, focus outlines, text selection and the caret. Its hover is a brighter lime (signal-lime-hover), used only for the primary button. Text on lime is always graphite (on-lime).

### Secondary (state hues)
- **Assigned Amber** (state-assigned): assigned work. Used for the crew-load bar's assigned segment and its legend swatch, and for CrewAssigned activity lines.
- **Fixed Green** (state-fixed): fixed reports. Used for fixed activity lines.
- **Alarm Red** (state-danger): destructive actions and errors. Used for the Reject button outline and text, form errors, rejected activity lines, and the offline live indicator.

### Tertiary (map severity hues)
- **High Vermilion** (severity-high), **Medium Yellow** (severity-medium), **Low Mint** (severity-low). A report's severity sets its marker's stroke, fill and icon colour, and the matching dot in the map legend. These hues appear nowhere else.

### Neutral
- **Graphite Ground** (graphite-ground): page and map background, the fill of an unfilled marker, the gap ring around a highlighted marker.
- **Graphite Panel** (graphite-panel): top bar, map overlays (filter chips, legend, hint), inputs, unselected type options, proposal row hover.
- **Graphite Elevated** (graphite-elevated): one step up. Used for the selected tab, the selected proposal row, popups, secondary buttons, count badges and empty bar tracks.
- **Seam** (seam): every 1px divider and border, plus the unreached step dot in the stepper.
- **Text** (text): primary text, and completed stepper dots.
- **Muted** (muted): secondary text, labels, inactive tabs, timestamps, the waiting segment of crew bars (at 45% opacity), and the merged activity lines.

### Named Rules
**The One Signal Rule.** Lime means primary, selected or live, and nothing else. It never decorates. Multi-select toggles (status filter chips) and navigation tabs show their on state with text colour and the elevated step, not lime. Lime is reserved for the single chosen thing and for live data.

**The State Hue Rule.** Amber, green and red appear only where they report a state: assigned, fixed, destructive/error. They never act as accents or section colours.

**The Map Holds the Colour Rule.** The severity hues live only on the map: markers and the map legend. The side column, popups included, stays graphite plus lime with no exception. The type picker's icons are monochrome and turn lime when their option is checked.

**The Basemap Below the Markers Rule.** The OpenStreetMap tiles are inverted, hue-rotated back and dimmed (`invert(1) hue-rotate(180deg) saturate(.55) brightness(.68) contrast(.85)`). They keep their real hues but stay darker and greyer than any marker. From zoom 16, where coloured POI glyphs appear, saturation drops further (`saturate(.2) brightness(.62) contrast(.8)`) so that markers stay the most saturated thing on screen.

## Typography

**Body Font:** Geist (with system-ui, sans-serif), weights 400/500/600/700
**Label/Mono Font:** Geist Mono (with ui-monospace, monospace), weights 400/500, tabular numerals

**Character:** One grotesque for words and its monospaced sibling for anything a machine produced. The pairing reads like a console where human sentences and system facts sit side by side.

### Hierarchy
- **Display** (Geist Mono 500, 28px, 1.2; 22px under 900px): the four stat figures in the stats strip.
- **Headline** (Geist 600, 20px, -0.01em): panel headings such as "Pending proposals". The report form's heading exists only for screen readers.
- **Brand** (Geist 700, 16px): the product name in the top bar. The city name follows it in muted 500.
- **Title** (Geist 600, 15px, 1.35): the description of the report in a popup. The Submit button also uses 15px.
- **Body** (Geist 400, 14px, 1.5): all running UI text, buttons (600), tabs and proposal summaries (500).
- **Body small** (Geist 400, 13px): filter chips, hints, fact rows, popup metadata.
- **Label** (Geist 500, 11px, 0.1em, uppercase, muted): section headings (Crew load, Activity), form field labels, stat captions, the map legend's Severity heading, and the "If approved" caption.
- **Mono** (Geist Mono 400, 12px, tabular): report codes, proposal kind and number, counts, crew-load figures, activity timestamps, the language select, and the description counter.

### Named Rules
**The Machine Facts Rule.** If a system produced it (a code, number, distance, timestamp or count), set it in Geist Mono with tabular numerals. Within a sentence, only the code switches to mono and the words stay in Geist.

**The Label Not Kicker Rule.** Uppercase tracked text names a field or section. It is never placed as a decorative line above a headline.

## Layout

The desktop layout is a 52px top bar over a two-column grid: the map fills the remaining width (minmax(0, 1fr)) and a fixed 440px side column sits behind a 1px left seam. The side column stacks three parts: the stats strip (four equal columns, hairline below), a scrolling panel (18px gutter, bottom edge fades out over 20px with a mask), and a fixed activity log (136px tall list, fading out over its last 28px).

Map overlays float 16px from the edges. Filter chips sit top-left, the legend bottom-left, the pin hint bottom-centre, and zoom controls top-right.

Rhythm runs on small steps: 4, 6, 8, 12, 16 px for internal gaps, an 18px panel gutter, and 24px above a section label. Proposal rows bleed to the column edge with negative margins so their hover and selected fills span the full width.

**Below 900px** the map moves on top and the panel goes below it. The top bar wraps and the tabs take a full-width row of equal buttons. The city name is hidden. The map is 52vh. The side column stops scrolling on its own and its masks are removed. Stat cells tighten and figures drop to 22px. The filter chips leave 56px on the right for the zoom control. The map legend is hidden. The activity log grows to its natural height.

## Elevation & Depth

The system is flat and uses tonal layering. Depth is one graphite step: ground (#111213), then panel, then elevated. A surface that is chosen or floating moves up one step. Borders are 1px seams. There are no drop shadows. Box-shadow appears only as a ring: the inset 1px seam on the selected tab, the gap-and-lime halo on a highlighted marker, the lime ring around the draft pin, and the fading pulse ring on a marker that just changed.

### Shadow Vocabulary
- **Inset seam** (`box-shadow: inset 0 0 0 1px #2c2d31`): selected tab outline.
- **Highlight halo** (`box-shadow: 0 0 0 3px #111213, 0 0 0 5px #c6f432`): a map marker tied to the hovered or selected proposal; also scales the marker to 1.25.
- **Draft ring** (`box-shadow: 0 0 0 2px #c6f432`): the citizen's unsaved pin.
- **Live pulse** (keyframes from `0 0 0 0 rgb(198 244 50 / .7)` to `0 0 0 16px rgb(198 244 50 / 0)`, 1.6s, twice): a marker whose report just arrived or changed.

### Named Rules
**The One Step Up Rule.** To lift something, move it one graphite step up and give it a seam. Never cast a shadow.

## Shapes

Corners are gently rounded at 6px (rounded.md) for every control: buttons, tabs, chips, type options, inputs and map overlays. Small media and tags use 4px. Popups use 8px. Count badges are pills (10px). Markers, dots and stepper nodes are circles. Crew bars are 6px tall with 3px ends. Icons are 16px stroked line glyphs (2px stroke, round caps and joins) in currentColor, and 14px inside markers, where the icon names the issue type.

### Named Rules
**The Status Is Form Rule.** On a marker, hue says the severity, the icon says the issue type and form says the status. Pending (API value NEW, no human decision yet) is a grey outline whatever its severity; severity hue appears only once an admin has approved a dispatch. Assigned is filled (severity-hue fill, ground-coloured icon). Fixed is faded to 55%. Merged is a dashed stroke at 50%. The legend and the stepper repeat the same forms in muted grey. Never encode status or type with a hue.

## Components

### Top Bar
Panel-toned, 52px tall, with a seam below. From left to right: the brand (product name plus muted city), the tabs, then on the right the live indicator (8px lime dot with mono clock, which turns red with red text when offline) and the EN/RO select (elevated, seamed, mono 12px).

### Tabs
- **Default:** transparent, muted 500 text, 6px radius, 6px 12px padding. On hover the text turns to text colour.
- **Selected:** text colour on the elevated step with an inset seam.
- **Count badge:** a mono 12px pill on the elevated step. It turns lime with graphite text when proposals are pending.

### Buttons
- **Shape:** gently rounded (6px), 9px 16px, Geist 600, 8px icon gap. Background and border transition over .2s on the system ease.
- **Primary:** lime with graphite text. On hover it brightens to signal-lime-hover. The form's Submit is full-width at 12px 16px and 15px.
- **Secondary:** elevated step, seam border, text colour. On hover the border turns muted. Used for Add photo and Triage now (lime stays on Approve).
- **Danger:** transparent with a red border and red text. On hover it gets a 10% red wash. Used for Reject, pushed to the far right of the action row.
- **Link:** muted underlined text (3px offset) that turns text-coloured on hover.
- **Disabled:** 50% opacity with a progress cursor.

### Chips (status filter)
- **Style:** panel step, seam border, muted 13px text. A hollow 8px status dot and a mono count.
- **Checked:** text colour and a muted border. Lime is not used here (multi-select).
- **Focus:** a lime 2px outline on the chip when its hidden checkbox has focus.

### Stats Strip
Four equal cells under the top bar, divided from the panel by a seam: a label caption over a mono 28px figure (Open, Assigned, Fixed, Today).

### Report Form
- **Field:** a label caption over the control, 8px gap. Fields are 14px apart.
- **Pin status:** a muted line with a pin icon. Once a pin is set, the text becomes text-coloured, the icon turns lime and the coordinates are shown.
- **Type picker:** a two-column grid of radio options (6px gap). An odd last option spans both columns. Unselected options are panel-toned, seamed and muted, with a monochrome icon. Checked options get a lime border, a lime icon, the elevated step and text colour.
- **Textarea:** panel step, seam, 6px radius, 10px 12px, at least 64px tall. On focus the border turns muted and the global lime outline applies. A mono counter is right-aligned below.
- **Photo row:** a secondary button covering a hidden file input, plus a 48px preview tile (4px radius).
- **Message:** errors in red, success in lime.

### Proposal Rows
A seamed list of full-bleed rows. Each head is a three-part grid: the mono kind label with an icon (MERGE or DISPATCH plus the number), a single-line ellipsised summary with mono codes, and an optional crew tag (4px radius, seam border, muted 11px). Rows take the panel step on hover. The selected row moves to the elevated step, its kind label turns lime, and it opens to show:
- the reason in text colour;
- **fact rows**: a 96px muted key column and a text value column, 13px, with mono values for codes and distances;
- **"If approved"**: a label caption followed by the lifecycle stepper showing the outcome;
- photo thumbnails (72x54, 4px radius, seamed);
- actions: Approve (primary) on the left, Reject (danger) at the far right.

Hovering or selecting a proposal gives its reports' markers the lime highlight halo on the map.

### Lifecycle Stepper (signature)
A horizontal pipeline in 12px muted text: New, Assigned, Fixed. The steps are 10px ring nodes joined by flexible 1px seam lines. Reached steps are filled with text colour. The current step is filled lime and labelled in text colour. Steps not yet reached keep a seam ring. **A merge is drawn as a branch**: below the main line, an L-shaped 1px muted connector leaves from under New and leads to a dashed lime node labelled "Merged into TM-…". The main line then shows New done and the rest off. The stepper appears in map popups (current state) and in proposal details (the outcome if approved; a dispatch shows the crew and priority in the Assigned step).

### Crew Load
Rows on a 96px / 1fr / 64px grid: crew name, a 6px bar, and mono figures "assigned · waiting" right-aligned. The bar is an elevated track with an amber assigned segment followed by a muted 45% waiting segment, and its width eases over .6s. The heading row carries a small legend with matching 10x6 swatches.

### Activity Log
It sits pinned under the side column, behind a seam. Each line is an 88px / 1fr grid: a muted mono timestamp, then the event name in 500 weight coloured by state (text for created, amber for assigned, green for fixed, red for rejected, muted for merged) followed by its detail. Lines are separated by seams. A freshly arrived line shows its event name in lime and slides in from 6px above over .7s.

### Map Legend
A bottom-left panel overlay, 12px. It has a Severity label caption, three severity rows from High to Low (10px hue dot plus name), then a seam, then muted status forms: an outline dot for New, a filled dot for Assigned, a faded outline for Fixed and a dashed outline for Merged. It is hidden below 900px.

### Map Hint
A bottom-centre panel pill (500 weight, lime pin icon) asking the citizen to click the map. It is shown only on the citizen tab while no pin is set and does not intercept pointer events.

### Popups
Elevated step, seam border, 8px radius, fixed 280px width, zero padding. An optional 140px cover photo sits on top. The body (12px 14px 14px, 8px gap) holds a mono muted code line with a muted type icon, a 15px/600 description, the lifecycle stepper and a muted 13px metadata line. Zoom and attribution controls are re-skinned to the panel step and seams.

### Citizen Page (`/`)
The map fills everything below the shared top bar (the Report a problem / Admin links, language, settings avatar). Floating on the map:
- **Left column (360px, 8px gaps):** the filter card on top (Status: Pending / Assigned / Fixed; Severity: High / Medium / Low / Not assessed; chips at 5px 12px), then the **My reports** card. Its bar reads "My reports: N" (count in lime mono), then a 1px seam divider, then a 44px arrow button (› closed, ⌄ open). The list is glued under the bar. When open, the column stretches down to 8px above the legend and the list scrolls inside it.
- **Legend:** bottom-left; severity hues, the grey pending outline, and the 100 m duplicate-check area.
- **Report button:** bottom-right lime pill. Zoom sits top-right under the bar and shifts left while a drawer is open.
- **Pin first:** a tap drops a draggable lime pin with a dashed lime 100 m circle (the same radius the system uses for duplicates). The map zooms to 16, and a popup offers "Report a problem here".
- **Drawers (420px, right; bottom sheet on phones):** the report form, and the report details (photo, pulsing lifecycle stepper, code, type, date, severity, description).
- **Hidden from citizens:** Merged reports, the activity log and the proposals.

### Settings (`/settings?role=user|admin`)
Single 640px column. A profile card at the top (18px radius) shows USER or ADMIN at 24/700, a muted subtitle and a lime role tag, with a 64px avatar on the right. Below it, grouped rows (18px radius) with a 36px icon tile, a title and a muted detail. Only Language is active (an EN/RO segmented control, lime when selected). Every other row is at 40% opacity with a "Soon" tag.

## Do's and Don'ts

### Do:
- **Do** keep lime for the primary action, the single selected thing, highlights and live data.
- **Do** separate regions with 1px seams (#2c2d31) and lift chosen or floating surfaces one graphite step.
- **Do** set codes, counts, figures, distances and timestamps in Geist Mono with tabular numerals.
- **Do** show marker severity by hue, issue type by icon and status by form (outline, filled, faded, dashed), and repeat severity and status in the legend.
- **Do** keep the basemap darker and greyer than the markers, and desaturate it further from zoom 16.
- **Do** use the shared long-tail ease (cubic-bezier(.16, 1, .3, 1)) for state motion, and drop all motion under prefers-reduced-motion.
- **Do** give every custom control (hidden radio or checkbox) a visible 2px lime focus outline at a 2px offset.

### Don't:
- **Don't** cast drop shadows. Rings (inset seam, highlight halo, pulse) are the only use of box-shadow.
- **Don't** use severity hues outside the map, and don't give issue types their own colours.
- **Don't** use amber, green or red as decoration. They mean assigned, fixed and destructive/error.
- **Don't** add a second accent next to lime, or make lime the "on" state of multi-select filters or tabs.
- **Don't** fall back to white cards, a blue pin or a light theme. The world is dark-first (color-scheme: dark).
