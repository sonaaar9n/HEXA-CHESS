# ChessLab — 100% Offline Kotlin Chess

Clean chess.com-inspired Android chess app built with **100% Kotlin + Jetpack Compose**, running fully offline on **Android 7.0 – 14+** (`minSdk 24`).

## Features
- **Built-in pure Kotlin chess engine** (alpha-beta Negamax, PVS, transposition table, quiescence search, opening book, Elo levels 1–5) — works out of the box with zero native binaries required
- **Optional Stockfish UCI bridge** — automatically switches to native Stockfish if you place an ARM64 binary at `app/src/main/jniLibs/arm64-v8a/libstockfish.so` (GPLv3 applies if redistributed)
- **Live Evaluation Meter & Game Review** — animated eval bar, interactive advantage graph, move classifications (`!!`, `★`, `?!`, `?`, `??`), and White/Black accuracy %
- **Offline Room Database** — automatically saves finished games with PGN/FEN copy & export
- **Crisp custom vector pieces**, 4 board themes, chess clocks, hints, undo, flip, sound effects, and haptics

## How to Download the APK via GitHub Actions
1. Push this repository to GitHub.
2. Open the **Actions** tab in your GitHub repository.
3. Click the **Build Android Debug APK** workflow run (or trigger it manually with **Run workflow**).
4. Once finished, scroll down to **Artifacts** and download **`ChessLab-debug-apk`**.
5. Unzip it and install `app-debug.apk` on your Android phone.
