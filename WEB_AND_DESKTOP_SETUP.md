# Web App (`123pdfworld.com`) & Windows Desktop (`.exe`) GitHub Setup

This repository includes a **single shared monorepo** alongside the Android app so Android, Web, and Windows Desktop share the exact same Firebase Auth account, Firestore database, single-active-device login enforcement (`userSessions/{uid}`), and full game modes (**Easy 5×5**, **Medium 5×5 Wood**, and **Hard 9×9 Pedda Asta Chamma Gold & Silver**).

## What's Included Across All 3 Platforms

- **All 3 game levels & modes:** Easy 5×5 (sculpted board), Medium 5×5 (carved wood board aligned to exact grid coordinates), and Hard 9×9 Pedda Asta Chamma (edge-to-edge Gold & Silver boards with all elders' Zuvva rules and `1 / 11 (+bonus)`).
- **Zero zoom clutter:** Clean, crisp, strictly square responsive boards with no zoom/pan bars on Android, Web, or Desktop.
- **Full controls:** 2P / 3P / 4P / 2×2 Teams, Vs Fair Bot AI, Cowrie Shells / Tamarind Seeds / Random Shuffle, bonus roll toggle, coin styles, sound effects, custom player & team names, turn history, scoreboard, and rules guide.
- **Online Multiplayer & Social:** Real-time Firestore rooms (create public/private, join by invite code, host early start, share invite link, resume active games), live emoji reactions, **in-match text chat**, **in-match `+ Add` friend requests**, incoming friend request Accept/Decline, leaderboard, and announcements inbox.
- **1-Month Free PRO Launching & New Year Offer:** Active automatically for everyone across Android, Web, and Windows PC through **January 31, 2027** (no card required, does not auto-renew).
- **Offline Local Play:** When Firebase is not yet configured for a build, Web and Windows smoothly run complete local Pass & Play and Vs Fair Bot matches without showing any technical setup forms or raw API key prompts.

## Repository Layout

- `app/` — Android app (Kotlin / Jetpack Compose). Built by `.github/workflows/build.yml`.
- `web/` — Vite + React + TypeScript Web client for `123pdfworld.com/astachamma`.
- `desktop/` — Electron wrapper that serves `web/dist` over a loopback `http://127.0.0.1` server (so Google Sign-In works cleanly instead of breaking under `file://`) and packages a single Windows Setup installer (`Asta-Chamma-Setup-*.exe`).
- `.github/workflows/web-deploy.yml` — Builds `web/dist`, uploads it as an artifact, and deploys to GitHub Pages.
- `.github/workflows/windows-exe.yml` — Runs on `windows-latest`, builds the single Windows Setup installer `.exe`, uploads it as an artifact, and attaches it to GitHub Releases on `v*` tags.

## 1. Firebase Connection (Automatic — Zero Setup Required!)

Web and Windows Desktop builds **automatically connect** to your shared Firebase project (`graphic-brook-399813`) and Firestore database (`ai-studio-android-jiggy-aec52404-4d50-4a7d-9de9-1262076266b6`) directly from `app/google-services.json` and `firebase.json` at build time. No GitHub Secrets or API key forms are needed.

> **One-time step for Google Sign-In:** In Firebase Console → **Authentication → Settings → Authorized domains**, add **`123pdfworld.com`** and **`127.0.0.1`** (required for the Windows `.exe` loopback Google Sign-In server), plus your GitHub Pages domain if hosting on Pages.

*(Optional override)*: You can still set `VITE_FIREBASE_*` GitHub Secrets or place a `firebase-config.json` file alongside `index.html` if you ever want to override the built-in config (for example, to add a Web `appId` for Analytics).

## 2. Deploy Updated Firestore Rules

Deploy `firestore.rules` so the owner-only `userSessions/{userId}` collection is active for Android, Web, and Windows:

```bash
firebase deploy --only firestore:rules
```

## 3. Publish the Web App to `123pdfworld.com/astachamma`

- Go to **GitHub → Actions → Build & Deploy Web App (123pdfworld.com)** and run it (runs automatically on pushes to `main`).
- Enable **Settings → Pages → Source: GitHub Actions** to host automatically, or download the `asta-chamma-web-dist` artifact and upload its contents to `123pdfworld.com/astachamma/`.
- If hosting at the root domain instead of `/astachamma/`, set repository variable `VITE_BASE_PATH` to `/`.

## 4. Build & Release the Windows `.exe`

- Push a version tag to create a public GitHub Release with downloadable `.exe` files:

```bash
git tag v1.0.0
git push origin v1.0.0
```

- Or run **Actions → Build Windows Desktop (.exe)** manually and download `asta-chamma-windows-setup` (contains only `Asta-Chamma-Setup-1.0.0.exe`) from the workflow artifacts.
- The Web app automatically links its **Download .exe** button to your repository's latest GitHub Release.

## 5. Cross-Platform Subscription Note

The Android app mirrors Google Play Billing status to `userSessions/{uid}.premiumActive`. During the New Year Launch Offer (through January 31, 2027), PRO is unlocked for everyone automatically without requiring a card or auto-renewing. For post-promo production security across Web and Windows, add a Firebase Cloud Function to verify Google Play purchases (and optional web payment receipts) server-side.
