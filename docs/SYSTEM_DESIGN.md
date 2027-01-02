# Tokito: system design

How Tokito works as a whole, why it is built this way, and what it does when something fails. For the code map see [ARCHITECTURE.md](ARCHITECTURE.md), for cryptography [SECURITY.md](SECURITY.md), for figures measured on a phone [METRICS.md](METRICS.md).

## 1. The problem and the goals

Deadlines and scams reach people in India through the same place: the notifications of SMS, WhatsApp and mail, in English, Hindi, Telugu and mixtures of them. Tokito reads those notifications on the phone, turns commitments into tasks, and warns about scams before a link is opened.

| Goal | What it means in the design |
|---|---|
| Private | Messages, links, documents and chat are processed on the phone. No Tokito server sees them. |
| Works without internet | Every check and answer runs offline once the AI and voices are downloaded. |
| Quick enough to matter | A scam warning has to arrive before the person taps. |
| Three languages | Interface, voices, scam wording and task finding in English, Hindi and Telugu. |
| Small to install | The APK stays under 100 MB. Large models arrive afterwards. |

**Not goals:** replacing a bank's fraud desk, judging whether a site is honest in general, or answering like a large cloud model.

## 2. The system and its surroundings

```mermaid
flowchart LR
    subgraph Phone["The phone: everything that reads your data"]
        N[Notifications] --> T((Tokito))
        L[Tapped links] --> T
        Q[QR codes, shared text, documents, voice] --> T
        D[DNS lookups of all apps] --> T
        T --> A[Alerts, tasks, reminders, answers, speech]
    end
    HF[(Hugging Face<br/>AI and voice files)] -- "download once, checked by SHA-256" --> T
    T <-. "only if connected" .-> G[Gmail API]
    T <-. "only if signed in: encrypted backup" .-> S[(Supabase)]
    T <-. "only if paired: home network" .-> P[Laptop agent]
```

Solid arrows always apply. Dotted ones are off until the person turns them on.

| Leaves the phone | When | What the other side can read |
|---|---|---|
| Looking for an update | Once a day when the app opens, unless turned off | GitHub sees an ordinary request for the latest release. No content, no account, no identifier of ours. |
| Model and voice downloads | Once, when chosen | The usual download request. No content of yours. |
| Speech in Telugu, or another language your phone has no offline pack for | While listening in voice mode, with a notice on screen | Google's speech service on the phone may send the sound to Google. Google offers no offline pack for Telugu. |
| Mail | After connecting Gmail | Google already has it. Tokito talks to Google directly. |
| Backup | After signing in and setting a password | Encrypted data and the public parameters of the key derivation |
| Blocked sites | After pairing a laptop | The laptop learns which sites to block. Messages are encrypted and signed. |
| DNS lookups | With web protection on | Same DNS server as before. Tokito forwards, it does not add a third party. |

## 3. Main parts

```mermaid
flowchart TB
    subgraph In["Inputs"]
        NCS[NotificationCaptureService]
        LGA[LinkGuardActivity]
        SGA[ScanGuardActivity]
        DNS[DnsGuardService]
        MAIL[Email sync]
        ASK[Ask and voice mode]
    end
    subgraph Judge["Judging: small and always ready"]
        LC[LinkChecker<br/>rules, list, url.bin]
        PM[PhishModel<br/>msg.bin]
        PIG[PromptInjectionGuard]
        TR[Trace<br/>campaign graph]
    end
    subgraph Think["Understanding: loaded on demand"]
        EE[ExtractionEngine<br/>LiteRT-LM]
        LY[LAYA<br/>category and urgency]
        TTS[NeuralTts<br/>sherpa-onnx]
    end
    subgraph Keep["Storage, all encrypted"]
        DB[(Room + SQLCipher)]
        V[(Vault, Tink + Keystore)]
    end
    NCS --> LC & PM & PIG
    NCS --> LY --> EE
    LGA & SGA --> LC
    MAIL --> LC & PIG --> EE
    LC & PM --> TR
    ASK --> EE --> TTS
    EE & TR --> DB
    DNS --> HL[Offline phishing list]
    LC --> HL
```

The split matters. Judging a message costs a few megabytes and well under a millisecond per model, so it runs on every message. The language model needs hundreds of megabytes, so it is loaded when a message passed the cheap filter, and unloaded after a while or when Android asks for memory.

## 4. What happens to a message

```mermaid
sequenceDiagram
    participant App as Messaging app
    participant C as Capture service
    participant J as Link and message checks
    participant T as Trace
    participant F as Cheap filter
    participant M as Language model
    participant U as Person
    App->>C: notification
    C->>C: skip system apps, ongoing, duplicates
    C->>J: links and wording
    alt dangerous link or scam wording
        J->>U: warning
        J->>T: number, site, UPI ID
        T-->>U: "Scam campaign" when several share one
    end
    C->>C: text that gives orders to an AI stops here
    C->>F: a task word, a day or a time in three languages?
    F-->>C: no: done
    F->>M: yes: what, when, who, category, urgency as JSON
    M->>U: task, and a reminder when the time is clear
```

Design decisions in this path:

- **Warn first, understand later.** The scam checks finish before the language model is even considered, so a slow or missing model never delays a warning.
- **The cheap filter exists for the battery.** It lets through about 17% of 8,730 real everyday messages. It knows Hindi and Telugu in their own scripts; until 1.5.0 it did not, and dropped such tasks unseen.
- **Rules as a fallback.** Without a model, or when its reply is not valid JSON, `ruleBased` finds the common English and romanised cases.
- **Only identifiers are kept for campaigns.** Trace stores a phone number, site or UPI ID and a fingerprint of the message, not its text, and forgets them after 30 to 180 days.

## 5. Judging a link

```mermaid
flowchart TD
    A[Link] --> B{On the person's own blocklist?}
    B -- yes --> R[Not safe]
    B -- no --> C[Rules and offline list of 401,093 phishing hosts]
    C -- strong signs --> R
    C -- some signs --> Y[Be careful]
    C -- none --> D{Well-known site?<br/>Tranco top 50,000}
    D -- yes --> G[Looks safe]
    D -- no --> E[Trained model reads the address]
    E -- looks like phishing --> Y
    E -- does not --> G
```

- **The model may say "be careful", never "not safe".** A statistical guess must not block someone from a real site. Only rules that can be explained, or a listed host, do that.
- **Known sites skip the model.** A shared Drive or Maps link looks as random as a phishing one.
- **Every reason is shown** in plain words, and the part of the address that decides who owns the site stands out: `sbi.co.in.`**`kyc-verify-update.xyz`**.
- **The warning page** always keeps "Go back" in reach. Opening a dangerous link anyway is possible but sits at the end of the page, after the reasons.
- **Web protection** applies the same list to all apps through a local VPN that carries only DNS lookups. It sees names, not traffic.

## 6. Chat

```mermaid
flowchart LR
    Q[Question] --> C{A command?<br/>reminder, open app, torch}
    C -- yes --> DO[Do it]
    C -- no --> S{About stored things?<br/>calendar, reminders, tasks, notes}
    S -- yes --> READ[Read them from the phone]
    S -- no --> AI[The AI answers]
    AI --> OUT[Answer, streamed]
```

- **The AI writes the answers.** There are no stock replies. Lists of your own reminders, calendar and tasks are read from storage, because a model would invent entries; time and sums are computed for the same reason.
- **Facts for safety questions.** Questions about scams are answered by the AI from a short list of facts given along with the question, so that it does not make up a helpline number.
- **Limited memory.** The context is 3,072 tokens. `ChatContextManager` fits in the instructions, relevant notes and tasks, and as much of the chat as there is room for.

## 7. Models

| Job | Model | Size | Where |
|---|---|---|---|
| Find tasks, chat, pick tools | Qwen3.5-0.8B, [trained by us](https://huggingface.co/nandivardhandev/tokito-qwen3.5-0.8b), mixed 4/8-bit | 487 MB | Downloaded |
| Chat on strong phones, optional. Ours still finds the tasks, because Gemma invents more of them. | Gemma 4 E2B ("Plus") | 2.5 GB | Downloaded |
| Phishing links | Our own, one weight per piece of the address | 1 MB | In the app |
| Scam wording | Our own, one weight per word, word pair and piece | 0.3 MB | In the app |
| Category and urgency | Model2Vec with LAYA | 4 MB | In the app |
| English and Hindi speech | Supertonic 3 | 145 MB | Downloaded |
| Telugu speech | Piper te_IN-google | 77 MB | Downloaded |

```mermaid
flowchart LR
    D[Real and written messages] --> T[Train, Colab T4]
    T --> C[Convert to 4 bits, GitHub Actions]
    C --> E{Test that very file on 172 messages<br/>kept out of training}
    E -- better --> H[(Hugging Face)]
    E -- not better --> X[Keep the old one]
    H -- "commit and SHA-256 fixed in the app" --> P[Phone]
```

The converted file is what gets tested, because shrinking a model costs accuracy: the original noticed 7 of 9 Hindi tasks at full size and 2 of 9 after shrinking.

**Downloads** run in WorkManager. They survive a closed app and a lost connection, continue where they stopped, and get their final name only after the SHA-256 matched. After an update, the previous AI keeps working until the new one is complete, and is then deleted.

## 8. Data

| Table | Holds |
|---|---|
| `notifications` | Captured notifications, for finding duplicates. With "Keep message text" off, the text is not stored. |
| `events`, `tasks`, `reminders` | What was found, what to do, when to remind |
| `memories`, `user_profile` | What the person told Tokito |
| `chat_history` | Conversations |
| `personal_documents` | Index of the ID vault. The files are sealed separately. |
| `email_accounts`, `cached_emails` | Connected mail and its verdicts |
| `trace_items`, `trace_rules` | Campaign identifiers, and what the person blocked or cleared |
| `automation_history` | What Tokito did |

The database (Room, version 11) is encrypted with SQLCipher. Its random passphrase is sealed by a key in the Android Keystore that cannot leave the phone. Schema changes are migrations; nothing is dropped on update.

## 9. When something fails

| Failure | What happens |
|---|---|
| AI not downloaded | Scam checks, reminders and lists work. Chat says plainly that the AI is missing and where to get it. |
| AI crashes while loading | A marker left on disk shows it. After two failures it is not loaded again on its own, so the app cannot end up in a crash loop. |
| Android needs memory | The model is unloaded and loaded again at the next use |
| Model answers nonsense instead of JSON | The rules take over |
| Download interrupted or damaged | Continues, or is deleted and reported. A damaged file is never used. |
| Voice not downloaded | The phone's own speech reads aloud |
| Keystore key lost | The app offers a clean start instead of crashing |
| Backup password forgotten | The backup cannot be opened by anyone. This is stated before one is made. |

## 10. Threats considered

| Threat | Answer | What remains |
|---|---|---|
| Phishing link | List, rules, model, DNS block | A new site on a clean-looking domain can pass |
| Scam without a link | Wording model and campaigns | Calls are not covered |
| Message written to steer the AI | Stopped by patterns. The model can only return fields, it cannot act. | Chat input and documents are not screened |
| Someone else holding the phone | App lock, roles, screenshots blocked on sensitive pages | An unlocked phone without app lock |
| Stolen backup | Encrypted on the phone, key derived from the password | A weak password |
| Tampered model file | Exact commit and SHA-256 are part of the signed app | |
| False update | SHA-256, then Android's check of our signing key | A stolen signing key |
| Another app calling the link page | Accepts web links only | |

## 11. Building and releasing

`main` is tested on every push. A tag `vX.Y.Z` that matches `gradle.properties` builds the APK on GitHub, signs it with the release key from the repository's secrets, checks the signature, and publishes it with a checksum. See [RELEASING.md](RELEASING.md).

### Updates inside the app

```mermaid
flowchart LR
    O[App opens,<br/>at most once a day] --> G[Latest GitHub release]
    G -- newer --> C[Card on Today: what changed]
    C -- "Update tapped" --> D[Download, can continue after a break]
    D --> H{Size and SHA-256<br/>as GitHub states?}
    H -- no --> X[Deleted]
    H -- yes --> A[Android asks the person]
    A --> K{Signed with<br/>our key?}
    K -- no --> R[Refused by Android]
    K -- yes --> N[New version, data kept]
```

Nothing is downloaded or installed without a tap. The last check is Android's own: even a release placed on GitHub by someone else could not replace the app without our signing key. Google Play Protect may ask to scan a version it has not seen.

## 12. Trade-offs we accepted

- **A small model.** 0.8B parameters run on an ordinary phone and fit our purpose after training, but general answers are limited. Gemma is there for phones that can carry it.
- **A list that ages.** The phishing list is a snapshot, in exchange for never sending a link anywhere. Rules and model cover part of what is newer: 86% of listed phishing that our two-week-old list did not have.
- **Downloading after install.** The app is small, but complete only after a second download.
- **Few real Hindi and Telugu messages.** We found no public set with tasks in them, so those results rest on messages we wrote. This is the weakest point of our measurements.
