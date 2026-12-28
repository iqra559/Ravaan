# Ravaan

**The City, Always Moving.**

A simulated live bus tracking app for Karachi, built as a university Mobile Application Development course project.

> **Simulated demo.** Ravaan does not track real buses. All bus movement and arrival times are simulated, and route lines and stop coordinates are approximate.

## Problem

Karachi bus passengers don't know where the Peoples Bus is or when the next one will arrive, so they wait at stops without information.

## Solution

Ravaan is a simulated live bus tracking demo that shows buses moving on real Karachi routes, with an estimated arrival time (ETA) at each stop.

The movement is simulated, not real GPS. In a real deployment, the same app would read GPS positions sent by the buses.

## Features

The app is under development. This is where each feature stands.

**Done**

- App foundation: splash screen, five tabs, light/dark theme and the design fonts (bundled).
- Map tab (MapLibre with OpenFreeMap) with route lines, stops, a Red / Pink / EV filter, a stop sheet, light and dark styles and attribution.
- Nearby stops within 2 km on Home, using optional foreground location. The location stays on the device.
- Route data: routes, stops and both directions packaged with the app and imported into a local Room database on first launch.
- 32 simulated bus configurations (4 per service on each route).
- Live tracking: moving buses on the map and the live ribbon, arrival times at stops, and clear paused, stale and offline states.
- Admin simulator (5 taps on the version in About): Start, Pause, Resume and Stop, publishing bus positions to Firebase every 5 seconds. The admin stays signed in, and the More tab then shows a Simulator shortcut until Sign out (which also stops the fleet).
- Home screen with service cards and a featured route.
- Routes list with Red / Pink / EV filter and bookmarks.
- Route details (Live Ribbon) with ordered stops and an Up / Down direction toggle.
- Stop details with the routes that serve the stop.
- Search for routes and stops in English or Urdu.
- Saved tab for bookmarked routes and stops.
- More tab with System / Light / Dark theme, System / English / Urdu language and an About screen.
- Urdu interface with right-to-left layout, Urdu stop names and the Noto Nastaliq Urdu font.
- "Watch this bus": a local notification when a bus is 2 stops or about 3 minutes from your stop (only while the app is open). The bell on Home lists the watched buses with live times.
- The filter icon on Home opens Search with All / Red / Pink / EV chips for routes and stops.

## Tech stack

| Area | Choice |
|---|---|
| Language | Java |
| UI | XML layouts with ViewBinding, Material components |
| Local database | Room |
| Live data | Firebase Realtime Database and Firebase Authentication |
| Maps | MapLibre with OpenFreeMap |

## Routes covered

| Route | Services |
|---|---|
| R1 | Red, Pink |
| R9 | Red, Pink |
| R2 | Red |
| R12 | Red |
| EV-1 | EV |
| EV-2 | EV |

## Setup

1. Install a recent version of Android Studio with Android SDK 37.
2. Clone the repository:
   ```
   git clone https://github.com/iqra559/Ravaan.git
   ```
3. Open the folder in Android Studio and let Gradle sync.
4. Run the `app` configuration on an emulator or phone (Android 7.0 / API 24 or newer).

### Firebase (`google-services.json`)

The app builds and runs without Firebase (the map needs an internet connection). The simulator needs your own Firebase project:

1. Create a project in the [Firebase console](https://console.firebase.google.com/).
2. Add an Android app with the package name `com.ravaan.app`.
3. Enable **Authentication > Email/Password** and add one admin user.
4. Create a **Realtime Database**. Then download `google-services.json` (after creating the database, so that it contains the database URL) and place it in the `app/` folder.
5. In `database.rules.json` replace the UID with your admin user's UID, then paste the file into **Realtime Database > Rules** and click **Publish**.

This file is listed in `.gitignore` and is not committed. Do not add it to the repository.

### Updating route data

Route data is kept in [`docs/data/ravaan_route_data.csv`](docs/data/ravaan_route_data.csv). After editing it, run this from the project folder, then rebuild:

```
java tools/CsvToSeed.java
```

### Tests

```
./gradlew testDebugUnitTest
```

## Screenshots

Coming soon.

## Group members

| Name | ID |
|---|---|
| Iqra | IU05-0323-0229 |
| Ameen Dahani | 0124-0198 |
| Bahzad Shah | 0124-0233 |
