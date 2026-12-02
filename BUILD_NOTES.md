# Build notes: Dozzie (ILMUcode: Jom Bina)

Team: The Unpaid Interns (solo builder: Athif)
Product: Dozzie, an Android companion app. Circle something on your screen and Dozzie reads and translates it.
Who it's for: my mum. She watches Tamil and Malay reels and posts, and has to ask me to read and translate the written text on screen for her. Dozzie lets her circle that text and read it in English herself.

## Starting point (before build week, 1 Dec)
Dozzie already existed as an Android app (Kotlin, Jetpack Compose) with a floating animal companion, settings,
mini-games and a basic FastAPI chat backend. Commits for build week start on 1 Dec.

## Build log
- **1 Dec:** Real Google sign-in verified by my own FastAPI backend (nonce, audience and signature checks), users stored in PostgreSQL.
  Short-lived access tokens, refresh tokens, auto-refresh on 401, real sign-out. Debug bypass removed.
  Onboarding resumes where the user left off (pet picker). Profile email, photo and first name shown from the Google account.
  Added a "Circle to translate" quick-action chip above the chat input (capture and circle come next).
  Unit tests: 35 on Android, 4 on the backend.

## Tool notes
This file records where I used a tool other than ILMUcode, what I was trying to do, and why.

- **1 Dec: Claude Code, Android and backend sign-in (Google sign-in, tokens, refresh, sign-out).**
  What: replace the fake "logged in" flag with real Google sign-in verified by the backend, with
  short-lived access tokens, refresh tokens, auto-refresh on 401 and a real sign-out.
  Why Claude Code: this work was already in progress in a native Kotlin/Compose project and its
  existing Claude Code session, before I started using ILMUcode. Not an ILMUcode limitation.
- **1 Dec: Claude Code, cont.** Real Google sign-in verified on a physical phone; debug bypass removed; onboarding resumes after closing.
- **1 Dec: Claude Code, UI.** Quick-action chip row in the chat overlay, profile email, photo and first name. Same reason: existing native Android session.
- **ILMUcode so far (1 Dec):** not used yet. Plan: try ILMUcode first for the landing page, backend
  deployment, the translate endpoint and the README, and record here what worked or didn't.

## Template for new entries
- **[date]: [tool].** What I was trying to do. What the tool did or couldn't do. Why I used another tool.
