# RISHI NOTES / NEET-OS — implementation status

## Preserved existing modules
- Daily Routine screen and its locally persisted task-completion ticks.
- NEET JARVIS / AI Tutor screen, Teacher / Doubt / Examiner modes, backend URL setting and chat API connection flow.
- Home dashboard, Study chapter catalogue, Books/Notes, Plan/DPP/Mock flow and Analytics.
- Existing local question-attempt tracking and mistake collection.

## Added in this update
- Product branding updated to **RISHI NOTES** with the tagline **LEARN • UNDERSTAND • REMEMBER**.
- White / ivory surface palette with navy typography and muted-gold accent, while retaining the single app shell and bottom navigation.
- New **Study Tools** destination in the existing navigation; Analytics remains available inside Tools.
- **Smart Revision**: reads topics already added to the Study Plan and surfaces 1, 3, 7, 15 and 30-day checkpoints. Completed checkpoints are saved locally.
- **Mistake Notebook**: displays questions already recorded as incorrect by the existing quiz engine and lets the learner mark them revised.
- **PYQ Bank**: exposes questions tagged `pyq` in the bundled bank and states the current count; no unverified questions are relabelled as PYQs.
- **NCERT Biology Practice**: opens available Biology bank questions. It is explicitly not represented as exact line-by-line NCERT mapping.
- **Formula & Reaction Bank**: small starter revision cards for common Physics/Chemistry/Biology facts.
- **DPP Coverage Audit**: compares each topic in the topic catalogue with matching question rows and shows progress against the requested 20-question target.
- Launcher label changed to RISHI NOTES; Android version metadata raised to 2.8 / versionCode 18.

## Existing content counts checked from bundled JSON
- 91 chapter records: Biology 34, Physics 29, Chemistry 28.
- 212 listed topic labels.
- 1,186 question rows in the current bundled bank.
- Current question types: 1,174 `dpp` and 12 `neet`; there are currently **0 rows tagged `pyq`**. The PYQ screen therefore starts empty until sourced PYQs are added.

## Accuracy and completion limits
- The 1,060 added DPP starter rows are wording variants based on matched note facts, not 1,060 independently authored concepts.
- The requested 20 unique, reviewed MCQs per topic (5 easy, 10 medium, 5 hard) are not yet complete. The DPP Coverage Audit shows the current per-topic counts.
- Current question data has incomplete option sets: 350 questions have 4 options, 212 have 3, 212 have 2 and 412 have only 1. These have not been padded with invented distractors.
- Notes' NCERT anchor uses paraphrased, NCERT-aligned concept lines, not verbatim textbook passages or verified page/line citations.
- Voice assistant, image doubt solver, AI study coach, push notifications, cloud sync, full offline PDF annotation, rank prediction and complete chapter-wise formula/reaction database remain future implementation tasks.
- Android APK build and device testing have not been completed in this environment because Gradle and Android SDK are not installed and no Gradle wrapper is included. Open the project in Android Studio to build and test.

## Security
- The distributable project intentionally excludes `backend/.env` because the source archive contained a credential. Configure secrets locally from `backend/.env.example` and rotate any previously exposed key. Never distribute `.env`.


## v3.2 update (2026-12-30)
- Added a JARVIS **Test backend connection** control using `/health`; it reports whether the backend is reachable and whether a Gemini key is configured, without exposing the key.
- Backend health response now reports chat configuration and selected model. Invalid JSON is handled as a client error, and Gemini requests have a bounded timeout.
- Android version metadata updated to 3.2 (versionCode 20).
- Voice UI and speech integration were intentionally not changed.
- This update is source-only; APK compilation/device validation still requires Android Studio/SDK and a real configured backend.
