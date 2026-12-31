# RISHI NOTES v5.1 — Android source

## v5.5: build and setup
1. Open this folder in Android Studio (JDK 17, Android SDK 35). No Gradle wrapper is bundled: use Gradle 8.9, or run `gradle wrapper --gradle-version 8.9` once.
2. `gradle testDebugUnitTest`, then `gradle assembleDebug`. APK: `app/build/outputs/apk/debug/`. Or push to GitHub and use the included "Build NEET OS APK" workflow.
3. Backend: `cd backend && node --test test.mjs`, then set the secrets from `.env.example` on your host and run `node server.mjs`.
4. In the app: Tools → Alarm & JARVIS reminders.

This version has not been compiled for Android or tested on a device. See `docs/FEATURE_REPORT.md`, `docs/TESTING_CHECKLIST.md`, `docs/DIAGRAM_COVERAGE_TRACKER.csv` and `CHANGELOG_v5.5.md`. Sections below may describe earlier versions.

RISHI NOTES is being developed as an all-in-one NEET study operating system. The existing Routine and NEET JARVIS / AI Tutor modules are preserved alongside Home, Study, Books/Notes, DPP/Mock and Analytics.

## Open/build
Open this project folder in Android Studio with Android SDK and Gradle installed. This archive is editable Android source, not a ready-to-install APK. Build and test the APK in Android Studio before installing it.

## Main navigation
Routine · Home · Study · Plan · Tools · JARVIS. Study Tools includes Smart Revision (1/3/7/15/30-day checkpoints), Mistake Notebook, PYQ Bank, NCERT Biology Practice, Formula & Reaction starter cards, DPP Coverage Audit, subject/chapter analytics, active-recall flashcards generated from the existing question bank, and an 84-day study-activity heatmap.

## v4.6 changes
- Chapter-level attempts and accuracy are recorded by the quiz engine; Analytics surfaces the lowest-accuracy chapters first.
- Active Recall cards use existing bank questions and explanations. They are not a separately authored or verified flashcard curriculum.
- The 84-day heatmap counts dates with recorded quiz attempts; it does not claim to measure total study time.
- Imported question sets are checked for four options, valid answer index, non-empty question and explanation before import.
- Debug signing credentials are no longer bundled; Android Studio/Gradle manages debug signing. Add a private release signing config only in your local secure build setup.
- Version metadata: 4.6 / versionCode 29.

## Backend setup
Copy `backend/.env.example` to `backend/.env` on your own machine and add your own API key. Do not share or commit `.env`. The JARVIS screen uses the configured backend URL and `/chat` endpoint, and now includes a `/health` connection check. JARVIS includes camera/gallery image attachment, Android speech-to-text input, chat history, and optional ElevenLabs speech output. Speech output requires the backend voice secrets; image and chat features require a reachable Gemini backend.

## Content limitations
See `CONTENT_STATUS.md` for checked counts and remaining work. The 20-unique-question-per-topic target, full sourced PYQ library, exact NCERT line mapping and several advanced AI/offline features are still outstanding.


## v4.7 UI update
- Renamed the dedicated AI Tutor navigation destination to **JARVIS**.
- Gave the JARVIS screen a separate dark navy/cyan interface and distinct chat bubbles.
- Kept **Study → Books & Notes** as the existing independent notes experience. Notes content and recall tools are not merged into the AI chat.
- Existing Routine, Home, Study, Plan, Tools, Books & Notes, and AI chat capabilities remain in the project.

## v4.8 JARVIS chat refresh
- JARVIS now opens as one continuous ChatGPT-style chat; visible Teacher/Companion/Examiner and humour mode selectors have been removed.
- Automatic context-aware assistant behaviour remains in the backend. Desi Hinglish and Extra Dark playful roast style are defaults, while serious/emotional situations should still be handled sensitively.
- Added Android speech-to-text input, retained camera/gallery image attachment and spoken replies, and added quick prompt chips plus keyboard Send action.
- New Chat archives the current conversation; a Recent Chats panel restores saved conversations. Up to 40 chat sessions and 60 messages per session are retained locally.
- Backend URL and connection test remain under Settings. Camera/gallery, speech-to-text, and ElevenLabs speech output depend on Android device support and backend credentials.

## Books & Notes (v5.0)
The Books & Notes screen includes concept cards with an NCERT-aligned key-point slide and a separate Hinglish explanation slide, examples, NEET traps, memory hooks, persistent colour highlights, and recall cards. A bundled `NEET_Master_Notes_Class11_12_All_Subjects.pdf` is also available from the top of Books & Notes and covers concise Class XI/XII revision material across Biology, Physics and Chemistry. The notes are original paraphrases, not verbatim NCERT reproduction; exact textbook page/line mapping must be verified against the official edition used by the learner.


## v5.1 NCERT source & verification workflow
- Added an in-app link to the official NCERT textbook portal from Books & Notes.
- Renamed the misleading “NCERT PAGE” slide label to “NCERT CONCEPT”; the notes are paraphrased concepts, not page scans or verified quotations.
- Added `docs/NCERT_Verification_Tracker.csv` with one row per existing topic note (chapter + key concept). Every row is explicitly marked `NOT VERIFIED` until checked against the exact official textbook reprint and page/section recorded.
- No NCERT textbook PDFs or copyrighted textbook chapters are bundled; the app links learners to NCERT's official portal.
- Android version metadata updated to 5.1 / versionCode 33.

- Added a structural question-bank audit at `docs/Question_Bank_Audit.csv`; it flags incomplete option sets and repeated stems without inventing distractors or changing answers.


## v5.2 product polish & seller-readiness groundwork
- Refined the main background to a warmer ivory surface and removed the hard-coded learner name from the Home greeting.
- Removed the misleading fixed `10h planned` metric; the card now prompts the learner to set a target rather than showing an invented plan value.
- Added basic per-IP in-memory request limits for JARVIS chat and optional speech, plus no-store and basic response security headers. Configure `CHAT_RATE_LIMIT` and `SPEECH_RATE_LIMIT` in the host environment. These controls are prototype safeguards only: they reset on restart, are not distributed, and do not replace authentication, WAF/abuse monitoring or per-account quotas.
- Added draft Privacy Policy and Terms templates, a commercial release gate checklist, and a content/licence register. These are templates/checklists, not legal approval or proof of commercial rights.
- Version metadata: 5.2 / versionCode 34.

## Commercial status — NOT YET READY TO SELL
This is still an Android source project, not a signed release APK/AAB. Build and real-device QA, content and answer verification, commercial rights clearance, privacy/legal review, public-backend authentication and production monitoring, customer support, and any paid billing/entitlement flow remain launch blockers. Do not advertise verified PYQs or exact NCERT page mapping until independently sourced and reviewed. See `SELLER_RELEASE_CHECKLIST.md`, `PRIVACY_POLICY_TEMPLATE.md`, `TERMS_OF_USE_TEMPLATE.md` and `docs/CONTENT_LICENSE_REGISTER.csv`.


## v5.3 JARVIS preservation
The JARVIS backend AI instructions and Gemini model default have been restored from the archived v4.5 roast backend. The Android `AiTutor.kt` screen/client was left unchanged. Only basic request-rate safeguards and response headers wrap the restored backend; they do not alter its AI prompt or response behaviour. These safeguards are prototype-level, not production-grade authentication or abuse prevention. Version metadata: 5.3 / versionCode 35.


## v5.4 Diagram & Explanation
- Added a dedicated **Diagram & Explanation** area inside Books & Notes (no new bottom-navigation tab).
- Includes original schematic learning aids for Biology (plant cell, heart, nephron), Physics (convex lens), and Chemistry (methane geometry, Daniell cell).
- Each lesson includes a chapter mapping, label-by-label Hinglish explanations, NEET high-yield notes, a label visibility toggle, and an active-recall question.
- These are simplified original schematics, not exact NCERT textbook reproductions or a complete diagram syllabus. Students should cross-check detailed structures and exceptions against the prescribed NCERT edition.
- JARVIS UI and backend files are unchanged in this update.
- Version metadata: 5.4 / versionCode 36.
