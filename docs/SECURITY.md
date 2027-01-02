# Security Model & Cryptography

Tokito is designed around local-first processing: notifications, documents, and AI inference stay on the device. The network is used for the one-time download of the AI and voices, a daily look for a newer release on GitHub (can be turned off), and, if the user turns them on, for encrypted backups, Gmail and laptop sync. Links, QR codes, documents and typed chat are never sent anywhere. Speech is recognized on the phone where Android has an offline pack; there is none for Telugu, so Google's speech service may then use the internet, and the app says so.

## On-Device Data Protection

- **Hardware-Backed Vault (`Vault.kt`)**:
  - Uses Google Tink `AES256_GCM` with keys managed in Android Keystore (`android-keystore://`).
  - Document files and `IdentityStore` (`identity.bin`) are sealed with Associated Authenticated Data (AAD) bound to each filename.
- **Biometric Gate & Screen Shield (`AppLock.kt`)**:
  - Sensitive screens (`ProfileScreen`, `DocumentViewerScreen`) and `TokitoAutofillService` require `BiometricPrompt` authentication and apply `WindowManager.LayoutParams.FLAG_SECURE` via `SecureScreen()` to block screenshots and recent-apps previews.
  - `IdentityStore` is invalidated when the app backgrounds (`ON_STOP`).

## Link & Message Threat Detection

- **Local URL Hygiene (`LinkScanner.kt`)**:
  - Runs offline at 0 ms network latency: detects `@` userinfo tricks, raw IP hosts, punycode/IDN homographs, Levenshtein brand typosquatting, and `upi://collect` requests, brand names glued into longer domains, and sign-in pages hosted on open publishing sites.
- **Offline threat list (`ThreatHostList.kt`)**:
  - A snapshot of known phishing hosts (Phishing.Database, 401,093 hosts, January 2027) ships in `assets/security/threat-hosts.bin` as sorted 8-byte SHA-256 prefixes and is checked with a binary search. No link is ever sent to any server. Rebuild it with `node scripts/build-threat-hosts.js <list.txt>`; it is a snapshot, so the heuristics above still judge every link alone. Well-known companies (`LinkScanner.isTrusted`, which includes every bank under `bank.in`) are never treated as listed: the public list holds `l.instagram.com`, which every link in Instagram passes through.
- **Prompt Injection & Scam Vectors**:
  - `PromptInjectionGuard` looks for text that gives orders to an AI in captured notifications and mail before LLM extraction. It does not yet screen email bodies, chat input or documents.
  - `EmailThreatScanner` scores each inbox message (failed SPF/DKIM/DMARC, forged display names, links whose text and target differ, dangerous links, scam wording) and `EmailThreatNotifier` alerts on likely phishing. Only inbox mail is judged.
  - `PhishModel` scores incoming text with the trained message model (`msg.bin`). A message that may come from a stranger is flagged from a score of 0.8: in SMS and WhatsApp one whose sender is shown as a number, in other chat and mail apps any. A registered company sender, a saved contact or an app speaking for itself is flagged only from 0.97, so a scam sent from a friend's stolen account or a misused company sender can be missed; its links are still checked.

## Zero-Knowledge Encrypted Backup (`BackupCrypto.kt`)

- **Key Derivation**: `PBKDF2-HMAC-SHA256` with `600,000` iterations and a 16-byte random salt.
- **Stream Encryption**: `AES-GCM` in 1 MiB chunks (`STREAM` construction) with a random 7-byte nonce prefix, per-chunk counter, and final-chunk flag to prevent chunk reordering, dropping, or truncation.
- **Server Blindness**: The backup password and derived key never leave the device. Supabase Storage holds only ciphertext and public KDF parameters (`formatVersion`, `kdf`, `kdfIterations`, `kdfSalt`, `sha256`). The device name is not uploaded.

## Known Boundaries

- **Backup access**: `Backend.kt` sends the signed-in user's Supabase access token. Storage policies (`docs/supabase-storage.sql`) allow each user only their own folder. The session itself is sealed in the Vault and excluded from backups.
- **Android Keystore Scope**: `BackupManager` excludes `backup-key.bin` from backup archives so a restored device keeps its own backup key, while `Vault` files are re-encrypted under the backup master password during transit.
- **Database encryption**: the whole Room database (cached mail, captured notifications, chat, tasks) is encrypted with SQLCipher (AES-256). The passphrase is random and sealed in the Vault, so the file is unreadable off this phone. The assistant's custom prompt is kept in the Vault; plain preferences hold only settings (theme, toggles), the account id and one-use mail sign-in state. Message, reminder and question text is not written to the system log. An existing plain database is converted on first start after the update, checked table by table, and the plain copy is overwritten and deleted. If conversion fails the app keeps the plain database and retries next start. Backups carry a plain copy protected by the backup password; the database key is never backed up.
- **Language model and voices**: downloaded after install from fixed addresses. The exact commit, size and SHA-256 of every file are part of the signed app; a file that does not match is deleted and never loaded. Nothing about the person is sent.
