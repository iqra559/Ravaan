# Ravaan — instructions for Claude Code

Ravaan is our university Mobile Application Development course project (group of 3, deadline 15 January 2027): a Karachi bus-tracking demo with a **simulated** fleet. There is no real GPS. The goal is to show the idea and working of live bus tracking; real-world GPS integration is future work.

## Source of truth
- The full specification is in `docs/Ravaan_System_Design.md`. Follow it, **except where this file overrides it** (sections "Our route set" and "Simplified scope" below win over the spec).
- If something is unclear or conflicts, stop and ask me instead of guessing.

## Our route set (overrides spec §7.1)
Six physical routes, eight services. R1 and R9 have both RED and PINK buses on the same route line.

| routeId | Service types on it | Buses (4 per service) |
|---|---|---|
| R1 | RED, PINK | SIM-R1-RED-01..04, SIM-R1-PINK-01..04 |
| R9 | RED, PINK | SIM-R9-RED-01..04, SIM-R9-PINK-01..04 |
| R2 | RED | SIM-R2-RED-01..04 |
| R12 | RED | SIM-R12-RED-01..04 |
| EV-1 | EV | SIM-EV-1-01..04 |
| EV-2 | EV | SIM-EV-2-01..04 |

Total 32 simulated buses. Store serviceType on each bus, not only on the route. Directions are `{routeId}_A` (up) and `{routeId}_B` (down).

## Route data
- Our group collects famous stops (about 8–12 per route) with latitude/longitude into `data/ravaan_route_data.csv` (columns: route_id, service_type, direction, sequence, point_type STOP/WAYPOINT, stop_name_en, stop_name_ur, latitude, longitude, source, collected_by, notes).
- If only direction A rows exist for a route, direction B is A in reverse order.
- WAYPOINT rows are road bends between stops (used only for the line and movement, never shown as stops).
- Convert this CSV into the packaged JSON seed + Room import. Validate it (no duplicate sequence, valid coordinates inside Karachi, at least 2 points per direction).
- **Never invent real stop names or coordinates.** Until the CSV is filled, use clearly labelled synthetic fixtures (`TEST_` prefix) that are never shipped as real data. Route lines are approximate; the app must say so.

## Simplified scope (overrides spec for the 15 Jan deadline)
Must have:
- Java/XML, five tabs (Home, Routes, Map, Saved, More), Material theme with light/dark mode.
- Routes list with RED/PINK/EV filter, route details with A/B direction and ordered stops, search, favourites in Room.
- MapLibre + OpenFreeMap map showing route lines, stops and moving simulated buses with attribution.
- Admin simulator (hidden entry: 5 taps on version in About) with Firebase Auth email/password login, Start/Pause/Resume/Stop, one ScheduledExecutorService tick (~1 s), publish to Firebase Realtime Database every ~5 s.
- Passenger devices read bus positions from Firebase and show ETA per stop (spec §9 formula), "Simulated" label, and stale/paused/offline states.
- Basic Firebase security rules: public read of live data and fleet status, writes only by allowlisted admin UIDs.
- Nearby stops with optional foreground location (2 km radius).

Nice to have (only if time remains, in this order):
1. Urdu translation (values-ur) and RTL.
2. Local arrival notifications while the app is open.
3. Per-bus admin controls (speed override, artificial delay), simulation logs.
4. Writer lease/session protocol from spec §8.7 (for now a single designated admin device is enough).

Skip for this deadline: Firebase emulator test suite, 60-minute soak test, migration tests.

Deliverables besides the app: public GitHub repo with a good README (problem, solution, features, screenshots, setup, group member names), and a project report that clearly states the Problem and the Solution. An optional demo video can be added to the repo.

## UI design (approved direction)
The approved design is in `docs/design/` as one HTML file per screen (Splash, Main = Home, Routes, Route = live ribbon, Stop = arrivals, Map = live bus) plus a README. Read those files for exact colors, sizes, spacing and layout and match them closely in Android XML. Never use a WebView for them.
- Brand: name RAVAAN, logo = "R" with a location-pin loop, tagline "The City, Always Moving." / Urdu "شہر، ہمیشہ متحرک".
- Light theme: warm cream background #F4F1EA, charcoal #1D211F text and dark cards, white cards with #E5DFD3 borders, 16–24dp corners.
- Dark theme: #121513 / #1D211F surfaces, light text #F4F1EA. The Map screen follows the app theme (light or dark map style).
- Service colors: Red #D63A43, Pink #C8336F, EV #1A7D5C (always paired with text, never color alone).
- Fonts: Bricolage Grotesque (headings, big numbers) and Inter (body), bundled as downloadable/res fonts.
- Signature feature: the **Live Ribbon** on Route Details — the route as a vertical colored line, stops as rings, passed stops faded, simulated buses as pills on the line with per-stop ETA, and an Up/Down direction toggle.
- Home: logo header + bell, search, dark "Next bus at your stop" countdown card with a mini progress line, Bus services cards, Nearby stops with ETA chips, popular route.
- Floating dark rounded bottom navigation with 5 tabs.
- "Simulated" label on every tracking surface.

## Hard rules
- **Java only**, XML Views, ViewBinding. No Kotlin, no Compose.
- Pin exact dependency versions. Room 2.x with Java `annotationProcessor` (not KSP / not room3).
- No passenger accounts, payments, background service, WorkManager simulator or background location.
- Passenger location never leaves the device (not in Firebase, Room, preferences or logs).
- Never put passwords, API secrets or service credentials in the app code.
- No network, database or geometry work on the main thread.
- Git and GitHub are REQUIRED by our teacher (this overrides spec §2.3 "no Git"). Commit after each phase with a clear message. Never commit secrets: keep google-services.json, keystores and local.properties out of the repo via .gitignore, and give setup instructions in the README instead.

## How we work
- One phase at a time, following the phase table at the end of the spec, using the simplified scope above.
- At the end of each phase: build with `gradlew assembleDebug`, fix errors, then give a short summary: what was done, what is pending, and exactly how to test it on the emulator.
- Keep explanations simple; we need to explain the code in our viva.
- My laptop is slow (8 GB RAM, Pixel 4 API 30 emulator). Don't run the emulator yourself; build only when needed.
