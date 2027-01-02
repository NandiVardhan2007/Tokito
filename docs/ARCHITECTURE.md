# Tokito Architecture

Where things are in the code. For how and why, start with [SYSTEM_DESIGN.md](SYSTEM_DESIGN.md).

Tokito is an on-device Android personal assistant and security sentry (API 26+) built with Jetpack Compose, Room, TFLite, LiteRT-LM, and Google Tink, paired with an optional zero-knowledge encrypted backup service.

## Repository Layout

```text
Tokito/
├── app/                         Android application (Kotlin, Jetpack Compose, Room)
│   └── src/main/
│       ├── assets/models/       Bundled Model2Vec weights and the two scam models
│       └── java/com/teamtokito/tokito/
│           ├── MainActivity.kt  Compose host, TokitoNavHost, VoiceUiHolder, AppMenuActions
│           ├── TokitoApp.kt     Async database, ModelCatalog, embedder, and LLM warmup
│           ├── account/         Supabase session (SessionManager.kt) and backup storage client (Backend.kt)
│           ├── automation/      Action registry/executor, app launcher, intent dispatcher, reminders
│           ├── backup/          Client-side STREAM AES-GCM crypto and backup orchestration
│           ├── db/              Room AppDatabase (v11), entities, and DAOs
│           ├── documents/       OCR document intake, IdParser (Verhoeff), encrypted IdentityStore
│           ├── models/          ModelCatalog (which language model is in use), Downloads (fetches models and voices after install), LAYA
│           ├── security/        LinkScanner, LinkChecker, LinkGuardActivity, PromptInjectionGuard, Vault, AppLock
│           ├── services/        NotificationCaptureService, ExtractionEngine, ImportanceScorer, TtsEngine, Autofill
│           ├── ui/              Compose screens, shared components, tab bar, voice mode, theme
│           │   ├── components/  Space and buttons (Design), Pastels (swirl cards, verdict burst), TokitoLogo (the spirit), LargeTitleScaffold, InsetList, AppMenu, VoiceMode
│           │   ├── screens/     TodayScreen, AskScreen, LibraryScreen, RemindersScreen, TraceScreen, ProtectionScreen, SettingsScreen, onboarding, splash and more
│           │   ├── settings/    ProfileScreen, DocumentViewerScreen
│           │   └── theme/       TokitoColors (dark and light, and the five pastels), TokitoThemeConfig, Type, Theme
│           ├── update/          Updates: looks for, downloads, checks and hands over new versions
│           └── vision/          VisualContextExtractor for camera OCR queries
└── docs/                        Project architecture, security, and setup documentation
```

## On-Device Notification & AI Pipeline

1. **Capture & Deduplication**: `NotificationCaptureService` listens for incoming notifications, ignores system/self packages, hashes `(packageName, text)` via `DeduplicationEngine`, and records unique notifications in Room (`notifications` table).
2. **Security Screening**:
   - URLs in notifications are scanned locally by `LinkScanner`; dangerous links trigger `LinkGuardNotifier`.
   - `PromptInjectionGuard` stops text that gives orders to an AI.
   - `PhishModel` scores the wording (`msg.bin`; what a company, an app or a saved contact sends must score higher than a stranger's message) and any link that looks clean to the rules (`url.bin`). `trace/` then links scams that share a number, site or UPI ID.
3. **Filtering & Extraction**:
   - `NotificationFilter` gates non-actionable messages before inference.
   - `LayaDecisionEngine` answers category, urgency and threat questions from example messages (compared by Model2Vec meaning) plus exact word cues, with conformal prediction sets. `LayaAccuracyTest` measures it on labelled messages.
   - `ExtractionEngine` extracts structured tasks (`what`, `when`, `who`, `category`, `urgency`) via our trained Qwen 3.5 0.8B (mixed 4/8-bit) model, run by LiteRT-LM or the built-in `ruleBased` extractor.
   - `ImportanceScorer` ranks actionable items and persists `CapturedEvent` and `Task` rows.

## UI and voice

- **Navigation & Predictive Back (`TokitoNavHost`)**:
  - Uses explicit `enter`, `exit`, `popEnter`, `popExit`, `predictivePopEnterTransition`, and `predictivePopExitTransition` cubic-bezier glides with `sizeTransform = { null }`, avoiding `DefaultNavTransitions` page-shrinking (`scaleOut`) on system back presses.
  - Sub-screens use `NavHostController.safePopFrom(entry)` and rely directly on `NavHost`'s back stack handler instead of nested `BackHandler` overrides.
- **Look**:
  - `LargeTitleScaffold` is the frame of every screen: round buttons, a large title that moves into the top bar on scroll, and the page glow (`pageGlow`). Tabs show the profile menu on the left, pushed screens a back button.
  - `PastelCard` and `PastelGrid` draw the swirl cards in code, so they are sharp at any size. `insetSection` lists rows as separate rounded cards.
  - `TokitoSpirit` draws the mark with live eyes for the splash, the chat greeting and voice mode.
  - `ContrastTest` checks every text colour on pages, cards and pastels at 4.5:1 or better.
- **Voice**:
  - `SpeechInput` listens with the phone's on-device recognizer where the language has one, and otherwise says that Android's own service is used. `Speaker` reads aloud with the downloaded voice (`NeuralTts`), or the phone's (`TtsEngine`) until then; one Man/Woman choice covers both.
- **Startup Warmup & Memory Management**:
  - `TokitoApp.onCreate` asynchronously warms Room, `ModelCatalog`, `Model2VecEmbedder`, and `ExtractionEngine` off the main thread, and `onTrimMemory` unloads inference weights at `ComponentCallbacks2.TRIM_MEMORY_BACKGROUND`.

## Identity Vault & Autofill

- `DocumentIntake` reads images or PDFs via ML Kit `TextRecognition` and `IdParser` (including Verhoeff checksum validation for Aadhaar numbers).
- `Vault` seals documents and `IdentityStore` (`identity.bin`) with Google Tink `AES256_GCM` backed by Android Keystore.
- `TokitoAutofillService` + `AutofillUnlockActivity` gate credential release behind `AppLock` (`BiometricPrompt`).

## Zero-Knowledge Backup

- `BackupManager` checkpoints the Room database (`AppDatabase.checkpointWal`), bundles it with decrypted `Vault` entries into a ZIP, and encrypts it with `BackupCrypto` (`PBKDF2-HMAC-SHA256` + `STREAM AES-GCM` in 1 MiB chunks).
- `Backend` uploads the `.chtb` ciphertext to the private Supabase Storage bucket `backups` (`<uid>/b.bin`) with public KDF metadata beside it (`<uid>/m.json`).

## Phase 2 additions

- `sync/` (phone) and `agent/` (laptop): pairing by QR, mDNS discovery (`_tokito._tcp`), XChaCha20-Poly1305 messages with Ed25519-signed envelopes,
  replay protection (nonce and timestamp), blocked domains written to the laptop's hosts file in the same request.
- `security/Rbac.kt`, `AuditLog.kt`, `Privacy.kt`, `ThreatReview.kt`: roles, an audit trail of hashed targets, a switch that
  keeps message text off the phone, and the false-positive review with trusted and blocked senders and the messages a user marked as no scam.
- `ml/` and `app/src/main/assets/models/phish/`: the two TFLite models, their training code and measured results.
- `ui/AppLanguage.kt` and `ui/T.kt`: the language switch (English, Telugu, Hindi) and a string lookup that works anywhere.
