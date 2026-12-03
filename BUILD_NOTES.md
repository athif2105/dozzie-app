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
- **2 Dec:** Circle to translate works end to end on a real phone.
  Freehand circle drawn over a frozen screenshot, crop mapped back to the exact pixels, sent to a protected `POST /ask`
  on my backend, answered by an ILMU model and shown in a result card (original text, English, what it means).
  Fixed a screen freeze (ANR) caused by heavy image work on the main thread.
  Backend `/ask`: sign-in required, image validation and downscaling, per-user rate limits, caching, friendly error handling,
  and a parser that never shows raw JSON to the user. Tests: 18 passing on the backend, 15 more on Android for the ask client.
  Sign-in refresh was seen working on the real phone (401, refresh, retry, 200).
- **2 Dec, model findings (tested on real Tamil, Malay/Indonesian and Bengali posts):**
  `ilmu-vision-v1.3` invented Tamil text on a sharp, correct crop (also in the ILMU Playground, so not a bug in my code).
  `ilmu-glm-5.3-flash` read the same image correctly, so the app uses it for images and follow-ups.
  The prompt tells the model to only transcribe visible text, never invent words, and say when text is unclear.
  It also told Indonesian from Malay on one post. Bengali is best-effort only (I can't verify it).
  `reasoning_effort` is set to low (this model can't turn reasoning off). Typical answer time is 10 to 17 seconds.
- **2 Dec, first real use:** my mum tried it on my phone and circled a Tamil post herself (a news headline about a Zurich study).
  Next: install on her own phone and watch her use it without my help.

## Tool notes
This file records where I used a tool other than ILMUcode, what I was trying to do, and why.

- **1 Dec: Claude Code, Android and backend sign-in (Google sign-in, tokens, refresh, sign-out).**
  What: replace the fake "logged in" flag with real Google sign-in verified by the backend, with
  short-lived access tokens, refresh tokens, auto-refresh on 401 and a real sign-out.
  Why Claude Code: this work was already in progress in a native Kotlin/Compose project and its
  existing Claude Code session, before I started using ILMUcode. Not an ILMUcode limitation.
- **1 Dec: Claude Code, cont.** Real Google sign-in verified on a physical phone; debug bypass removed; onboarding resumes after closing.
- **1 Dec: Claude Code, UI.** Quick-action chip row in the chat overlay, profile email, photo and first name. Same reason: existing native Android session.
- **2 Dec: Claude Code, circle capture, crop and result card (Android).** Freehand circle, crop mapping, preview, loading and error screens,
  result card, and the fix for the screen freeze. Same reason: the existing native Android session.
- **2 Dec: Claude Code, backend `/ask` endpoint.** What: the protected endpoint that sends the cropped image to an ILMU model.
  Why Claude Code and not ILMUcode: this was my first day with ILMUcode and the endpoint sits next to the working sign-in code,
  so I chose the tool I already knew rather than risk breaking it. This was my choice, not something ILMUcode failed at.
  I installed the ILMUcode desktop app, signed in, opened the backend project and picked a model, but did not send it a task yet.
- **2 Dec: ILMU models inside the product (API, not a coding tool).** The backend calls `ilmu-glm-5.3-flash` through the
  ILMU OpenAI-compatible API (`https://api.ilmu.ai/v1`). The key lives only in the backend `.env`, never in the app.
- **ILMUcode so far (2 Dec):** not used for code yet. Plan: use it for lower-risk jobs (README, landing page, deployment config)
  and record here what worked or didn't.

## Template for new entries
- **[date]: [tool].** What I was trying to do. What the tool did or couldn't do. Why I used another tool.
