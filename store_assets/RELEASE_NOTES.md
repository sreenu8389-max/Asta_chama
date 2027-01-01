# Asta Chamma — Release Notes (v24.0)

## Google Play Console — "What's New" (Ready to Paste · Under 500 Characters)

```text
• Colored Path Highlight: Transparent path ribbon, chevrons & step highlights in each player's coin color across Easy, Medium & Hard boards.
• Hard Silver Board Fix: Restored the missing embossed 'X' safe-house mark so all 28 safe houses match the Gold board.
• Quota & Stability Fix: Reduced cloud reads/writes with lazy online sync, fixed the profile name prompt loop, plus Live Top 10 Leaderboards & message-only chat.
```

---

## Full Release Notes (GitHub / Web / Windows PC / Android)

### Bug Fixes
- **Firestore Quota Exhausted Fix:** Converted eager startup listeners into lazy online-only sync (offline play now uses zero database reads/writes), cached confirmed display names and FCM tokens locally, lowered leaderboard and announcement read limits, allowed session bootstrap retries after transient failures, and prevented the profile name popup from looping when quota errors occur.
- **Hard Level (9×9) Silver Board Safe-House Marking:** Restored the missing embossed `X` cross marking on safe house `(row 8, col 4)` (2nd row from bottom, 4th column from left) across Android and Web so all 28 safe houses match the Gold board and engine rules.
- **Hard Level (9×9 Pedda Asta Chamma) Inner-House Entry Fix:** Fixed a bug where rolling a bonus score followed by `7` on a later turn could reuse a stale kill-cancel snapshot and reset a player's inner-ring unlock—leaving the first pawn inside while forcing remaining outer-ring pawns to keep revolving. Once you capture an opponent pawn (and any pawn enters the inner rings), all remaining pawns (and your teammate in 2×2 mode) now stay reliably unlocked.

### Improvements & New Features
- **Player-Colored Path Highlight:** Added a transparent highlight in each active player's exact coin color along their full travel path—with directional chevrons, outer-ring loop vs. inner-gate indicators, and stronger step trails for upcoming legal moves—across Easy 5×5, Medium 5×5, and Hard 9×9 boards on Android and Web.
- **Live Top 10 Leaderboards + Your Rank:** Leaderboards across Android, Web, and Windows PC now show the live Top 10 players in each category (**Lifetime, Year, Month, Week, Day**) plus a dedicated **Your Rank** badge and row if you are outside the Top 10.
- **Text Messages Only (No Microphone Permission):** Disabled live voice chat and removed `RECORD_AUDIO` / `MODIFY_AUDIO_SETTINGS` permissions to make online matches lighter, faster, and more reliable at scale—while keeping instant in-match text messages and quick replies active.
- **Cinematic 3D Capture Effects:** Upgraded capture animations with dynamic weapon strikes, zoom effects, and sound effects (plus interactive Three.js 3D capture scenes & Armory on Web/Windows PC).

