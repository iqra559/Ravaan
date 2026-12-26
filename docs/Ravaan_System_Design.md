# RAVAAN — COMPLETE SYSTEM DESIGN & TECHNICAL SPECIFICATION

**The City, Always Moving.**  
Initial Stage • Architecture baseline 1.0 • 25 December 2026  
Status: complete design specification; geographic dataset requires the verification gates identified below. No Android application implementation is included.

> **Simulation disclosure:** Ravaan is a university demonstration. Every bus position, speed, delay and arrival estimate is simulated. These values do not describe the actual locations, service frequency or traffic conditions of Karachi buses.

## 1. Introduction

### 1.1 Purpose and problem

Ravaan helps passengers explore seven selected Karachi People's Bus Service routes, locate selected stops, follow a shared simulated fleet and compare direction-aware arrival estimates. Static information remains useful without internet access; dynamic tracking depends on a visible, connected administrator simulator.

The project demonstrates the architecture of a tracking system without onboard devices, driver accounts or government GPS feeds. Its principal engineering problems are consistent movement of independent buses, correct stop ordering, credible simulation-based ETA, safe synchronization and honest handling of interrupted data.

### 1.2 Audience and scope

This document is the architectural reference for Android developers, the project owner, data collectors, testers and course assessors. It specifies interfaces, state transitions, storage contracts, screens, algorithms, failure handling and implementation acceptance criteria. It intentionally contains design notation rather than application source code.

The MVP is one Java/XML Android application with a public passenger navigation graph and a restricted administrator graph. One designated device or emulator runs the fleet. Other devices consume its Firebase records. There is no separate application server.

### 1.3 Decision status

**Fixed requirements** come from the project brief. **Design decisions** below resolve unspecified behavior. **Data dependencies** are facts that require collection or verification rather than invention.

| Decision | Status and consequence |
|---|---|
| Seven routes, explicit RED/PINK/EV categories, four buses each | Fixed; never infer category from code |
| One foreground simulator, no foreground service | Fixed; leaving its dashboard safely pauses movement |
| Route IDs equal public route codes | Design decision; stable strings such as `EV-01` |
| A/B direction IDs | Design decision; `R9_A`, `R9_B`, `EV-01_A`, `EV-01_B` |
| Eleven selected stops per route as the collection target | Planning assumption within the requested 10–12 range; direction lists may differ |
| Route coordinates, per-direction order and geometry | Unresolved data dependency; this document does not pretend to supply a verified seed dataset |
| Minimum Android API 23 | Proposed compatibility floor, subject to the selected dependency build check |
| Actual SDK and library versions | Pin a tested compatible set during foundation work; never use dynamic versions |

The design can be implemented before all geography is collected using clearly synthetic unit-test fixtures. A seven-route Karachi demonstration cannot pass acceptance until the actual seed data is reviewed. An approximate line is acceptable; fabricated attribution or an invented official stop is not.

## 2. Functional and Non-Functional Requirements

### 2.1 Functional requirements

| ID | Required behavior | Acceptance evidence |
|---|---|---|
| FR-01 | Open Home without authentication | Fresh install reaches Home without account prompt |
| FR-02 | Explore seven routes and three categories | Exact registry in §7; R12 RED, R9/R10 PINK |
| FR-03 | Search local route and stop names | Works in airplane mode after seed installation |
| FR-04 | Show independent A/B sequences and geometry | Changing direction changes both stop order and line |
| FR-05 | Display multiple shared simulated buses | Two passenger devices observe the same session and sequence |
| FR-06 | Calculate direction-aware per-bus ETAs | Passed, opposite-direction and stale buses excluded |
| FR-07 | Offer nearby stops with optional location | Denial preserves search, route and tracking access |
| FR-08 | Persist route and stop favourites locally | Saved state survives process death; no account |
| FR-09 | Support English/Urdu and three theme choices | RTL and light/dark acceptance tests pass |
| FR-10 | Emit opt-in local arrival/delay notifications | Only while foreground monitoring is active |
| FR-11 | Authenticate provisioned administrators | Non-allowlisted account cannot publish |
| FR-12 | Start, pause, resume, stop and reset fleet | Lifecycle semantics in §8 are observed |
| FR-13 | Configure speeds, dwell, turnaround and artificial delays | Validated configuration changes have deterministic effects |
| FR-14 | Distinguish configured/running/paused/unavailable fleet | Counts reflect current qualified data, not a fixed “28 active” label |
| FR-15 | Explain simulation on tracking surfaces | Persistent “Simulated” label plus detailed About explanation |

### 2.2 Quality targets

These are project acceptance targets, not measurements of an application that already exists.

| Area | Target |
|---|---|
| Movement | One coordinated tick near 1 second; no shared mutable bus state |
| Publishing | One grouped fleet frame near every 5 seconds, plus control transitions |
| Freshness | At age ≥15 seconds, positions lose live status and ETA |
| Responsiveness | Local search results within 300 ms at the MVP dataset size on the selected test device |
| Processing | All 28-bus calculation work within 100 ms per tick in a representative debug/performance run |
| UI | No network, database import or geometry preprocessing on the main thread |
| Reliability | At least 60 minutes of repeated route cycling without skipped stops, growing listeners or duplicate schedulers |
| Accessibility | 48 dp touch targets; 4.5:1 normal-text contrast and 3:1 meaningful non-text contrast target |
| Privacy | Passenger coordinates absent from Firebase, preferences, database and logs |
| Security | Deny public writes and private-data reads; malformed writes rejected in emulator tests |
| Maintainability | Geometry/fleet configuration updates do not require simulation algorithm changes |

### 2.3 Constraints and exclusions

Use Java, XML Views, AndroidX, Material Components, Room/SQLite, Firebase Realtime Database, Firebase Authentication for administrators, MapLibre Native, OSM-derived maps, Fused Location Provider, ScheduledExecutorService, SharedPreferences and local Android notifications.

Exclude passenger accounts, subscriptions, profiles, wallets, payment, driver accounts, live vehicle GPS, official traffic predictions, paid mapping/routing APIs, microservices and continuous background simulation. Do not introduce a Git or GitHub workflow. Use Android Studio project snapshots, dated exports and an explicit change log for the course deliverables.

Assume demo devices have Google Play services for optional fused location and access to the configured Firebase project. Lack of Play services disables nearby-location features gracefully. Cloud and tile services have no project-controlled availability guarantee.

## 3. System Actors and Use Cases

### 3.1 Actors and permissions

| Actor | Responsibilities | Authority |
|---|---|---|
| Passenger | Browse, track, save, choose settings and optional alerts | Local data and narrow public Firebase reads; no cloud writes |
| Administrator | Operate the designated simulator and inspect local logs | Firebase Auth plus UID allowlist plus active session ownership |
| Project owner | Provision accounts, maintain allowlist, approve route package and deploy rules | Firebase console/project administration; outside passenger UI |
| Android OS | Deliver lifecycle, permissions, location and notifications | Can stop process and deny permissions at any time |

### 3.2 Use-case diagram

```mermaid
flowchart TD
  P[Passenger] --> Explore[Explore routes and selected stops]
  P --> Track[Track buses and compare ETAs]
  P --> Local[Save favourites and preferences]
  P --> Nearby[Find nearby stops]
  Nearby --> Permission{Location permitted?}
  Permission -->|Yes| Distance[Local proximity calculation]
  Permission -->|No| Search[Manual search]
  A[Administrator] --> Auth[Authenticate and authorize]
  Auth --> Control[Control simulator and buses]
  Control --> Track
  O[Project owner] --> Provision[Provision accounts and data]
  Provision --> Auth
  Provision --> Explore
```

### 3.3 Use-case contracts

| Use case | Preconditions and normal flow | Alternatives and postconditions |
|---|---|---|
| Explore route | Seed loaded → select category → route → direction → stop/map | Missing direction disables its map/ETA with explanation; local content stays accessible offline |
| Track a bus | Select marker or row → resolve bus ID → observe route and fleet | Missing/stale bus opens details with unavailable status; never substitutes another bus |
| View arrivals | Select physical stop → choose route/direction occurrence → filter and rank | Empty list explains no approaching buses; terminal layover excluded from future direction |
| Save item | Valid route/stop → toggle bookmark → Room transaction | Write failure restores former icon and offers retry; duplicate insert is idempotent |
| Start simulator | Authenticated/allowlisted → valid dataset → online → acquire lease → publish initial frame | Occupied lease, invalid geometry or denied write prevents movement |
| Change bus | Dashboard active → select bus → validate control → apply at tick boundary | Failure pauses affected bus or fleet as specified; acknowledged frame confirms remote visibility |
| Exit dashboard | Back/home/screen-off → freeze → best-effort PAUSED publish → release resources | If publish fails, heartbeat expiry still makes clients unavailable |

## 4. Technology Stack

| Technology | Ravaan purpose and choice | Integration constraint |
|---|---|---|
| Android Studio, Java, Groovy Gradle scripts | Native Android course project and Java source throughout | No Kotlin/Compose source introduced |
| XML, ConstraintLayout, ViewBinding | Screen layout and type-safe view access | Clear fragment binding in `onDestroyView` |
| Material Components, AppCompat | DayNight themes, controls, sheets and accessible navigation | Customize tokens and typography; use Views widgets |
| Fragment, Navigation | One activity and two navigation graphs | Admin graph has no public tab/menu destination |
| Lifecycle, ViewModel, LiveData | Screen state and lifecycle-aware observation | ViewModel does not retain Activity, Fragment, MapView or binding [S03] |
| RecyclerView/ListAdapter | Routes, stops, arrivals and fleet rows | Stable IDs and diff updates |
| Room 2.x/SQLite | Structured offline seed, favourites and designated-device settings | Java `annotationProcessor` with `androidx.room:room-compiler`; no KSP requirement for the selected line [S01] |
| Firebase Realtime Database Android SDK | Shared dynamic snapshots and session state | Use Java SDK and narrow listeners, no Firestore substitution [S04] |
| Firebase Authentication | Provisioned administrator email/password sign-in | Never implement public sign-up; allowlist remains authorization boundary [S07] |
| MapLibre Native Android | XML MapView, route lines and symbol layers | Java-callable SDK APIs; official sample syntax may be Kotlin, which is not the project language [S10, S11] |
| OpenFreeMap and OpenStreetMap | Proposed free basemap provider and geographic source | Preserve style-provider and OSM attribution; recheck terms before release [S12–S15] |
| Fused Location Provider | Optional foreground passenger fix | Local-only coordinates; approximate permission supported [S08, S09] |
| ScheduledExecutorService | One serialized simulation/control loop | One executor, never one timer per bus |
| SharedPreferences | Theme and notification choices | Locale resolution coordinated with AppCompat/platform [S17] |
| NotificationCompat and Android notification system | Local arrival/delay alerts | Permission on API 33+, channels on API 26+ [S16, S22] |

**Version policy.** The Room 2.x release page checked for this design lists 2.8.5 and Java annotation processing. The general Room guide instead describes a Room 3/KSP path. Select the documented 2.x Java-compatible artifact family and validate its exact version with the foundation build; do not mix `androidx.room` and `androidx.room3`. [S01, S02] Select a stable MapLibre artifact with the required device ABI support and a compatible Firebase BoM. Pin Android Gradle Plugin, Gradle, JDK, compileSdk, targetSdk and libraries in the dependency register after a Java/XML smoke build. This document does not claim that a build was performed.

## 5. System Architecture

### 5.1 Overall system

```mermaid
flowchart TD
  Admin[Designated Android simulator] -->|Administrator sign-in| Auth[Firebase Authentication]
  Admin -->|Grouped simulated frames| RTDB[Firebase Realtime Database]
  RTDB -->|Public route and status listeners| Passenger[Passenger Android devices]
  Admin --> ARoom[Local Room data and fleet configuration]
  Passenger --> PRoom[Local Room data and favourites]
  Passenger -->|Optional local fix| FLP[Fused Location Provider]
  Passenger --> Map[MapLibre MapView]
  Map -->|Style and tiles| Tiles[OpenFreeMap]
  Tiles --> OSM[OpenStreetMap geographic data]
```

The two Android roles use the same route package/version. Firebase carries no stop catalogue or passenger position. Static and live data meet in repositories/domain components on the device. The authority for a bus position is the central simulator's published frame, never an independent passenger simulation.

### 5.2 Layers and component relationships

```mermaid
flowchart TD
  subgraph Presentation
    Views[Fragments and XML] --> VM[ViewModels and LiveData]
  end
  subgraph Domain
    VM --> RouteMgr[RouteManager and FavouriteManager]
    VM --> TrackMgr[BusTrackingManager and ETAEngine]
    VM --> Sim[BusSimulationEngine]
    Sim --> Move[RouteMovementCalculator]
    VM --> Nearby[NearbyStopsManager and NotificationManager]
  end
  subgraph Data
    RouteMgr --> LocalRepo[Route and Favourite repositories]
    TrackMgr --> LiveRepo[TrackingRepository]
    Sim --> SimRepo[SimulationRepository]
    LocalRepo --> Room[Room DAOs]
    SimRepo --> Room
    SimRepo --> Remote[Firebase data sources]
    LiveRepo --> Remote
  end
```

Use one app module with packages `presentation.passenger`, `presentation.admin`, `domain`, `data.local`, `data.remote`, `data.repository` and `platform`. An application-scoped dependency container constructs repositories and factories; a dependency injection framework is unnecessary. Domain math operates on plain immutable Java values and can be tested without Android.

### 5.3 Component contracts

| Component | Inputs and responsibilities | Output, dependencies and failure contract |
|---|---|---|
| RouteManager | Route/direction ID; resolve versioned ordered geometry and stops | Validated `DirectionModel` or `DATA_INCOMPLETE`; RouteRepository; never silently reverse A |
| BusTrackingManager | Route subscriptions, fleet frame, clock estimate | Immutable qualified `TrackedBus` list; TrackingRepository and RouteManager; excludes mismatched versions/sessions |
| BusSimulationEngine | Validated fleet, settings, commands, elapsed time | Independent mutable runtime states internally, immutable publication frame externally; Move calculator, SimulationRepository; top-level error pauses fleet |
| RouteMovementCalculator | Direction cumulative distances, bus progress, time budget | New progress/position/bearing and ordered stop events; no network; invalid geometry returns explicit fault |
| ETAEngine | Qualified bus snapshot, selected stop occurrence, matching direction | Seconds and estimate timestamp or typed reason; no Firebase/Android dependency; no divide-by-zero fallback |
| NearbyStopsManager | Foreground fix with accuracy/age, local coordinate-bearing stops | Sorted proximity list and accuracy caveat; RouteRepository/location adapter; denial gives manual-search state |
| FavouriteManager | Add/remove route or stop ID | Idempotent saved state; FavouriteRepository; invalid references rejected |
| NotificationManager | Active watch, qualified ETA/delay events, settings and permission | Deduplicated local alert or in-app state; notification adapter; no background promise. Package-qualified name avoids collision with Android's class |
| SimulatorController | Dashboard lifecycle, auth and control intents | Serialized engine commands and UI state; owns executor/session coordination; cannot start without lease |

Repositories expose immutable snapshots via LiveData where appropriate and callbacks for one-shot commands. DAO and preprocessing work run on a small I/O executor; geometry and ETA calculation use background execution, with results delivered to the main thread. Firebase callbacks are copied into domain events rather than mutating engine state directly.

### 5.4 Passenger data flow

```mermaid
flowchart TD
  Intent[Route or stop selection] --> VM[Screen ViewModel]
  VM --> Static[RouteRepository]
  Static --> Room[Room seed]
  VM --> Dynamic[TrackingRepository]
  Dynamic --> Firebase[Route plus fleet listeners]
  Room --> Join[Validate version and join by IDs]
  Firebase --> Join
  Join --> Qualify[Freshness and direction filtering]
  Qualify --> ETA[ETAEngine]
  Qualify --> Markers[Map presentation state]
  ETA --> UI[Arrival rows and optional alert]
  Markers --> UI
```

### 5.5 Administrator flow

```mermaid
flowchart TD
  Entry[Hidden version tap entry] --> Auth[Sign-in and UID authorization]
  Auth --> Validate[Load and validate local data]
  Validate --> Lease{Acquire session lease?}
  Lease -->|No| Busy[Show occupied or unavailable]
  Lease -->|Yes| Initial[Publish initial frame and await acknowledgement]
  Initial --> Loop[Single simulation loop]
  Loop --> Frame[Snapshot every five seconds]
  Frame --> Cloud[Atomic fleet publication]
  Cloud --> Ack{Acknowledged?}
  Ack -->|Yes| Loop
  Ack -->|Failure or timeout| Pause[Freeze and require recovery]
  Loop -->|Dashboard exits| Pause
```

### 5.6 Ownership boundaries

| Data | Authoritative location | Consumer behavior |
|---|---|---|
| Routes, stops, directions, geometry | Versioned packaged dataset imported into Room | Read locally; identical version required for live calculations |
| Favourites | Passenger Room | No cloud sync |
| Simulation configuration | Designated simulator Room | Firebase holds effective runtime values, not editable competing configuration |
| Dynamic bus state | Firebase latest acknowledged frame | Passenger cache is read-only and disposable |
| Session and fleet status | Firebase | Combined with heartbeat to determine availability |
| Theme and alerts | SharedPreferences | Device-local |
| App locale | AppCompat/platform locale API with compatibility persistence | Do not maintain two conflicting effective locale stores |
| Authentication | Firebase Authentication | Never copy passwords into Room/preferences |
| Passenger coordinates | Memory on passenger device | Never enter repository upload contracts |

## 6. Application Navigation and Screen Specifications

### 6.1 Navigation behavior

One `MainActivity` hosts a `NavHostFragment`. Bottom navigation contains exactly **Home, Routes, Map, Saved, More**, in that logical order. Each has a preserved tab stack. Route/stop detail destinations are reusable; selection is passed through typed argument keys `routeId`, `directionId`, `busId`, `stopId`, and, when needed, `stopSequenceNo`. Resolve data at the destination, rather than passing large objects or assuming a stale parcel remains valid.

Persist selected IDs, category and map camera through SavedStateHandle. Restore only valid IDs after process death. Back closes a sheet first, then a detail, then returns through the tab's stack; at a non-Home root it selects Home, and at Home root it leaves the app. Tapping the active tab returns to its root. Opening a map from details selects the Map tab and applies explicit route/direction/bus filters without duplicating the activity. Notification links use the same validated ID arguments.

The hidden administrator entry is **More → About Application → five version taps within three seconds**. Reset the tap counter on timeout or navigation. The version comes from build metadata. Show authentication even if credentials can be restored; a restored authorized user may continue after authorization/connection validation. Admin destinations hide bottom navigation. Dashboard controls, configuration and logs use panels/sheets in the same dashboard destination so it stays the active owner; navigating away pauses it.

```mermaid
flowchart TD
  Root[Passenger root] --> Home[Home]
  Root --> Routes[Routes]
  Root --> Map[Map]
  Root --> Saved[Saved]
  Root --> More[More]
  Home --> Search[Search]
  Search --> Detail[Route or stop detail]
  Routes --> Detail
  Saved --> Detail
  Detail --> Map
  Map --> Bus[Bus detail sheet]
  More --> About[About Application]
  About -->|Five version taps| Login[Administrator authentication]
  Login --> Dashboard[Simulator dashboard]
  Dashboard -->|Exit pauses| About
```

### 6.2 Common screen-state contract

Every data screen exposes `loading`, `content`, `empty`, `error`, and independent connection/freshness flags. A loading indicator replaces only the unfinished section. Local content does not disappear while live data loads. Empty means a successful query with no result; error means the query or validation failed. Offline banners state which information remains usable. Retry reconnects or reloads the failed component without recreating the full navigation graph.

### 6.3 Passenger screens

| Screen | Layout, information and controls | Data, navigation and exceptional states |
|---|---|---|
| Home | Branding/tagline, search field, three category shortcuts, a short route list, up to three nearby stops, one arrival section, compact “configured/running” summary | Room routes and optional location; fleet status listener only until arrivals need a route. Search opens Search; category opens filtered Routes; stop opens arrivals. Hide unavailable nearby content behind an explanatory action. Live failure leaves local shortcuts intact |
| Search | Focused search field, clear action, Routes/Stops result groups and matched names | Local normalized code, English, Urdu and reviewed aliases; debounce 200 ms. Result opens details. Empty query shows prompt/recent in-memory selection; no results offers spelling/category guidance. No geocoding request |
| Routes | Title, RED/PINK/EV/all filter, simple route rows with code, category and terminals | Room; row opens Route Details. Empty filter is distinct from seed-load failure. Offline operation unchanged |
| Route Details | Code/category header, direction selector with endpoint labels, Selected Stops list, route length for selected direction, map action, running bus rows, favourite toggle | Room direction bundle and one route listener. Direction change replaces stops/geometry, recomputes rows; selection passed to Map. Missing geometry disables map/ETA but preserves known description. No buses shows fleet-state explanation |
| Map | Map fills content area; top route filter; stops and buses; optional passenger dot; recenter control; attribution; collapsible selected bus sheet | Selected route listeners, geometry and optional fix. Initial default is all seven routes with restrained stop detail at useful zoom. Tapping a bus selects by `busId`; stop opens Stop Details. Style failure shows Retry and a list alternative. Never obscure attribution |
| Bus Details | Bus ID, route/category, direction/end terminal, movement status, speed, current/next stop, selected-stop ETA, update age and permanent Simulated label | Actual snapshot joined with Room names. Choose eligible stop, view on map, or watch arrival. Unknown stops say “Unavailable,” not invented names. Stale/paused replaces numeric ETA; historical coordinates may remain grey |
| Nearby Stops | Permission explanation or fix status; distance-ranked list; refresh and manual search | Local haversine proximity, not walking directions. Show accuracy caveat with coarse fix. No fix offers retry/location settings; no stops within 2 km offers all-stop search |
| Stop Details / Arrival Board | Stop name and optional map position, serving route/direction selector, favourite control, independently sorted bus rows, watch action | Room memberships plus relevant route listeners. Repeated occurrence requires explicit sequence context. No eligible bus says “No simulated bus approaching this stop.” Missing coordinates preserves name and route memberships but disables proximity |
| Saved | Two sections: Routes and Stops, bookmark removal and simple empty illustrations/icons | Room favourites; rows open details. Empty message offers Routes/Search. Undo removal is a local compensating action; storage failure restores state |
| More | Exactly five category rows described below | No administrator row, profiles, accounts, subscriptions, payments or “Report a Problem” |

### 6.4 More: exact content

| Category | Content and behavior |
|---|---|
| Preferences | Language: System default, English, Urdu. Theme: System default, Light, Dark. Apply immediately and preserve current IDs/scroll state where possible; an active simulator pauses across recreation |
| Notifications | Arrival toggle, Delay toggle, OS permission/channel status, explanation that monitoring occurs only while Ravaan is open. Request permission in response to enable action; settings link if blocked |
| Location & Privacy | Permission status, optional local-only usage explanation, Android app-settings link, and privacy text covering cloud bus data and map-provider network requests |
| Help & Support | FAQs, How to Use Ravaan, Bus Tracking Explanation, Understanding ETA; local content available offline |
| About Application | Description, dynamic version, tagline, technology/data-source information, attribution and simulation disclosure; hidden version tap counter |

### 6.5 Administrator screens and controls

| Screen/panel | Layout and behavior | Failure/confirmation |
|---|---|---|
| Authentication | Email/password, password visibility, Sign in, Back; no registration. Loading disables duplicate submission | Generic sign-in error; network retry; authorized-account check after authentication. Disallowed UID signs out and shows access denied |
| Dashboard | Session state, connection/heartbeat, configured/running counts, Start/Pause/Resume/Stop/Reset, route summary and last publish result | Start disabled until data/auth/connectivity ready. Stop, Reset and exit while running show consequences. OS backgrounding never waits for a dialog |
| Fleet overview | Route/category filter, one row per configured bus, enabled/paused state, direction, status, position progress and publication age | Counts distinguish configuration from currently qualified buses; unresolved bus opens diagnostics rather than crashing list |
| Individual bus controls | Bus identity; pause/resume, enable/disable, speed override, inject/cancel artificial delay, reset to assigned initial position | Invalid values show field errors. Disabling freezes and marks unavailable; reset requires paused fleet and creates a new session for the fleet |
| Simulation configuration | Default speed/min/max, optional route overrides, dwell, turnaround, traffic multiplier, delay settings, defaults action | Save validates whole configuration transactionally. Values affecting motion take effect at next tick; active timers retain their original duration. Fleet topology/timing-profile edits require stopped state |
| Simulation logs | Bounded timestamped event list, severity filter, session/bus filter, clear | Local memory ring of 500 events; no passwords, tokens or passenger locations. No continuous per-tick logging |

Confirmations state the result: Stop clears the live fleet; Reset returns buses to configured offsets under a new session; leaving pauses movement and removes active monitoring. Cancel preserves current state. App termination relies on remote freshness expiry rather than a dialog or guaranteed callback.

## 7. Route and Stop Data Architecture

### 7.1 Canonical registry

`routeId` and `routeCode` use exactly these strings. Categories are explicit enum values.

| routeId | serviceType | directionId values | Initial bus IDs |
|---|---|---|---|
| R8 | RED | R8_A, R8_B | SIM-R8-01, SIM-R8-02, SIM-R8-03, SIM-R8-04 |
| R12 | RED | R12_A, R12_B | SIM-R12-01, SIM-R12-02, SIM-R12-03, SIM-R12-04 |
| R13 | RED | R13_A, R13_B | SIM-R13-01, SIM-R13-02, SIM-R13-03, SIM-R13-04 |
| R9 | PINK | R9_A, R9_B | SIM-R9-01, SIM-R9-02, SIM-R9-03, SIM-R9-04 |
| R10 | PINK | R10_A, R10_B | SIM-R10-01, SIM-R10-02, SIM-R10-03, SIM-R10-04 |
| EV-01 | EV | EV-01_A, EV-01_B | SIM-EV-01-01, SIM-EV-01-02, SIM-EV-01-03, SIM-EV-01-04 |
| EV-03 | EV | EV-03_A, EV-03_B | SIM-EV-03-01, SIM-EV-03-02, SIM-EV-03-03, SIM-EV-03-04 |

For each row, buses 01/02 initially use A; 03/04 use B. Seed configuration contains 28 entries, not an engine constant.

### 7.2 Evidence and unresolved geography

The SMTA route page supports the project's seven codes/categories. It identifies R8 as Tower–Yousuf Goth, R9 as Gulshan-e-Hadeed–Tower, R10 as Numaish–Ibrahim Hyderi, R13 as Hawksbay–Tower, EV1 as Malir Cantt–Dolmen Mall Clifton and EV3 as Malir Cantt–Numaish. Its R12 index says Naddi Kinara–Lucky Star, while its directory describes Memon Goth–Sadar Lucky Star. These descriptions are source leads, not approved direction geometry. [S20]

Do not choose one R12 origin silently. Record the conflict, obtain a current route-specific authoritative clarification and retain source/date/reviewer. The published map includes a third-party-data caveat. This design consequently does not assert that a web listing proves every stop or current operational condition.

| Dataset item | Required deliverable | Status at design handoff |
|---|---|---|
| Seven identities/categories | Registry above | Fixed and checked against available source |
| Selected key stops | Target 11 physical stops per route, acceptable 10–12 after review | Collection pending; no invented seed records |
| A and B membership/order | Independent ordered occurrence lists | Verification pending; counts need not match |
| Stop coordinates/platform identity | Reviewed coordinates with provenance | Collection pending |
| Geometry and terminal joins | Fourteen independently reviewed direction polylines | Collection pending |
| Urdu stop names/search aliases | Reviewed translations/transliterations | Review pending |

The 10–12 target applies to a route's selected physical-stop set, not an enforced identical count for each direction. A stop on opposite sides of a divided road should normally have separate physical-stop IDs; reuse an ID only for a genuinely shared location. Do not manufacture extra stops solely to meet a target. If reliable information supports fewer, record the exception and obtain project-owner data acceptance before the final demonstration.

### 7.3 Collection and verification procedure

1. Capture route-specific official evidence and date. Separate service claims from geographic observations and project approximations.
2. Select useful terminals/interchanges and representative intermediate stops. Maintain a worksheet with route, direction, sequence, source label, English/Urdu name and uncertainty notes.
3. Locate each stop/platform in OSM or by reviewed geographic inspection. Record OSM object/source URL, acquisition date and reviewer. A geocoder match to a neighborhood is not verification of a bus stop.
4. If Nominatim is deliberately used for a small development-time lookup task, follow its policy: maximum one request/second, identifying User-Agent, cached results, one machine/thread for permissible one-time batches; no autocomplete, systematic harvesting or repeated production lookup. Longer/recurring scripts face stricter limits. The MVP contains no runtime Nominatim integration. [S14]
5. Independently record both direction orders and terminal connections. Inspect crossings, road sides, duplicate names and whether a point lies on the intended corridor.
6. Draw a simple polyline using stop anchors and intermediate road waypoints. Add two or three waypoints where useful; add more if necessary to avoid obvious jumps across blocks. No GIS pipeline or paid routing is required.
7. Review all fourteen paths on the basemap, sign off the source worksheet and package data. Label geometry as approximate in the app.

### 7.4 Geometry contract

Each direction has ordered vertices `P[0..n-1]`, segment lengths in meters and cumulative distance `C[0]=0`, `C[i+1]=C[i]+distance(P[i],P[i+1])`. Selected stop occurrences anchor to a specific vertex index. This disambiguates loops and repeated visits without nearest-point guessing.

Use haversine distance for segment preprocessing. Interpolation along short local segments is a latitude/longitude interpolation proportional to segment distance; for long segments, subdivide before import. This is approximate route geometry, not road routing. Route rendering, movement and ETA use this exact same vertex list/version.

Stop-platform coordinates and simulation anchor coordinates may differ slightly. Record and review that difference; a proposed >30 m deviation fails automated validation pending manual explanation. First/last geometry vertices are shared canonical terminal-turnaround anchors: end(A)=start(B), end(B)=start(A) exactly in the packaged coordinate representation. If the two road approaches differ, include connecting waypoints in the independently authored directions so the bus reaches that anchor. Reject an unconnected terminal pair; never conceal a jump through animation.

Room/Firebase use named `latitude` and `longitude`; GeoJSON uses `[longitude, latitude]`. Sequence numbers are zero-based integers. Every direction has ≥2 nonduplicate vertices, strictly positive segment distances, ordered stop anchors, nonzero total distance and both terminal occurrences.

### 7.5 Versioning and updates

Package a declarative JSON dataset in app assets with `routeDataVersion`, source records and review notes. Import transactionally on first launch. Database schema version and route data version are separate. MVP updates arrive with an application/data-package release; no remote data editor is required.

Retain stable IDs when names change. Data import validates references before replacing static rows; removed favourites are reported and removed transactionally, not left dangling. Do not delete/recreate the whole database. A simulator may start only with a fully valid package. Passengers with a different `routeDataVersion` show “Route data update required” and suppress map movement/ETA for the incompatible frame. Do not join old geometry with new bus segment numbers.

## 8. Multi-Bus Simulation System

### 8.1 Independent runtime state and initialization

Keep a map of `busId → BusRuntimeState` owned exclusively by one executor. Every bus has its own direction, segment index, segment progress, cumulative distance, current/next stop occurrence, speed, bearing, movement status, dwell/layover/delay countdowns, paused/enabled flags, trip counter and random-generator state. Route geometry may be shared read-only.

For each direction, initial offsets are 15% and 60% of its total length. Buses 01/03 use 15%; 02/04 use 60%. If an offset coincides with a stop within 1 m, start in that stop's appropriate dwell state. Otherwise mark all earlier stop occurrences visited and the first later occurrence next. Record initialization seed/settings so resets reproduce the same positions and optional artificial delay sequence.

`tripSequence` starts at zero per bus per session and increments on direction switch. `nextStopSequenceNo` is a cursor that only advances, so a stop cannot retrigger on the next tick. `currentStopId/currentStopSequenceNo` exist only while at a stop/terminal; omit them while moving. A passed stop is never represented as the current stop.

### 8.2 Proposed demonstration defaults

All values below are simulation parameters, not KPBS operating statistics.

| Parameter | Default | Permitted initial range/behavior |
|---|---:|---|
| Base cruise speed | 30 km/h | 5–60 km/h; validate min ≤ default ≤ max |
| Speed override precedence | Bus → route → default | Clear override restores inherited value |
| Traffic multiplier | 1.0 | 0.25–1.0; independent of temporary full-stop delay |
| Selected-stop dwell | 15 s | 0–120 s; nullable per-stop override takes precedence |
| Terminal layover | 45 s | 5–300 s; replaces ordinary terminal stop dwell |
| Artificial delay | Off | Manual 5–120 s or deterministic optional random events |
| Random-delay policy | 5% at nonterminal departure when enabled | 0–20%; one 5–30 s event; seeded per bus, no repeated tick probability |
| Internal tick | 1,000 ms | Advanced stopped-only setting: 500–2,000 ms |
| Publish interval | 5,000 ms | Advanced stopped-only setting: 3,000–10,000 ms |
| Freshness threshold | 15,000 ms | Three publish intervals; protocol hard maximum 30,000 ms |
| Writer lease | 20,000 ms | Fixed protocol bound; renewed at ≤5 s intervals |

Fleet `runningBusCount` means enabled, not individually paused, healthy buses participating in a RUNNING simulation, including ordinary stops/delays/terminal layover. `movingBusCount` is the subset with positive speed. Paused or STOPPED fleet has running count zero. `configuredBusCount` includes disabled entries. Counts include `pausedBusCount`, `disabledBusCount`, `unavailableBusCount`; healthy participation and these excluded categories are disjoint.

### 8.3 Movement algorithm

Use actual monotonic elapsed time (`SystemClock.elapsedRealtime`) rather than assuming each tick fires exactly on time. Schedule one fixed-delay loop; do not enqueue overlapping fixed-rate catch-up runs. If elapsed time exceeds 5 seconds, freeze and enter PAUSED with a scheduler-gap reason; do not jump ahead by the entire suspension period.

For each enabled, healthy, unpaused bus:

1. Consume any active delay/dwell/layover countdown from the tick's time budget. At most one timed movement state is active. An artificial delay requested during dwell is queued for departure, not counted concurrently.
2. Resolve effective cruise speed as `clamp(override, min, max) × trafficMultiplier`. Convert km/h to m/s by dividing by 3.6. `speedKmh` is zero during timed stops; `cruiseSpeedKmh` remains positive for subsequent ETA travel.
3. Find distance to the next stop anchor or terminal. Limit distance advancement to that event. Cross any intermediate geometry vertices using cumulative-distance search; do not treat a waypoint as a stop.
4. Move only to the event or to the distance reachable within the time budget. Compute segment/progress, coordinates and bearing from geometry. Exact vertex positions normalize to the following segment at progress zero, except the final endpoint which uses the last segment at progress one.
5. At a nonterminal stop, set STOPPED_AT_STOP, current occurrence and its dwell countdown; advance the next-stop cursor. Consume any remaining tick time through the new state, then continue.
6. At final terminal, enter TERMINAL_DWELL once. Use layover only, without adding another ordinary dwell. On expiry switch direction at the same anchor, reset the stop cursor, increment tripSequence and mark the new direction's starting terminal already serviced.
7. Continue consuming remaining time, with a finite event-iteration guard. A guard breach or invalid distance freezes that bus and records a fault; unrelated buses continue.

This event-boundary algorithm handles a tick that spans multiple short segments or zero-duration dwells without skipping stops, negative timers or overshoot. Position interpolation never connects stop centers directly when intermediate route geometry exists. Bearing is normalized to [0,360), retains the last valid value when stopped and is derived from the current nonzero segment.

### 8.4 Movement state machine

```mermaid
stateDiagram-v2
  state "MOVING or SLOW" as TRAVELLING
  [*] --> TRAVELLING: valid initial position
  TRAVELLING --> STOPPED_AT_STOP: selected stop reached
  STOPPED_AT_STOP --> TRAVELLING: dwell ends and speed resolves
  TRAVELLING --> DELAYED: artificial delay begins
  STOPPED_AT_STOP --> DELAYED: queued departure delay
  DELAYED --> TRAVELLING: delay ends and speed resolves
  TRAVELLING --> TERMINAL_DWELL: final anchor reached
  TERMINAL_DWELL --> TRAVELLING: layover ends and direction switches
```

The TRAVELLING grouping resolves to MOVING when the traffic multiplier is one and SLOW when it is below one. Traffic-setting changes may switch those two statuses during travel. If traffic remains reduced after turnaround, departure resolves to SLOW. Pausing/disabling is an orthogonal availability flag, freezing the current movement state/timers. STALE/UNAVAILABLE are client-derived tracking states and are never ordinary movement values.

### 8.5 Terminal turnaround

```mermaid
flowchart TD
  Reach[Reach final stop anchor] --> Dwell[TERMINAL_DWELL with zero speed]
  Dwell --> Timer{Layover expired?}
  Timer -->|No| Dwell
  Timer -->|Yes| Join{Opposite geometry shares anchor?}
  Join -->|No| Fault[Freeze bus and report data fault]
  Join -->|Yes| Switch[Switch direction and increment tripSequence]
  Switch --> Reset[Reset progress and mark origin serviced]
  Reset --> Depart[Depart at effective cruise speed]
```

Do not show the bus as approaching the return direction before Switch. At the terminal itself its detail may say “At terminal,” but future-stop arrival boards exclude terminal dwell. When the new trip departs, its origin is already passed for arrival-board purposes; no second dwell occurs at the same terminal anchor.

### 8.6 Scheduler, publication and lifecycle

The dashboard owns a SimulatorController with one ScheduledExecutorService. Commands are queued to the same executor. Room loads finish before engine start; Firebase writes remain asynchronous. Each publish takes an immutable copy of the entire current frame. At most one publication is in flight; subsequent routine frames replace a pending latest snapshot rather than queueing history.

The approximately one-second engine loop accumulates publish time; at five seconds it requests one grouped write. State-changing controls request an immediate frame once the current write completes. A write not acknowledged within 10 seconds freezes the engine. Local write callbacks/snapshots do not establish remote success; use completion acknowledgement. [S04]

The same executor performs lease-renewal bookkeeping every five seconds even if an advanced publish interval is longer. While PAUSED on the visible dashboard, it continues heartbeat/lease maintenance but advances no bus timer. After dashboard exit no periodic task remains. The default five-second publish cadence avoids a separate maintenance task; the interval accumulator handles advanced settings. [S23]

```mermaid
sequenceDiagram
  participant UI as Dashboard
  participant Tick as Single executor
  participant State as Independent bus states
  participant DB as Firebase
  UI->>Tick: Start after validation and lease
  loop Each approximately one-second tick
    Tick->>State: Advance every eligible bus with elapsed time
    State-->>Tick: Positions, timers and events
    opt Five-second publish boundary
      Tick->>DB: Immutable multi-path frame
      DB-->>Tick: Commit success or failure
    end
  end
  UI->>Tick: Pause or dashboard exit
  Tick->>State: Freeze movement and timers
  Tick->>DB: Publish PAUSED if connected
```

| Action | Local behavior | Remote/session behavior |
|---|---|---|
| Start from STOPPED | Validate, initialize configured offsets and timers | New session; acquire lease; initial RUNNING frame must be acknowledged before ticking |
| Pause on dashboard | Freeze all time budgets, zero displayed speeds | Immediate PAUSED frame; while dashboard remains visible retain lease and heartbeat |
| Resume while lease held | Keep positions/timers, reset monotonic tick origin | Acknowledge RUNNING frame; continue same session |
| Dashboard exit/background/screen-off | Freeze immediately, shut down scheduler and detach dashboard listeners; clear keep-screen-on | Best-effort PAUSED frame and lease release; no work depends on acknowledgement after process loss |
| Return to dashboard | Show paused in-memory snapshot if process survived | Acquire new session when lease was released; explicit Resume republishes frozen snapshot under new session before movement |
| Network loss | Freeze; stop enqueueing writes; purge pending writes; show reconnect required | No fabricated heartbeat; retain remote state only as historical until expiry; recovery requires fresh connection and session |
| Stop | End runtime and clear transient watch state | Publish STOPPED, zero running count and remove all route bus nodes atomically, then release lease |
| Reset | Allowed only paused/stopped; reinitialize deterministic positions | New session; remain PAUSED until explicit Resume |
| Process death/relaunch | Never reconstruct old runtime timers as current | Start in stopped/unavailable UI; fresh Start creates new session and initial distribution |

Individual Pause freezes that bus's timers/progress while others continue. Resume restores its effective movement speed at the next tick. Disable also freezes its state and persists `enabled=false`; re-enable resumes the retained state without catching up elapsed time. A bus that was disabled at session start has a preinitialized state at its configured fraction. A faulted bus cannot resume until validated/reset. Fleet Reset and single-bus Reset both require a paused fleet, release its old lease and acquire a new session; single-bus Reset preserves every other bus's frozen state while changing the session/frame identifiers for the full fleet.

`FLAG_KEEP_SCREEN_ON` applies only while dashboard is visible. Rotation/theme/language recreation conservatively pauses; configuration changes do not auto-resume. Retaining a ViewModel may preserve paused values, but never keeps a hidden scheduler active. No foreground service, background location, wake lock, WorkManager simulator or alarm-based restart is introduced.

```mermaid
stateDiagram-v2
  [*] --> STOPPED
  STOPPED --> STARTING: Start and validate
  STARTING --> RUNNING: lease and initial frame acknowledged
  STARTING --> STOPPED: failure
  RUNNING --> PAUSED: pause, exit, network loss or scheduler gap
  PAUSED --> RUNNING: explicit resume and acknowledged frame
  RUNNING --> STOPPED: Stop
  PAUSED --> STOPPED: Stop
  PAUSED --> PAUSED: Reset under new session
  RUNNING --> LOST: process death
  PAUSED --> LOST: process death
  LOST --> STOPPED: relaunch requires fresh start
```

STARTING/LOST are local controller states. The published fleet enum remains only RUNNING, PAUSED, STOPPED.

### 8.7 One writer, sessions and reconnect safety

Use a short private Firebase lease to prevent accidental simultaneous simulator instances. This is necessary even with one designated device because two emulators or restored sessions can be opened. It is a coordination mechanism, not a replacement for UID authorization.

At `KarachiBusTracker/control/lease`, an allowlisted admin uses a transaction to acquire `{ownerUid, sessionId, renewedAt, released}`. A live lease lasts 20 seconds from server-stamped `renewedAt`. A new session may acquire only when absent, released or expired. An existing holder may renew only the same session/owner. Renew before periodic publication; fail closed if renewal fails. Transaction handlers are side-effect free. Session IDs are fresh UUIDs and are not passwords.

Every bus and fleet write must match the currently committed unexpired lease. Starting a session is deliberately two-stage: acquire/acknowledge lease first, then atomically publish all buses and fleet metadata. Do not depend on a cross-path rule seeing a proposed lease through the old `root` snapshot. Old-session writes fail once the new lease commits.

Disk persistence is disabled for this dynamic RTDB client. That does not eliminate its in-memory write queue. On loss of connectivity, freeze, cancel pending publication intents, call `purgeOutstandingWrites` on the dedicated database client, and require explicit recovery. Include `generatedAt` (estimated server time at calculation) as well as server `updatedAt`, so an old queued position cannot become “fresh” merely because it is committed later. The purge affects outstanding writes/transactions on that database instance, so this app must not share it with unrelated mutation workloads. [S05, S24]

Reconnect never resumes an old session automatically. Dispose pending callbacks by controller generation ID, validate connection/time, acquire a fresh lease and publish a new full frame. If an old lease has not expired, show the short occupancy wait rather than forcibly stealing it. Clean exit releases only its own session after publishing PAUSED/STOPPED. The MVP uses heartbeat expiry rather than a global onDisconnect status write, which could otherwise affect a newer session. This avoids an additional public presence tree.

## 9. ETA and Bus Tracking

### 9.1 Tracking qualification

For any numeric ETA, all of the following must hold:

- Firebase connection is active and a trustworthy recent server-time estimate is available.
- Fleet state is RUNNING; fleet heartbeat and frame generation age are below its validated freshness threshold.
- Bus sessionId and routeDataVersion match fleet/local data; frame sequence matches the current qualified fleet frame.
- Bus is enabled, healthy and not individually paused; its generatedAt and updatedAt ages are below threshold.
- IDs, direction, geometry segment/progress and coordinate consistency pass validation.
- Bus is on the selected direction and the chosen stop occurrence has not been serviced.

On a session change, clear old qualified buses immediately. Separate route and fleet callbacks can arrive in either order even when a write is atomic. Buffer candidate frames by `(sessionId, frameSequence)` and expose only matching pairs. Keep the previous matched pair until a new pair is complete, provided it remains fresh. A control/status transition to PAUSED/STOPPED suppresses ETA immediately.

Estimate server time using `/.info/serverTimeOffset`, then advance a local anchor with monotonic time. The offset is an estimate affected by network latency; it is not a clock precision guarantee. Resample on reconnect; reject timestamps more than 2 seconds in the future and clamp only small negative ages to zero. If time synchronization is unavailable or clearly inconsistent, show “Checking update time,” not a live estimate. Run a foreground one-second freshness check even when no Firebase events arrive. [S05]

### 9.2 Remaining route distance

For segment index `i`, progress `p ∈ [0,1]`, cumulative distances `C`, and target anchor index `k`:

`s_bus = C[i] + p × (C[i+1] − C[i])`  
`s_target = C[k]`  
`remainingMeters = s_target − s_bus`.

A negative value beyond a 1 m numerical tolerance means passed. The next-stop cursor decides ambiguous equal-distance/repeated-stop cases. Do not take the absolute value of negative distance. For a target that is the current dwelling occurrence, return “At stop.” After departure its visit is passed even if the coordinates remain within rounding tolerance. Filter a shared physical stop by the selected direction/sequence, not by stop ID alone.

### 9.3 ETA formula and inputs

For an eligible future stop:

`ETA_seconds = remainingMeters / (cruiseSpeedKmh / 3.6) + currentWaitRemaining + intermediateDwells`.

`currentWaitRemaining` is remaining STOPPED_AT_STOP dwell or DELAYED time for the current state; it is zero for MOVING/SLOW. `intermediateDwells` sums unvisited selected stops strictly before the target. Each uses its RouteStop `dwellOverrideSeconds` or the bus snapshot's effective `stopDwellSeconds`. Exclude target dwell, terminal layover after target and already completed stops. A delayed bus has actual `speedKmh=0` but uses positive `cruiseSpeedKmh` for travel after the delay. A truly absent/nonpositive cruise speed yields unavailable, never infinity or a made-up minimum.

Traffic reduction is already included in cruiseSpeedKmh; do not apply it a second time. Include the one active announced artificial delay. Unknown future random delays are not forecast; explain that estimates may change. MVP estimates assume current effective cruise speed/dwell settings continue until the target. Configuration values needed for ETA are published with each bus, rather than read from inaccessible admin Room.

ETAs are snapshot estimates, recomputed when a matched frame arrives. Display “about N min” with `ceil(seconds/60)` for ≥60 s, “Less than 1 min” below it, and “At stop” at arrival. Show update age. Do not independently advance bus physics on passengers or extrapolate through unobserved stops. A short presentation animation between two received positions is permitted (§11), but never affects ETA calculations.

**Worked synthetic example.** A bus has 2,400 m remaining, effective cruise speed 24 km/h, 10 s remaining current dwell and two intermediate 15 s dwells. Travel is 360 s; ETA is 400 s, displayed as about 7 min. At 30 km/h with a 30 s active delay and the same intermediate dwells, ETA is 288+30+30=348 s, about 6 min. These are arithmetic fixtures, not route facts.

### 9.4 Arrival-board ordering and unavailable states

Calculate each bus independently, group by route/direction where useful, sort numeric seconds ascending and use busId as deterministic tie-breaker. Show up to three upcoming buses initially with an expand action. A bus that turns around becomes eligible only after publishing its new direction/trip. No ETA for a full future round trip is included.

| Condition | Board/detail treatment |
|---|---|
| Current target occurrence dwelling | “At stop” before future arrivals |
| Different direction or passed visit | Exclude from approaching list; details explain “Not approaching this stop” |
| Terminal dwell | “Turning around”; no return-direction ETA |
| Global/individual pause | “Simulation paused” / “Bus paused”; no numeric ETA |
| STOPPED | “Simulator stopped”; no live buses |
| Old timestamps or stale heartbeat | “Updates unavailable — last seen …”; grey historical marker only |
| Disconnected client | “Offline — live arrivals unavailable” immediately |
| Mismatched data version or incomplete geometry | “Route data unavailable/update required” |
| No qualifying buses after successful query | “No simulated bus approaching this stop” |

```mermaid
flowchart TD
  Input[Bus frame and selected stop occurrence] --> Fresh{Session, version and freshness valid?}
  Fresh -->|No| Unavailable[Return unavailable reason]
  Fresh -->|Yes| Direction{Correct direction and unpassed visit?}
  Direction -->|No| Exclude[Exclude from approaching list]
  Direction -->|Yes| At{Dwelling at target?}
  At -->|Yes| Arrived[Return At stop]
  At -->|No| Distance[Compute remaining polyline distance]
  Distance --> Speed{Positive cruise speed?}
  Speed -->|No| Unavailable
  Speed -->|Yes| Sum[Add active wait and intermediate dwells]
  Sum --> Sort[Sort independent estimates]
```

## 10. Database Design

### 10.1 Room conventions

Database: `ravaan.db`. IDs are TEXT; enums store validated strings; epoch times are INTEGER milliseconds; durations are INTEGER seconds except runtime countdowns which are milliseconds; coordinates/distances use REAL. Boolean values use Room's integer representation. Fields are NOT NULL unless marked `?`. Java conversion/seed validation enforce enum/range constraints that annotations alone cannot express.

### 10.2 Static entities

| Entity | Fields and keys | Relationships and indexes |
|---|---|---|
| ServiceCategory | `serviceType TEXT PK`; `nameEn TEXT`; `nameUr TEXT`; `colorToken TEXT` | Exactly RED/PINK/EV. Token resolves to theme resource, avoiding one unsuitable hex for both themes |
| Route | `routeId TEXT PK`; `routeCode TEXT UNIQUE`; `serviceType TEXT`; `nameEn TEXT`; `nameUr TEXT?`; `routeStatus TEXT`; `sourceRef TEXT?` | FK serviceType→ServiceCategory; index serviceType. routeStatus READY/PROVISIONAL/DISABLED describes dataset availability, not official service operations |
| Stop | `stopId TEXT PK`; `nameEn TEXT`; `nameUr TEXT?`; `latitude REAL?`; `longitude REAL?`; `coordinateSource TEXT?`; `sourceRef TEXT?`; `verificationStatus TEXT`; `verifiedAt INTEGER?` | Coordinates both present or both absent; verificationStatus UNVERIFIED/REVIEWED. A missing coordinate prevents geometry certification, not text display |
| RouteDirection | `directionId TEXT PK`; `routeId TEXT`; `directionCode TEXT`; `startStopId TEXT`; `endStopId TEXT`; `totalDistanceMeters REAL` | FK routeId→Route; stop FKs→Stop; UNIQUE(routeId,directionCode); indexes on all FKs. directionCode A/B only |
| RoutePoint | `directionId TEXT`; `pointSequence INTEGER`; `latitude REAL`; `longitude REAL`; `pointType TEXT`; `cumulativeMeters REAL` | Composite PK(directionId,pointSequence), FK directionId→RouteDirection; pointType STOP_ANCHOR/WAYPOINT/TERMINAL_ANCHOR |
| RouteStop | `directionId TEXT`; `sequenceNo INTEGER`; `stopId TEXT`; `anchorPointSequence INTEGER`; `isKeyStop BOOLEAN`; `dwellOverrideSeconds INTEGER?` | Composite PK(directionId,sequenceNo); FK stopId→Stop; composite FK(directionId,anchorPointSequence)→RoutePoint. Index stopId and (directionId,anchorPointSequence). Repeated stopId allowed at different occurrences |
| StopAlias | `stopId TEXT`; `normalizedAlias TEXT` | Composite PK; FK stopId→Stop; index normalizedAlias for reviewed English/Urdu/transliterated search |
| DataSetMeta | `singletonId INTEGER PK=1`; `routeDataVersion TEXT`; `importedAt INTEGER`; `sourceNotes TEXT` | One transaction commit marker for complete static import |

Origin/destination display strings derive from the selected direction's terminal Stop records, preventing conflicting route-level copies. Distance derives from the selected direction, not a single misleading round-trip value. RouteStop/RoutePoint do not repeat routeId because directionId already determines it.

### 10.3 Personal and simulator entities

| Entity | Fields and constraints |
|---|---|
| FavouriteRoute | `routeId TEXT PK/FK→Route`, `createdAt INTEGER` |
| FavouriteStop | `stopId TEXT PK/FK→Stop`, `createdAt INTEGER` |
| FleetBusConfig | `busId TEXT PK`, `routeId TEXT FK→Route`, `initialDirectionId TEXT FK→RouteDirection`, `initialFraction REAL`, `enabled BOOLEAN`, `speedOverrideKmh REAL?`; indexes routeId and initialDirectionId |
| RouteSimulationConfig | `routeId TEXT PK/FK→Route`, `speedOverrideKmh REAL?` |
| SimulationSettings | `singletonId INTEGER PK=1`, `defaultSpeedKmh REAL`, `minSpeedKmh REAL`, `maxSpeedKmh REAL`, `stopDwellSeconds INTEGER`, `terminalDwellSeconds INTEGER`, `trafficMultiplier REAL`, `randomDelayEnabled BOOLEAN`, `delayProbability REAL`, `delayMinSeconds INTEGER`, `delayMaxSeconds INTEGER`, `randomSeed INTEGER`, `tickIntervalMs INTEGER`, `publishIntervalMs INTEGER`, `configVersion INTEGER` |

Two favourite tables are deliberately selected over a polymorphic `referenceId`, so SQLite can enforce real foreign keys. Present a combined Favourite view model in Saved. FleetBusConfig validates that initialDirectionId belongs to routeId in the import/settings transaction. Bus runtime timers and individual pause flags are memory-only; enabled/speed preferences persist. No passenger-side control UI edits these tables.

Restrict static parent deletion by default. Dataset replacement explicitly handles removed references within a transaction: remove obsolete favourites and mappings, replace children in valid order, preserve surviving IDs. Never use destructive migration for normal upgrades. Export Room schema and test migrations that retain favourites/settings. [S01, S02]

### 10.4 DAOs and operations

| DAO | Required operations |
|---|---|
| RouteDao | Observe routes by category; resolve route/direction; transactional ordered direction bundle; search code/name |
| StopDao | Search names/aliases; fetch valid coordinates; memberships for stopId ordered by route/direction/sequence |
| FavouriteDao | Observe route/stop favourites with joins; idempotent add; remove; exists |
| SimulationConfigDao | Read immutable complete config; transactional save; increment configVersion; validate bus assignments |
| DataImportDao | Transactional seed import/version update with prevalidated dataset; retain user tables |

Small MVP search may use bound `LIKE` parameters with escaped wildcard characters and normalized in-memory matching for Urdu/aliases; no full-text service is necessary. No main-thread DAO access. Use LiveData observable queries for screen lists and executor-backed one-shot reads for engine initialization.

### 10.5 Room ER diagram

```mermaid
erDiagram
  ServiceCategory ||--o{ Route : categorizes
  Route ||--|{ RouteDirection : defines
  RouteDirection ||--|{ RoutePoint : contains
  RoutePoint ||--o{ RouteStop : anchors
  Stop ||--o{ RouteStop : occurs
  Stop ||--o{ StopAlias : names
  Route ||--o| FavouriteRoute : saved
  Stop ||--o| FavouriteStop : saved
  Route ||--o{ FleetBusConfig : assigns
  RouteDirection ||--o{ FleetBusConfig : initializes
  Route ||--o| RouteSimulationConfig : overrides
```

SimulationSettings and DataSetMeta are independent singleton tables. RouteDirection terminal stop foreign keys are additional references to Stop; they do not mean both directions have identical membership.

### 10.6 Firebase paths

All paths below are relative to `KarachiBusTracker`.

| Path | Contents | Public visibility |
|---|---|---|
| `liveLocations/{routeId}/{busId}` | Latest bus frame, one record per configured bus while session active | Read at a known route subtree only |
| `simulatorStatus/fleet` | Shared session and aggregate status | Public read |
| `control/lease` | ownerUid, sessionId, renewedAt, released | Allowlisted administrators only |
| `adminUids/{uid}` | Boolean allowlist entry | Signed-in user may read own entry; no client writes |

```mermaid
flowchart TD
  Root[KarachiBusTracker] --> Live[liveLocations]
  Root --> Status[simulatorStatus]
  Root --> Control[control]
  Root --> Admins[adminUids]
  Live --> Route[routeId]
  Route --> Bus[busId record]
  Status --> Fleet[fleet record]
  Control --> Lease[lease record]
  Admins --> UID[uid allowlist flag]
  Lease -. authorizes session .-> Bus
  Fleet -. identifies current frame .-> Bus
```

No public read permission is placed on the root or `liveLocations` parent. “All routes” subscribes separately to the seven known route paths. No passenger names, identifiers, positions, favourites or logs appear in Firebase.

### 10.7 Bus record field contract

This table is the complete MVP wire schema; optional fields are omitted rather than sent as JSON null, because null deletes RTDB children.

| Field | Type/unit | Semantics |
|---|---|---|
| busId, routeId | string | Must match path keys and configured identity pattern |
| serviceType | enum string | Explicit RED/PINK/EV, must match route registry |
| directionId | string | Canonical route_A or route_B |
| latitude, longitude | number/degrees | Geometry-interpolated position; legal coordinate bounds |
| speedKmh | number | Actual speed; zero for timed stops or paused/disabled/faulted bus |
| cruiseSpeedKmh | number | Positive effective post-wait travel speed, including traffic multiplier |
| bearingDegrees | number | 0 ≤ bearing <360 |
| status | enum | MOVING, SLOW, DELAYED, STOPPED_AT_STOP, TERMINAL_DWELL |
| source | constant string | SIMULATED |
| currentStopId?, currentStopSequenceNo? | string, integer | Present together only at selected stop/terminal |
| nextStopId?, nextStopSequenceNo? | string, integer | Present together when another stop remains in current direction |
| segmentIndex | integer | 0..vertexCount−2 |
| segmentProgress | number | 0..1; endpoint normalization specified in §8 |
| distanceAlongMeters | number | Redundant consistency check against segment/progress |
| dwellRemainingMs | integer | Remaining ordinary dwell, else zero |
| terminalRemainingMs | integer | Remaining layover, else zero |
| delayRemainingMs | integer | Active artificial delay, else zero |
| stopDwellSeconds, terminalDwellSeconds | integer | Effective defaults used for this frame |
| enabled, paused | boolean | Availability flags separate from movement status |
| faultCode? | enum string | DATA_INVALID or ENGINE_ERROR; omit if healthy |
| sessionId, routeDataVersion | string | Fleet-session and static-data join identifiers |
| tripSequence, frameSequence, configVersion | nonnegative integer | Trip identity, common publication sequence, settings revision |
| generatedAt | integer/epoch ms | Snapshot-generation time estimated against server clock |
| updatedAt | integer/epoch ms | Firebase server timestamp resolved at commit |

Firebase values are serialized from explicit DTOs, not Room entities. A placeholder coordinate is never allowed in production seed/live data. Unit tests may use synthetic coordinates tagged as test fixtures outside the real route package.

### 10.8 Fleet and lease record contracts

| Fleet field | Meaning |
|---|---|
| state | RUNNING, PAUSED or STOPPED |
| source | SIMULATED |
| sessionId, routeDataVersion, configVersion, frameSequence | Shared identifiers for the frame |
| configuredBusCount | All configured buses, initially 28 |
| runningBusCount, movingBusCount | Definitions in §8.2; zero unless state RUNNING |
| pausedBusCount, disabledBusCount, unavailableBusCount | Exclusive categories of non-running configured buses |
| publishIntervalMs, staleAfterMs | Validated timing profile; default 5,000/15,000 |
| generatedAt | Frame generation estimated server epoch |
| heartbeatAt, updatedAt | Server timestamps from latest acknowledged publication |
| pauseReason? | USER, DASHBOARD_EXIT, NETWORK, SCHEDULER_GAP, ERROR; omitted when not paused |

All counts are nonnegative integers. For RUNNING, running+paused+disabled+unavailable=configured and moving≤running. For PAUSED, enabled healthy buses count as paused. For STOPPED, running/moving/paused are zero and enabled buses count as unavailable; disabled count remains separate. Public UI reports an “unavailable” live count if the entire fleet status is stale rather than repeating historical counts as current.

Lease has only `ownerUid:string`, `sessionId:string`, `renewedAt:server epoch ms`, `released:boolean`. TTL is fixed by protocol/rules, not supplied by an untrusted writer. No credentials are stored there.

### 10.9 Synchronization and bounded storage

Publish all configured bus records and fleet metadata in one multi-path update rooted at KarachiBusTracker; the leaf permissions authorize each affected record. Snapshot frameSequence increments once per publication. Clear removed bus IDs with explicit null paths; normal stop removes all known route subtrees through authorized leaf deletes. A new session replaces each known route's previous records, including removing obsolete bus entries. Firebase multi-location writes are atomic; screen callback composition still uses matching frame IDs. [S04]

Passengers keep current snapshots in memory, not in Room. Attach one shared listener per subscribed route, one fleet listener and connection/time listeners only while tracking/foreground watches require them. Reference-count subscriptions so Map and a sheet do not duplicate listeners. Detach at zero consumers. No `keepSynced(true)` on the database root.

Runtime history does not accumulate in Firebase. Session logs are local and bounded. The designated device's Room settings are authoritative; another admin device must receive an approved local configuration package before becoming the designated simulator. Remote configuration editing is outside MVP.

## 11. API and External Service Communication

### 11.1 Repository interfaces and error vocabulary

| Interface | Conceptual operations | Result/error behavior |
|---|---|---|
| RouteRepository | observeRoutes(filter), getDirectionBundle(id), search(query), getStopMemberships(id) | Versioned immutable data; NOT_FOUND, DATA_INCOMPLETE, STORAGE_ERROR |
| TrackingRepository | observeFleet(), subscribeRoutes(ids), releaseSubscription(token) | Snapshot plus connection/time state; PERMISSION_DENIED, DISCONNECTED, PARSE_ERROR |
| SimulationRepository | load/saveConfig, acquire/renew/releaseLease, publishFrame, purgePendingWrites | Asynchronous acknowledged result; LEASE_BUSY, INVALID_CONFIG, WRITE_DENIED, TIMEOUT |
| AdminAuthRepository | signIn, observeAuthState, checkOwnAllowlist, signOut | Authentication never implies writer authority; AUTH_FAILED, UNAUTHORIZED, NETWORK_ERROR |
| LocationAdapter | requestCurrentFix, observeForegroundFixes, cancel | Fix with age/accuracy or permission/service/unavailable reason |
| MapController | setStyle, setGeometry, updateBusFeatures, selectFeature | UI-thread rendering and style readiness callback; no database access |
| NotificationAdapter | permission/channel status, postArrival, postDelay, cancelWatch | Suppressed if blocked; never requests permission unsolicited at launch |

### 11.2 Firebase-to-passenger sequence

```mermaid
sequenceDiagram
  participant Sim as Simulator
  participant DB as Firebase
  participant Repo as TrackingRepository
  participant Domain as Qualification and ETA
  participant UI as Passenger UI
  Sim->>DB: Atomic bus frame plus fleet metadata
  DB-->>Sim: Commit acknowledgement
  DB-->>Repo: Route callback
  DB-->>Repo: Fleet callback
  Repo->>Repo: Pair session and frameSequence
  Repo->>Domain: Matched snapshots plus route model
  Domain->>Domain: Freshness, direction and ETA checks
  Domain-->>UI: Map features and sorted arrival rows
  Note over Repo,UI: Expiry timer removes live status even without new callbacks
```

### 11.3 Map integration

Initialize MapLibre before MapView inflation and forward the chosen SDK's required MapView lifecycle events, including creation, start/resume, pause/stop, saved state, low memory and destruction. Add sources/layers only after the style loads. On a style reload recreate custom sources/layers and selected-marker state. Follow the pinned SDK's public APIs; do not copy obsolete repository instructions from old samples. [S10, S11]

Use separate GeoJSON sources for route polylines, stop features and bus features. Symbol layers render buses with stable busId properties, category accents and a heading arrow; stop symbols are smaller. Tap handling queries rendered features, prioritizes bus markers, and opens the relevant sheet. Maintain selected bus independently from marker instances.

On receipt, animate from the last rendered position to the new received position along the route subpath over at most one second. Never interpolate directly across a curved line; if direction/session changes, cancel animation and render the new qualified point. Do not extrapolate beyond the newest position, animate stale data or move a paused bus. This is visual smoothing of received data, not a passenger simulation.

Use OpenFreeMap's MapLibre-compatible mobile style after a device integration check. Preserve provider/OSM credits visibly above sheets/insets; include licence/source information in About. The provider advertises free public access but this is not a guarantee of availability or permanent terms. Do not silently fall back to OSM's community tile server, whose separate policy prohibits bulk prefetch. MVP promises offline route information, not downloadable offline basemaps. [S12, S13, S15]

### 11.4 Location and nearby stops

Request foreground location only after Nearby or My Location is tapped. Accept approximate access; if requesting fine access, follow current Android coarse/fine permission guidance. Do not request background location. A coarse fix is sufficient for approximate ranking but may not distinguish nearby road sides. [S08]

Use `getCurrentLocation` for a bounded foreground request, cancellation on screen exit, and optional modest-rate foreground updates while Map is visible. Proposed refresh: no more frequently than 10 seconds or meaningful movement. A last-known fix may be used only if its monotonic age is ≤60 seconds; otherwise seek a current fix and label it pending. Google Play services can return unavailable/null; do not substitute 0,0. [S09]

Define `NEARBY_STOPS_RADIUS_METERS = 2000` once in NearbyStopsManager and use the same 2 km radius on Home, Nearby Stops and relevant map functionality. Compute haversine distance to local stops with coordinates, include distances ≤2,000 m and sort nearest first, breaking ties by stopId. If no stop qualifies, offer all-stop search rather than silently changing the radius. If location accuracy is too poor to make that radius meaningful, show “Approximate area” and allow all-stop search. Distances are straight-line proximity, explicitly not walking distances, routes or accessibility guarantees. Coordinates remain in memory and are discarded when no visible feature needs them.

The privacy statement distinguishes application behavior from third-party networking: Ravaan never uploads the passenger fix to Firebase, but fetching map tiles sends the requested map area and connection metadata to the tile provider; Google Play services supplies location according to device settings.

### 11.5 Local notifications

Global Arrival and Delay toggles enable categories, but a user must also choose **Watch this stop** with route/direction or **Watch this bus**. Permit one active foreground watch initially; show it in the relevant sheet and allow cancel. Watch IDs stay in memory and clear on process death. Saved favourites alone do not subscribe to every route.

Arrival trigger: first eligible ETA crosses from >180 seconds to ≤180 seconds, or the user starts watching an already-approaching bus within the threshold. Deduplicate by `(sessionId,busId,tripSequence,directionId,stopSequenceNo,ARRIVAL)`; at most one per approach. A late watch at the stop can show an in-app “At stop” message without issuing a misleading approaching notification.

Delay trigger: a watched bus enters DELAYED with at least 20 seconds remaining. Deduplicate by bus/trip and delay-entry frame; apply a 60-second cooldown per bus. Name it “Simulated delay,” not real traffic. SLOW alone does not trigger repeated delay alerts. Global pause/stale/disconnection cancels pending alert decisions and produces no delay notification.

Create separate Arrival and Simulated Delay channels. Check permission on Android 13+ and channel/app enablement; channel settings remain under OS/user control. Permission denial preserves in-app watches/arrival information and explains that notifications are blocked. Request permission only after a user opt-in. Notification taps validate IDs and navigate to the corresponding stop/bus; use appropriate immutable PendingIntent configuration. [S16, S22]

Only foreground monitored data generates alerts. Detach watch listeners when the app is backgrounded; on return establish fresh data before evaluating thresholds. No exact alarm, background polling or dependable delivery after termination is promised. Future FCM requires a trusted event evaluator/sender; never place service credentials in the Android application.

## 12. Security and Privacy

### 12.1 Authorization model

Project owner provisions email/password administrators in Firebase Authentication and sets `adminUids/{uid}=true` through trusted project administration. The app contains sign-in only. Removing registration UI does not by itself prevent a person from attempting account creation through a public authentication endpoint; possession of an account still grants no simulation access without allowlisting. Account lifecycle and recovery remain owner-managed. [S07]

Hidden navigation is discovery control only. Check allowlist and lease for every simulator write through server-enforced Realtime Database rules. The APK contains no administrator password, private service credential or signing secret. Use the Firebase SDK's managed auth state rather than storing tokens manually.

### 12.2 Normative rules specification

The following is a declarative implementation contract, not an already deployed/tested rules file. Implementation must translate it into RTDB rules and pass §15 before a networked demo. RTDB `.read`/`.write` grants cascade, so no broad parent grant may bypass these child restrictions; `.validate` is not a substitute for write authorization and does not validate deleted nodes. [S06]

| Path/action | Authorization and required conditions |
|---|---|
| Root read/write | Deny by default |
| Known `liveLocations/{routeId}` read | Public; known route registry only. Do not grant parent enumeration |
| `simulatorStatus/fleet` read | Public |
| `adminUids/{uid}` read | auth != null and auth.uid == uid; no listing |
| Allowlist writes | Denied to every client, including administrators |
| `control/lease` read | auth UID allowlisted |
| Lease acquire | Allowlisted; prior lease absent/released/expired by server `now`; new ownerUid=auth.uid, fresh session, renewedAt server timestamp, released=false |
| Lease renew | Same committed owner/session; prior lease unexpired and not released; renewedAt server timestamp; immutable owner/session |
| Lease release | Same owner/session; set released=true; no ownership replacement |
| Bus create/update | Allowlisted auth; committed lease owned by UID, not released and renewedAt > now−20,000; incoming sessionId matches lease; required schema valid |
| Bus delete | Allowlisted current lease owner only; deletion explicitly authorized independently of `.validate`; used for Stop/new-session cleanup |
| Fleet write | Same lease guard; session matches; enum/count/schema/timestamp validation; deny client deletion of fleet status |
| Unknown path/field | Deny write; reject unexpected record fields |

Rules validate the canonical route enum, expected category, direction suffix relationship, bus ID prefix and numeric suffix, coordinate ranges, nonnegative integral counters, speed bounds, progress [0,1], constant SIMULATED and finite numeric values. UID must come from `auth.uid`, not a field supplied by the client. Public writes fail even if a caller reproduces an authorized bus ID.

Require generatedAt within the previous 10 seconds and no more than 2 seconds ahead of server `now`; server-resolved updatedAt/heartbeatAt must correspond to the write time. Enforce frameSequence strictly increasing for same-session records, and only permit a different session matching the current lease. Compare routeDataVersion/configVersion across the proposed fleet frame and bus records in the merged new tree. Place cross-record checks at a common ancestor `.validate` (or use the properly traversed `newData` ancestor), rather than assuming the old `root` contains other proposed changes. Per-path `.write` authorization still checks the already-committed lease.

Validate required fields at record level, individual types/ranges at field level, and unknown fields with a deny catch-all. Stop IDs, actual vertex-count limits, ordered stop references and coordinate/progress agreement require local package validation; basic cloud rules cannot prove that a point follows the reviewed road geometry. Rules can reject obviously invalid coordinates and identity inconsistencies without duplicating the full static dataset in Firebase.

There is no broad grant to the `KarachiBusTracker` root for an admin. Multi-path writes succeed only when all affected leaf permissions and validations succeed. Emulator tests must cover whole-subtree replacement/deletion, partial writes, stale queued frames and nested-field writes, not only normal client API calls.

### 12.3 Privacy and device controls

Passenger data never needs authentication. Favourites remain local; explicitly exclude them and simulator settings from Android cloud backup if “no cloud synchronization” is to remain literal. Do not include location or auth data in diagnostic exports. Restrict exported Android components and validate incoming navigation extras. Sign-out freezes simulation, attempts safe remote state update/release, clears admin navigation state and auth session, then returns to About.

App Check is an optional later abuse-reduction measure, not an authorization substitute. Public reads inherently permit others to retrieve simulated public data; avoid publishing emails, UIDs or device identifiers in fleet status. An authorized but compromised admin can still publish plausible false simulation values; do not claim the client/allowlist design is a trusted real-transit telemetry system.

## 13. UI/UX and Localization

### 13.1 Visual direction

Use warm neutral surfaces, charcoal text, measured spacing and category accents. Prioritize route identity, direction and arrival meaning. Home is a concise starting point, Routes and Saved are lists, Map is spatial, and the admin dashboard is operational. Avoid repeating decorative cards on every screen, gradients, generic blue dashboards and stereotyped city imagery.

### 13.2 Proposed color tokens

| Token | Light | Dark | Use |
|---|---|---|---|
| background | #F7F5F0 | #171918 | Main surfaces |
| surface | #FFFFFF | #242725 | Sheet/list elevation |
| textPrimary | #202522 | #F4F5F1 | Body and headings |
| textSecondary | #555E58 | #BCC5BE | Secondary information |
| action | #245A45 | #9CD8B4 | Primary controls; pair with white/light or dark text as appropriate |
| serviceRed | #A72D36 | #FF9CA3 | RED label, line, marker outline |
| servicePink | #9A235F | #F6A5CF | PINK label, line, marker outline |
| serviceEV | #176547 | #83D9AF | EV label, line, marker outline |
| error | #A52620 | #FFB4AB | Error text/icon |
| divider | #D5DAD4 | #46504A | Decorative separators; not sole control boundary |

These are proposed tokens; verify rendered state pairs, disabled states and basemap contrast during implementation. Do not use low-contrast divider colors for required input boundaries. Pair service colors with RED/PINK/EV text, route code and distinct marker shape detail. Selected route line uses a contrasting casing; a pale line alone must not convey category.

### 13.3 Type and components

Use the Android sans-serif family for English; select a bundled, licensed Urdu-capable font after shaping/line-height tests, with system fallback. Body 16 sp, secondary 14 sp, title 22–28 sp, route code 20 sp semibold, compact labels at least 12 sp. Honour font scaling; allow multiline Urdu names and avoid fixed text-container heights.

Spacing uses 4/8/12/16/24/32 dp tokens; screen gutters 16 dp. Use filled primary buttons only for the main action, outlined secondary actions and text actions for tertiary controls. Destructive Stop/Reset labels describe consequences and require confirmation while active. Lists use dividers and modest section spacing rather than individual heavy cards.

Bottom sheets have a clear drag handle, visible close action for accessibility, route/direction header and no more than the information needed for a decision. Bus markers use a directional arrow plus category outline; selected marker expands its code label. Stale markers are muted with an unavailable icon and never pulse as live.

Loading is a small determinate section state where possible; do not animate simulated bus markers as a loading decoration. Empty Saved offers “Explore routes”; missing arrivals explains simulator state. Errors name the affected feature and give Retry/Settings/Search, not a generic full-screen failure. Screen readers announce route, direction, stop and status; decorative icons have no redundant description.

### 13.4 English, Urdu and theme behavior

Use `values/strings.xml` and `values-ur/strings.xml`, resource plurals and formatted placeholders. Store route/stop translations as data, while UI labels remain resources. Missing Urdu data falls back to the reviewed English name; do not machine-invent an official translation. Search normalizes whitespace and reviewed aliases without destroying Urdu distinctions.

Set RTL support and use start/end constraints, margins and padding. Mirror navigation arrows where meaningful; never mirror compass bearing, map coordinates, route geometry or bus direction. Isolate mixed Latin identifiers such as `SIM-EV-01-03` with BidiFormatter. Test number/unit ordering, counters, bottom-tab order, back behavior, truncation and screen-reader traversal in Urdu. [S18]

Use AppCompat's app-locale APIs, including system-default locale selection and platform settings synchronization on supported versions. SharedPreferences stores theme and notification choices; effective locale comes from AppCompat/platform to avoid fighting external language changes. If compatibility persistence is needed on older devices, use the documented AppCompat mechanism. [S17]

Use a Material Components DayNight parent with explicit color resources. Theme choices map to follow-system/light/dark through AppCompatDelegate; persist the choice. Style changes may reload MapLibre sources and recreate views. Preserve selected route/stop IDs; active simulation pauses through recreation. All permission, privacy and simulation disclosures must exist in both languages.

## 14. Performance and Reliability

### 14.1 Resource budget

Precompute cumulative geometry distances once per version and share immutable direction models. Binary-search segment position when needed; normal advancement follows the current segment. With 28 buses, a single serialized loop is sufficient. Compute only visible/watch ETA targets; do not calculate every bus-to-every-stop pair on every animation frame.

Update MapLibre sources in batches, not by recreating a MapView or all layers. Limit stop labels by zoom and selection. Use ListAdapter diffs keyed by IDs. Cancel animations on view destruction. Scope LiveData observers to the fragment view lifecycle; remove Firebase listeners, location callbacks and map references when no longer needed. Lifecycle-aware UI observation does not automatically detach custom repository network listeners; the subscription owner must release them. [S25]

At 28 records every five seconds there are 20,160 bus-record updates/hour, grouped into 720 routine fleet publications. If the measured encoded bus payload averaged 800 bytes, a full-fleet subscriber would receive about 16 MB/hour of bus payload before protocol overhead/status/reconnections. This is a sizing illustration, not a Firebase billing estimate. Measure actual traffic and demo concurrency; free-tier connections/storage/download limits must be checked against the project's current plan. [S19]

### 14.2 Failure and recovery matrix

| Failure | Passenger behavior | Administrator/recovery behavior |
|---|---|---|
| No internet | Static routes/search/saved work; no current ETAs | Start disabled; running engine freezes on Firebase loss |
| Firebase disconnected | Banner; remove live status immediately | Purge pending writes, retain local paused state, explicit reconnect |
| Firebase permission denied | “Tracking unavailable”; no endless spinner | Stop publishing, inspect allowlist/rules; do not retry indefinitely |
| Delayed/missing frame | Retain last matched frame only until freshness expiry | One in-flight write; 10 s acknowledgement timeout pauses |
| Missing/old heartbeat | Historical markers grey; running count unavailable | New session on recovery; old frames cannot revive active state |
| Simulator PAUSED | Visible explanation; no numeric ETA/animation | Resume requires visible dashboard and valid lease |
| Simulator STOPPED | No active buses; static map/stops available | Start reinitializes under a new session |
| Individual invalid bus | Exclude its ETA and live marker; other buses remain | Freeze that bus, fault log, inspect geometry/config |
| Missing route/direction | Text fallback; map/ETA disabled for affected direction | Start validation fails; replace/repair package |
| Missing stop coordinates | Stop text and memberships retained | Exclude from nearby and require review before route simulation |
| Map style/tile failure | List alternative, retry and attribution retained where relevant | No impact on movement math or Firebase publishing |
| Location denied | Manual search and normal tracking remain | Explain permission; settings only on user request |
| Location services disabled/no fix | “Location unavailable”; retry/settings | No fabricated fix and no blocking Home |
| Auth failure | Passenger functionality unaffected | Generic error, no password logging, retry/owner assistance |
| Invalid admin input | Passenger state unchanged | Inline error, no partial settings save |
| Process termination | Passengers detect unavailable within threshold plus clock/network tolerance | On relaunch fresh start; never claim uninterrupted simulation |
| Local storage/import failure | Clear local data error with retry; no half-seeded catalogue | Import rollback; preserve existing valid dataset/favourites |

### 14.3 Lifecycle cleanup and state precedence

Use precedence: invalid/incompatible data → unavailable; client offline → offline; fleet stale → unavailable; STOPPED → stopped; PAUSED → paused; individual disabled/paused/faulted → corresponding unavailable state; otherwise evaluate bus freshness/movement/ETA. This prevents an old MOVING enum from overriding a paused or disconnected session.

Retry SDK-supported transient connection recovery without aggressive custom polling. A visible Retry action may reattach a failed read after permission/configuration correction. Invalid data should not trigger network retry loops. Catch exceptions at the scheduler's top level because an unhandled scheduled-task exception can otherwise silently terminate repeated execution; publish a safe pause when possible and log the fault.

## 15. Testing Strategy

This section specifies future verification of implementation. Only document consistency and source checks have been performed for this deliverable.

| Test area | Cases and required result |
|---|---|
| Registry/configuration | Exact 7 routes, 28 unique IDs, category mapping, 2+2 directions, extensible bus count, disabled bus counts |
| Geometry unit tests | Zero-length rejection, vertex crossing, multi-segment tick, exact endpoint, curved path, loop and repeated stop occurrence |
| Movement unit tests | Independent states, deterministic offsets/seeds, zero dwell, delay expiry, terminal layover, no duplicate origin dwell, many complete cycles |
| Scheduler tests | Pause freezes every timer, delayed tick consumes actual elapsed time, >5 s gap pauses, no per-bus executor, no overlapping publication |
| ETA unit tests | Synthetic examples in §9, target dwell excluded, current dwell included once, delayed zero actual speed with positive cruise, already passed, wrong direction, shared physical stop and terminal dwell |
| Freshness tests | Ages 14,999/15,000/15,001 ms, future timestamps, absent offset, stalled heartbeat, old session, generation vs commit time, mismatch callbacks and backward frame arrival |
| Room tests | FK integrity, atomic import rollback, direction bundle order, alias search, favourite idempotency, migrations preserve user data, removal of obsolete favourites |
| Firebase emulator | Public narrow reads succeed; root/private reads fail; all unauthenticated writes fail; non-allowlisted auth fails; wrong owner/session, expired lease, partial records and unknown fields fail |
| Concurrency/security | Two devices contend for lease; exactly one wins; queued old frame cannot replace new session; stale renew cannot steal lease; client cannot update allowlist; parent/subtree writes do not bypass rules |
| Multi-device integration | One admin and at least two passenger devices; matching session/frame/progress; route filters detach listeners; pause/stop propagate |
| Lifecycle | Rotation, theme/language recreation, back, Home, screen-off, process kill, relaunch, auth sign-out; no hidden simulation or leaked executor |
| Network | Airplane mode, Firebase-only failure, tile-only failure, slow acknowledgements, reconnect before/after expiry; no replayed live trajectory |
| Nearby boundaries | Identical 2,000 m radius on Home, Nearby Stops and Map; include 2,000 m, exclude 2,001 m; stable nearest-first sorting |
| Permissions | First denial, approximate-only, revoked permission, permanent denial/settings, disabled location, missing Play services, notification denial and blocked channel |
| Notification tests | Threshold crossing, watch within threshold, dedup per trip, artificial delay cooldown, no alerts on stale/offline data, no promised terminated delivery |
| UI/accessibility | All five tabs and exact More categories, map sheet/attribution, empty/loading/error states, large font, TalkBack, contrast and 48 dp targets |
| Localization | English/Urdu/system locale, real Urdu text shaping, mixed IDs/numerals, RTL traversal and nonmirrored map/bearings |
| Performance | Measure 28-bus tick time, memory before/after 60 min, frame smoothness, listener counts after repeated navigation and actual Firebase bytes |

Use JUnit for pure Java logic, Room instrumentation/migration tests, Android UI instrumentation for navigation/permissions, Firebase Local Emulator Suite for authorization and synchronized writes, and Android Studio profiler for runtime budgets. Emulator tooling is development infrastructure, not an application backend. [S21]

**Release gate:** all functional requirements have passing evidence; no critical privacy/security defect; no unverified geometry enabled as approved route data; both directions of all seven routes demonstrated; at least two complete turnarounds per route; verified 60-minute fleet soak; no live ETA after disconnection/staleness. Store the test matrix and dependency/data versions with the course release snapshot.

## 16. Development Roadmap

The detailed phase-by-phase handoff at the end of this document is the execution plan. It intentionally moves administrator authorization/rules ahead of cloud publishing, because insecure writes must not become a temporary demo dependency. Geometry validation and a pure movement core precede full UI tracking. Localization resources/theme tokens begin in foundation even though final Urdu review occurs later.

Dependency chain: foundation → verified static package → passenger exploration/map → secured Firebase/session protocol → simulation → integrated tracking/ETA → notifications/localization → final validation. Local UI and pure algorithms may be developed against explicit synthetic fixtures while real geography is collected, but fixtures never masquerade as published Karachi data. Each phase ends with a concrete acceptance artifact; no arbitrary duration estimate is assigned.

## 17. Risks, Limitations and Future Enhancements

| Risk/limitation | MVP response | Future scope, separately approved |
|---|---|---|
| Route source contradictions or changing terminals | Provenance worksheet, unresolved-data gate and independently reviewed directions | Maintained official route-data feed |
| Approximate route lines | Same geometry for map/movement/ETA; clear disclosure | Road-accurate verified geometry and complete stop lists |
| Foreground-only simulator | Visible dashboard, keep-screen-on, safe pause and heartbeat expiry | Trusted continuously available simulator/telemetry backend |
| Free service quotas or provider outage | Narrow listeners, measured traffic, local static fallback | Reassess hosting/capacity only if project scope changes |
| ETA simplification | Current speed, known waits and selected stops only | Calibrated travel-time model after access to legitimate data |
| No dependable background alerts | Explicit foreground-watch explanation | FCM with trusted backend and consent model |
| Local favourites/configuration | No account/sync; documented device handoff | Optional sync only if account scope is explicitly expanded |
| True GPS integration | Not included and never implied | Authorized onboard/driver feed, telemetry validation, privacy and operational review |
| Real traffic | Artificial delays only | Licensed traffic source and a validated ETA model |
| Accessibility of physical stops | Proximity only | Verified walking/accessibility information |

Future features do not introduce hidden requirements into the MVP. No real timetable, verified frequency, passenger profile, payment, driver onboarding or production service guarantee is implied by this architecture.

## 18. References and Technical Documentation

Official documentation reviewed on **25 December 2026**. Links identify supporting technical capabilities; the specific data contracts, thresholds and algorithms in this document are Ravaan design decisions. Some official URLs now redirect to newer framework-focused guides; use the Java/Views API contracts and selected artifact line, not incompatible sample syntax.

| Ref | Primary source | Design relevance |
|---|---|---|
| S01 | [AndroidX Room releases](https://developer.android.com/jetpack/androidx/releases/room) | Room 2.x Java annotationProcessor dependency path |
| S02 | [Room overview](https://developer.android.com/training/data-storage/room) | SQLite abstraction, schemas and migration context; newer Room setup differs |
| S03 | [ViewModel overview](https://developer.android.com/topic/libraries/architecture/viewmodel) | Screen-state lifetime and configuration changes |
| S04 | [Realtime Database Android read/write](https://firebase.google.com/docs/database/android/read-and-write) | Java APIs, listeners, multi-path atomic writes and completion callbacks |
| S05 | [Realtime Database Android offline capabilities](https://firebase.google.com/docs/database/android/offline-capabilities) | Queued writes, connectivity, timestamps and server-time offset limitations |
| S06 | [RTDB rule syntax](https://firebase.google.com/docs/database/security/core-syntax) and [rule conditions](https://firebase.google.com/docs/database/security/rules-conditions) | Cascading grants, validation, authorization and schema checks |
| S07 | [Firebase Android password authentication](https://firebase.google.com/docs/auth/android/password-auth) | Administrator sign-in and Firebase BoM integration |
| S08 | [Android location permissions](https://developer.android.com/develop/sensors-and-location/location/permissions) | Foreground, approximate and precise access |
| S09 | [FusedLocationProviderClient reference](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient) | Foreground fixes, current location and cancellation/update APIs |
| S10 | [MapLibre Android quickstart](https://maplibre.org/maplibre-native/android/examples/getting-started/) | XML MapView and lifecycle integration; sample language is not prescribed |
| S11 | [MapLibre Native Android API](https://maplibre.org/maplibre-native/android/api/) | Public map, geometry, source and layer APIs |
| S12 | [OpenFreeMap overview](https://openfreemap.org/) and [mobile quickstart](https://openfreemap.org/quick_start/) | Proposed provider, mobile styles, attribution and current usage provisions |
| S13 | [OpenStreetMap copyright/licence](https://www.openstreetmap.org/copyright) | OSM attribution and data licensing |
| S14 | [Nominatim usage policy](https://operations.osmfoundation.org/policies/nominatim/) | Development-time lookup limits; no runtime autocomplete/bulk geocoding |
| S15 | [OSMF tile usage policy](https://operations.osmfoundation.org/policies/tiles/) | Distinguishes OSM data from community tile-server entitlement |
| S16 | [Android notification runtime permission](https://developer.android.com/develop/ui/views/notifications/notification-permission) | Android 13+ permission; URL currently redirects to a framework-labelled page |
| S17 | [Per-app language preferences](https://developer.android.com/guide/topics/resources/app-languages) | AppCompat/platform locale behavior |
| S18 | [Android languages and cultures](https://developer.android.com/training/basics/supporting-devices/languages) | Resources, RTL and mixed-direction text |
| S19 | [Realtime Database limits](https://firebase.google.com/docs/database/usage/limits) | Capacity checks before demonstration |
| S20 | [Sindh Mass Transit Authority route map/directory](https://www.smta.gos.pk/route-map) | Route identity/category evidence and R12 discrepancy; not certified stop coordinates |
| S21 | [Firebase Local Emulator Suite rules setup](https://firebase.google.com/docs/rules/emulator-setup) | Rules testing before deployment |
| S22 | [Android notification channels](https://developer.android.com/develop/ui/views/notifications/channels) | Channel creation and user-controlled notification behavior |
| S23 | [ScheduledExecutorService API](https://developer.android.com/reference/java/util/concurrent/ScheduledExecutorService) | Fixed-delay scheduling and periodic-task behavior |
| S24 | [FirebaseDatabase Java reference](https://firebase.google.com/docs/reference/android/com/google/firebase/database/FirebaseDatabase) | Outstanding-write purge and persistence configuration |
| S25 | [LiveData overview for Views](https://developer.android.com/topic/libraries/architecture/livedata) | Lifecycle-aware observers in a Java/Views architecture |

### Design completeness and consistency review

| Requirement group | Review outcome |
|---|---|
| Configuration | Seven canonical routes, correct categories, 28 explicitly named buses, 2+2 initial distribution |
| Stops/geography | 10–12 selected-stop requirement preserved with target eleven; real stop selection, coordinates and fourteen paths explicitly pending verification |
| Movement | One executor; independent states; geometry movement; dwell/delay/terminal cycling; separate calculation/publication cadence |
| Tracking/ETA | Same versioned geometry, direction occurrence filtering, session/frame matching and freshness gating |
| Storage | Full Room keys/relationships; canonical Firebase paths/fields; local favourite/config ownership |
| Passenger scope | No login; exactly five tabs and More categories; optional local-only location |
| Administrator scope | Hidden entry plus real authorization, one writer lease, safe lifecycle and no background service |
| Documentation | All eighteen sections; thirteen requested architecture/flow/state diagram types plus use-case and ownership material |
| Technical verification | Official references inspected; exact build compatibility and security-rule execution remain implementation acceptance tests |

### Implementation handoff — dependency-aware phase plan

| Phase | Objectives and components | Dependencies | Deliverable and completion criteria |
|---|---|---|---|
| 1. Foundation | Java/XML project, pinned dependencies, package boundaries, ViewBinding, five-tab Navigation, theme/localization resource foundation, Room shell | This baseline | Java/XML smoke build on selected API/device matrix; no Kotlin/Compose source; exact tab names; dependency register and schema export |
| 2. Route data | Seven-route registry, source worksheet, reviewed stops/platforms, independent directions, geometry validator, versioned seed import | Phase 1; official/geographic evidence | 10–12 reviewed selected stops per route or documented accepted exception; fourteen valid connected direction paths; R12 conflict resolved; import rollback test passes |
| 3. Passenger exploration | Home, Search, Routes, direction detail, Saved, exact More categories; Route/Favourite repositories | Phases 1–2 | Local exploration and favourites work offline; missing data states tested; no passenger authentication |
| 4. Maps and location | MapLibre sources/layers, attribution, route/stop selection, optional fused fix and nearby stops | Phases 2–3 | Reviewed geometry renders; coordinate order and shared 2 km radius tests pass; permission denial/coarse/no-fix/tile failure preserve app usability |
| 5. Secure cloud foundation | Provisioned admin Auth, hidden entry, allowlist rules, lease protocol, DTO validation, route/fleet listeners, session/time pairing | Phases 1–2 | Emulator denies unauthorized/old-session writes and private/root reads; two competing simulators yield one lease winner; connection/freshness tests pass |
| 6. Simulation and controls | Pure movement/ETA-ready state model, one scheduler, 28 configuration entries, dwell/delay/turnaround, dashboard/fleet/settings/log panels | Phases 2 and 5 | Independent deterministic buses cycle both ways; pause/exit/reconnect/stop/reset semantics pass; grouped publication receives acknowledgements |
| 7. Tracking and ETA | Bus map features/sheets, stop arrival boards, ETAEngine, stale/version/session handling, dynamic counts | Phases 4–6 | Two passenger devices observe shared frames; all eligibility/arithmetic tests pass; no live ETA at stale threshold or after pause |
| 8. Notifications and polish | Foreground watches, local channels/permission, deduplication, complete Urdu review, RTL, dark mode, Help/About/privacy | Phases 3 and 7 | Watch/permission tests pass; every passenger screen reviewed in English/Urdu and light/dark; simulation disclosure visible; no background-delivery promise |
| 9. Reliability validation | Instrumentation, rules adversarial cases, network/lifecycle failures, migration tests, profiler/soak, route-data acceptance | Phases 1–8 | Release gate in §15 passes; no credential/location leak; bounded listeners/memory; measured traffic and 60-minute simulation evidence recorded |
| 10. Demonstration release | Approved data/dependency manifest, tested APK/project snapshot, setup/runbook and demonstration script | Phase 9 acceptance | Start from clean install; show offline routes, shared fleet, correct arrivals, pause/stale recovery and RTL; all evidence archived with matching versions |
