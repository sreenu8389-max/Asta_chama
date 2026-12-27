# Web App (`123pdfworld.com`) & Windows Desktop (`.exe`) GitHub Setup

This repository now includes a **single shared monorepo** alongside the Android app so Android, Web, and Windows Desktop share the exact same Firebase Auth account, Firestore database, and single-active-device login enforcement (`userSessions/{uid}`).

## Repository Layout

- `app/` — Existing Android app (Kotlin / Jetpack Compose). Built by `.github/workflows/build.yml`.
- `web/` — Vite + React + TypeScript Web client for `123pdfworld.com/astachamma` (supports 5×5 Easy and 9×9 Pedda Asta Chamma Hard, zoom/pan/auto-zoom, Gold/Silver boards, Google Sign-In, and single-device session sync).
- `desktop/` — Hardened Electron wrapper that packages `web/dist` into both an installer (`Asta-Chamma-Setup-1.0.0.exe`) and a standalone portable app (`Asta-Chamma-Portable-1.0.0.exe`).
- `.github/workflows/web-deploy.yml` — Builds `web/dist`, uploads it as an artifact, and deploys to GitHub Pages.
- `.github/workflows/windows-exe.yml` — Runs on `windows-latest`, builds the Windows installer & portable `.exe`, uploads them as artifacts, and attaches them to GitHub Releases on `v*` tags.

## 1. Add GitHub Actions Secrets

In your GitHub repository go to **Settings → Secrets and variables → Actions → New repository secret** and add your Firebase **Web App** config values (from Firebase Console → Project Settings → Your apps → Web):

- `VITE_FIREBASE_API_KEY`
- `VITE_FIREBASE_AUTH_DOMAIN`
- `VITE_FIREBASE_PROJECT_ID`
- `VITE_FIREBASE_STORAGE_BUCKET`
- `VITE_FIREBASE_MESSAGING_SENDER_ID`
- `VITE_FIREBASE_APP_ID`
- *(Optional)* `VITE_FIREBASE_DATABASE_ID` (defaults to `ai-studio-android-jiggy-aec52404-4d50-4a7d-9de9-1262076266b6`)

> In Firebase Console → **Authentication → Settings → Authorized domains**, add `123pdfworld.com` (and your GitHub Pages domain if using Pages).

## 2. Deploy Updated Firestore Rules

Deploy `firestore.rules` so the owner-only `userSessions/{userId}` collection is active for Android, Web, and Windows:

```bash
firebase deploy --only firestore:rules
```

## 3. Publish the Web App to `123pdfworld.com/astachamma`

- Go to **GitHub → Actions → Build & Deploy Web App (123pdfworld.com)** and run it (it also runs automatically on pushes to `main`).
- Enable **Settings → Pages → Source: GitHub Actions** to host automatically, or download the `asta-chamma-web-dist` artifact and upload its contents to `123pdfworld.com/astachamma/`.
- If hosting at the root domain instead of `/astachamma/`, set repository variable `VITE_BASE_PATH` to `/`.

## 4. Build & Release the Windows `.exe`

- Push a version tag to create a public GitHub Release with downloadable `.exe` files:

```bash
git tag v1.0.0
git push origin v1.0.0
```

- Or run **Actions → Build Windows Desktop (.exe)** manually and download `asta-chamma-windows-exe` from the workflow artifacts.
- The Web app automatically links its **Download .exe** button to your repository's latest GitHub Release.

## 5. Cross-Platform Subscription Note

The Android app mirrors Google Play Billing status to `userSessions/{uid}.premiumActive` for convenience. For production security across Web and Windows, add a Firebase Cloud Function to verify Google Play purchases (and optional web payment receipts) server-side.
