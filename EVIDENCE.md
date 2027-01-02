# Evidence

Proof of what was built and how it was checked. Every figure comes from a command run in this repository, on the date given with it, or from a file committed to it. Speed, memory and accuracy are in [docs/METRICS.md](docs/METRICS.md), the design in [docs/SYSTEM_DESIGN.md](docs/SYSTEM_DESIGN.md). Commands are listed so each result can be reproduced.

## Project

| Item | Value |
|---|---|
| App | Tokito, an on-device AI assistant and security sentry for Android |
| Version | `tokito.versionName` in `gradle.properties` |
| Application ID | `com.teamtokito.tokito` |
| SDK levels | minSdk 26, targetSdk 36, compileSdk 37 |
| Repository | https://github.com/NandiVardhan2007/Tokito |
| Releases | https://github.com/NandiVardhan2007/Tokito/releases |
| History | Started afresh on 1 January 2027. Release tags from `v1.1.0` on keep the earlier commits. |
| Documentation | [`docs/HWA26-46U4_docs.pdf`](docs/HWA26-46U4_docs.pdf), plus `docs/ARCHITECTURE.md`, `SECURITY.md`, `SETUP.md`, `RELEASING.md`, `PHASE2.md` |

## Test results

### Android unit tests

```powershell
./gradlew :app:testDebugUnitTest
```

Result on 2 January 2027: **217 tests, 0 failures, 0 errors.**

Instrumented tests live in `app/src/androidTest` (`AppLockAndDataIntegrityTest`, `DbEncryptionTest`, `AppDatabaseRestoreTest`, `EntryTest`, `QwenProbeTest`). They need an emulator or device. `VerdictDeviceTest` and `VoiceDeviceTest` passed on an emulator on 1 January 2027; the others were not run for this document.

### Laptop agent tests

```powershell
cd agent
npm test
```

Result: **28 tests, 28 passed, 0 failed.** Line coverage 94.96%, branch coverage 87.35%, function coverage 93.79%.

Suites: `api`, `e2e`, `net`, `qr`, `r3`, `r4`, `units` in `agent/test/`. They cover role checks (403), rate limiting (429), input validation, hash-chained audit log tamper detection, password hashing, token expiry, hosts-file blocking, and the one-time pairing QR.

### Scam-model accuracy

Trained and measured on 2027-01-02, on real messages and links only; the numbers are in `app/src/main/assets/models/phish/metrics.json`, and `ml/README.md` shows how to repeat it.

| Model | Test size | Recall | False-positive rate | What was held out |
|---|---|---|---|---|
| Links, model alone | 57,820 | 80.3% of new phishing | 0.46% of honest pages | Whole sites; phishing sites absent from the older link list |
| Messages, Indian | 6,083 | 79.4% of reported scams | 0.85% | Messages that share most of their words are held out together |
| Messages, rest of the world | 15,730 | 71.8% | 0.36% | The same |
| Everyday alerts and scams written for the test | 581 | 64 of 130 scams | 3 of 451, 24 if a stranger had sent them | Everything; never trained on |

On its own training data the message model catches 87.8% of the Indian scams and the link model 82.5% of the phishing, so neither has learnt its examples by heart. 1.5.5 caught 41.6% of the same Indian scams. The 89.2% published before counted hundreds of near-copies of one scam.

**The link check without the offline list** (rules and model) on 2,352 links to new phishing sites and 18,979 honest pages, none used in training: it warned on 81.6% of the phishing, 1.4% of crawled pages, 0.7% of home pages, 0.2% of Indian pages and 1.0% of pages on free hosting.

**Text aimed at the AI:** the previous guard model stopped 18.5% of 2,500 real everyday SMS. The patterns that replaced it stop 0 of 6,349.

**Voices**, as misheard by Whisper large-v3-turbo on two or three sentences each: Hindi 1% (before: 4 to 6%), English 0 to 2% (before: 6%), Telugu 11 to 13% (before: 7 to 21%). Small samples; they measure clarity, not how natural a voice sounds.

None of these are results on live traffic.

## Security measures present in the code

| Measure | Where |
|---|---|
| Room database encrypted with SQLCipher (AES-256), passphrase sealed in the Vault | `db/DbEncryption.kt`, `security/Vault.kt` |
| Documents sealed with Tink AES256_GCM in Android Keystore | `security/Vault.kt`, `documents/IdentityStore.kt` |
| Biometric gate and `FLAG_SECURE` on sensitive screens | `security/AppLock.kt` |
| Client-side backup encryption: PBKDF2-HMAC-SHA256, 600,000 iterations, AES-GCM STREAM in 1 MiB chunks | `backup/BackupCrypto.kt` |
| Offline phishing list, about 390,000 hosts (snapshot 2026-12-18), binary-searched on SHA-256 prefixes | `security/ThreatHostList.kt`, `assets/security/threat-hosts.bin` |
| Phone to laptop sync: libsodium `crypto_kx`, XChaCha20-Poly1305, Ed25519 signatures, replay and stale-message rejection | `sync/SyncCrypto.kt`, `agent/src/sodium.js` |
| Agent: bcrypt cost 12, 15-minute JWTs, rotating refresh tokens, per-endpoint rate limits, hash-chained audit log | `agent/src/crypto.js`, `ratelimit.js`, `audit.js` |

## Code-quality checks

Run on 20 December 2026.

- **Compiler warnings.** The Kotlin compile of the app's main sources reported 6 warnings. Two were fixed (an unnecessary safe call and a redundant `Unit`). The other four are deprecation notices from Android and Compose APIs.
- **Dead code removed.** Declarations that were referenced nowhere were deleted: 34 Kotlin functions, properties and constants, one vendored class file (`CanvasBackdrop.kt`), 216 unused imports, and in the agent two unused AES-GCM helper functions and 8 unused exports. The app tests (175) and agent tests (28) pass after the removal, and the debug APK builds.
- **Unused resources removed.** 64 unused string entries across the English, Hindi and Telugu files, plus one unused drawable.
- **Compatibility fix.** `PackageInfo.longVersionCode` needs API 28 while the app supports API 26. It now goes through `PackageInfoCompat`.
- **Documentation corrected.** README, `docs/SETUP.md` and `docs/ARCHITECTURE.md` were brought in line with version 1.3.8 and the actual cipher used for sync.
- **Android Lint** (`./gradlew :app:lintDebug`) still reports findings that were not changed in this pass: Compose guidance about reading `LocalContext`, `UseKtx` suggestions, spelling and plural suggestions, an `AppLinkUrlError` on the OAuth redirect (a custom scheme with no host, by design), and a deprecated `startActivityAndCollapse` call in the Quick Settings tile. Lint does not pass cleanly.

## Screenshots

56 screenshots captured from an emulator and a physical phone are in `store-shots/raw/`. A selection is shown in Appendix A of the documentation PDF.

## Release history

| Version | Date | Commit |
|---|---|---|
| 1.1.0 | 2026-12-06 | a7b7a89 |
| 1.1.1 | 2026-12-19 | 1418208 |
| 1.1.2 | 2026-12-19 | 9e850a6 |
| 1.2.0 | 2026-12-19 | a8f82e4 |
| 1.2.1 | 2026-12-19 | 8e2ecf7 |
| 1.3.0 | 2026-12-19 | 7965454 |
| 1.3.1 | 2026-12-19 | d609925 |
| 1.3.2 | 2026-12-19 | be92cbb |
| 1.3.3 | 2026-12-19 | eeec5b0 |
| 1.3.4 | 2026-12-20 | 3d22a85 |
| 1.3.5 | 2026-12-20 | 7279cb6 |
| 1.3.6 | 2026-12-20 | 6dbc6c6 |
| 1.3.7 | 2026-12-20 | a981352 |
| 1.3.8 | 2026-12-20 | a28c262 |
| 1.4.0 | 2026-12-23 | 509db5d |
| 1.5.0 | 2027-01-01 | 82acf62 |

These commits are reachable through their tags.

## Not covered here

- The instrumented tests were not run, and no cloud sign-in, Google sign-in or backup round trip was tested against a live Supabase project.
- What has not been measured is listed at the end of [docs/METRICS.md](docs/METRICS.md).
