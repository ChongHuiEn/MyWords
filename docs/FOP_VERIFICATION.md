# Academic candidate verification

The lecturer’s Part A §2 on PDF p. 1 requires Java business logic, storage, file I/O and exception handling with a connected GUI. Part A §4 on p. 2 requires plain arrays with counters, custom exceptions, valid text files and restart restoration. Part A §5 on p. 2 requires source, data and launch instructions. The FOP repair branch leaves the public build and its data intact. The browser handles the UI, native device APIs, and fixed Quick say and direct speech on an already loaded page during loss of Java.

| Requirement | Production implementation | Review evidence |
|---|---|---|
| A §2, A §4 durable data | `BrowserApp.perform` → `V17Data` → `BrowserRecords` → `FileManager`. The active GUI uses `v17-state`, `v17-settings`, `v17-save`, `v17-recent` and `v17-word-*`. | `V17PersistenceChecks` writes and reads physical records in separate JVMs. |
| A §2, selection and retry | `v1-suggest` in managed mode, `V17Phrases`, `V17Turn`, `v17-dismiss` and `v17-language`. | `V17BusinessChecks` tests the dispatcher and rule class. |
| A §2, contact policy | `v17-contacts` returns the ordered, capped Java contact plan, next recipients and countdown. `partner-add` and `call-target` validate updates. | `V17PersistenceChecks` changes and restores main contact and verifies cap, deletion and guest isolation. |
| A §4, contact deletion and consent failures | Java stages the contact and its browser metadata together. A repeated deletion can clear scoped metadata from an older partial write. The browser pauses a scope immediately, retries uncommitted withdrawals and guards against delayed settings responses in other tabs. | `V17ContactDeletionChecks` covers primary and secondary deletion, failed writes, reload, retry and legacy remnants. `V17ConsentWriteChecks` verifies committed flags, reload and guest resumption after a failed write. The Chrome test holds and releases an older settings response to verify it cannot restore sharing. |
| A §4 restart and exceptions | `FileManager.writeCoreFiles` stages all core files before replacing them and attempts rollback on publish failure. `BrowserMain` catches custom form and storage errors. | `WriteFailureChecks` obstructs the last file, checks the earlier files and reloads. |

## Files and identity

All files are UTF-8. The new rows use the existing escaped `#MyWords|1|BROWSER` format and ten fields per row. Examples below are schematic. Each row uses the guest profile ID. FileManager is the only application writer.

| Row kind | Populated fields following kind, profile ID and record ID |
|---|---|
| `V17_SETTINGS` | Display name, gender, skin, hair, hair colour, four flags (AI, online voice, glasses, introduction completed), then `locale:size:aiRevision:voiceRevision`. Rows from earlier candidates using `locale:size` load with both revisions initially set to `0`. |
| `V17_WORD` | Term and optional meaning. The empty marker records a deliberately empty dictionary. |
| `V17_SAVED` | Explicitly saved sentence. |
| `V17_RECENT` | Sentence selected for playback. Java caps and deduplicates the list. |
| `PARTNER`, `CALL`, `V1_GUEST` | Existing metadata, selected primary contact and hashed guest links. The contact name itself remains in `partners.txt`. |

The candidate does not make older localStorage entries authoritative or upload them automatically. It also does not delete those entries. V17's Saved, Recent and My words never become AI prompt examples. Java still honors separately granted reuse for partner-scoped records. A normal **Not right** is a temporary decision and is not automatically remembered as learning. Voice and AI switches apply to separate provider paths.

Each V17 consent change submits the Java revision last seen for that scope. Java saves the flag and advances that scope's revision together on withdrawal, even if the flag was already off. Older or missing revisions return HTTP 409. Failed writes preserve the committed flag and revision. The browser retries a pending withdrawal using its original revision. If Java has since acknowledged a new grant, another explicit withdrawal is needed. A new grant also requires an explicit action with the latest revision.

## Independent test

Use Java 17 or later and Node 22 or later. The following uses an isolated directory. Run from the extracted project root.

```sh
check=$(mktemp -d)
find src tests -name '*.java' -print0 | xargs -0 javac --release 17 -encoding UTF-8 -d "$check"
mkdir -p "$check/mywords/hybrid"
cp src/mywords/hybrid/phrases.psv "$check/mywords/hybrid/"
fixture=$(mktemp -d)
java -cp "$check" mywords.web.V17PersistenceChecks write "$fixture"
java -cp "$check" mywords.web.V17PersistenceChecks reload "$fixture"
java -cp "$check" mywords.web.V17BusinessChecks
java -cp "$check" mywords.web.V17ContactDeletionChecks
java -cp "$check" mywords.web.V17ConsentWriteChecks
java -cp "$check" mywords.web.V17ConsentOrderChecks
java -cp "$check" mywords.storage.WriteFailureChecks
node --test tests/v1-playback.test.mjs tests/v1-services.test.mjs
```

For the real GUI HTTP and restart test, make the Playwright module available to Node, followed by:

```sh
node tests/v17-gui-restart.mjs
```

On non-macOS systems set `CHROME` to the Chrome executable. Set `MYWORDS_PLAYWRIGHT` to the Playwright module entry point if it is installed outside the project. Set `MYWORDS_TEST_PORT` to an unused port if 18741 is unavailable. The harness stops its own JVM, uses a new browser context and transfers only the fictional authorized cookie to that context. It exercises welcome localization, consent disclosure, turn-specific dismissal, validation feedback, and recovery from failed contact and consent writes. Calls and SMS are intercepted. Device playback is checked at the browser speech API. The harness uses the offline Java configuration and observes provider-bound browser requests during failed withdrawal. Live provider acceptance is a separate check.

Existing historical V1 Chrome tests are retained. Their selectors and view expectations predate this layout, and they are not acceptance evidence for V17. The written repair report tracks which checks actually ran.
