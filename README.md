<p align="center">
  <img src="docs/images/feature-graphic.png" alt="EP Lottery Simulator: play a lifetime of tickets in seconds" width="720">
</p>

# EP Lottery Simulator

<img src="docs/images/app-icon.png" alt="EP Lottery Simulator app icon: a glass lottery drum" width="96" align="right">

An Android app that simulates California's draw games, **Powerball**, **Mega Millions** and **SuperLotto Plus**, so you can see what really happens to your money if you play the lottery. Build a ticket, run it for a single draw, a set number of years, or until it hits the jackpot, then look at what it cost, what it paid back and how long it took.

> **Simulation only.** No tickets are bought and nothing is wagered. EP Lottery Simulator is not affiliated with or endorsed by the California Lottery, Powerball or Mega Millions.

The launcher label is **EP Lottery Sim**.

---

## Features

- **Three games:** Powerball (5 of 69 + 1 of 26, $2), Mega Millions (5 of 70 + 1 of 24, $5, with the random 2× to 10× multiplier introduced in April 2025) and SuperLotto Plus (5 of 47 + 1 of 27, $1).
- **Ticket builder:** save your own lines or quick picks, add fresh quick picks every draw, and pick how long to play: one draw, 1, 10 or 50 years, 1,000,000 draws, or **until you win** (jackpot, Match 5 or better, or any prize), with the expected wait and cost shown up front.
- **Live simulation:** watch every draw, or run at Fast or Max speed. Shows a prize-tier chart, money spent vs won, and your biggest wins. You can pause and resume, and a jackpot hunt can run for tens of millions of draws.
- **Single draw:** an animated two-machine draw with 3D glass-drum physics and up to 10 picks to play along. The winning numbers are drawn from the game's full number range, independent of the balls shown in the drums.
- **Results and saved runs:** hits and payout for every prize tier, a list of all winning draws you can filter by your own lines or quick picks, and saved runs stored on the device that you can name, delete and restore with Undo.
- **Run analysis:** money over time, how long each prize level took to reach, payouts across each tenth of the run, and key numbers. It scales from a single draw up to runs lasting hundreds of thousands of years.
- **Odds:** prize table and odds for every tier of each game.
- **Settings:** default game, speed and quick picks; use each game's real draw schedule or a custom one; a jackpot value per game (starting at each game's minimum); clear saved runs. It also includes links to free, confidential problem-gambling help (1-800-GAMBLER).

## Tech stack

| Area | Choice |
|---|---|
| Language | Kotlin 2.2 |
| UI | Jetpack Compose, Material 3 (Compose BOM 2026.02.01) |
| Storage | Room 2.7 for saved runs, DataStore Preferences for settings |
| Concurrency | Kotlin coroutines |
| Build | Gradle 9.6 (Kotlin DSL, version catalog), Android Gradle Plugin 9.5, KSP |
| Android | minSdk 35, targetSdk/compileSdk 37 |
| Fonts | Space Grotesk and Inter, bundled under the SIL Open Font License |

No network access and no third-party analytics or ads.

## Getting started

### Requirements

- An Android Studio release that supports Android Gradle Plugin 9.5 and compile SDK 37.
- JDK 17 or newer to launch Gradle. The Gradle daemon's own toolchain (JDK 25) is downloaded automatically through the Foojay resolver.
- An emulator or device running Android 15 (API 35) or later.

### Build and run

```bash
git clone https://github.com/ericpeck/LotterySimulatorAndroid.git
cd LotterySimulatorAndroid
./gradlew assembleDebug        # build the debug APK
./gradlew installDebug         # install on a connected device or emulator
```

Or open the folder in Android Studio and run the `app` configuration.

### Tests

```bash
./gradlew test                     # JVM unit tests
./gradlew connectedAndroidTest     # instrumented tests (needs a device or emulator)
```

`EngineTest` covers the prize tiers and payouts for all three games, the Mega Millions multiplier weights, exact run totals, until-win stopping, the single-draw reveal timing, uniform draw selection across the full number range, drum physics, saved-run snapshots and the million-draw benchmark.

GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs the unit tests on every push and pull request to `main`.

## Project structure

```
app/src/main/java/com/lotterysimulator/
├── MainActivity.kt
├── domain/         Game rules: LotteryGame, prize tiers, odds, quick picks, ticket validation, win targets
├── engine/         Simulation core: RunSession, DrawSource, rolling DrawWindow, RunSnapshot codec,
│                   jackpot-hunt estimate, single-draw reveal timing, DrumPhysics, Benchmark
├── data/
│   ├── runs/       Room database, DAO, entity and repository for saved runs
│   └── settings/   DataStore-backed SimulatorSettings
└── ui/
    ├── SimulatorApp.kt   App shell and navigation between destinations
    ├── choose/  ticket/  run/  results/  save/  wins/
    ├── history/  analysis/  odds/  settings/  singledraw/  pastdraws/
    └── theme/            Colors, typography, theme
```

### How the engine works

- `RunSession` checks every line on the ticket against each draw. It keeps exact per-tier win and payout counters and tracks the longest dry spell. It holds only a rolling window of recent draws (`DrawWindow`, 10,000 by default) plus a byte-budgeted "hall of fame" of the biggest wins, so memory stays flat however long a run lasts.
- `RandomDrawSource` draws five distinct whites with a partial Fisher–Yates shuffle and a uniform bonus ball, reusing its buffers so the hot loop allocates nothing per draw. `ScriptedDrawSource` feeds fixed draws to tests.
- When a run is saved, `RunSnapshot` packs the charts, milestones, top wins and ticket lines into a compact versioned text blob (about 2 to 6 KB) stored next to the run's totals in Room.
- `estimateJackpotHunt` gives the expected draws, time and cost of an until-jackpot run before it starts.

### Prize notes

- Powerball uses the standard national prize amounts.
- Mega Millions applies its random multiplier (2×, 3×, 4×, 5× or 10×, averaging 3×) to every non-jackpot prize.
- SuperLotto Plus prizes are pari-mutuel in real life. The app scales a baseline prize table from a $20M jackpot to the jackpot value set in Settings.
- Each saved run records the jackpot value it used, so changing Settings later never changes past results.

## Roadmap

- **Check past draws:** comparing your lines with real historical results. The screen exists, but no results feed is connected yet. The planned source is New York State's open data for Powerball and Mega Millions. SuperLotto Plus results need a licensed source or a terms check first.
- Google Play release: store listing, content rating (simulated gambling) and signing.

## License

No license has been chosen yet, so all rights are reserved by the author. The bundled fonts are licensed under the SIL Open Font License, and copies of their licenses are in `app/src/main/assets/licenses/`.

## Getting help

If gambling is causing problems for you or someone close to you, free and confidential help is available 24/7: call **1-800-GAMBLER** (1-800-426-2537), text **SUPPORT** to **53342**, or chat at [800gambler.chat](https://800gambler.chat). In a crisis, call or text **988**.
