# MyWords — Let Me Finish My Sentence

MyWords is a student communication-aid prototype for a fictional demonstration. It turns typed words into reviewable sentence suggestions and supports saved phrases, offline use, and spoken playback. It is not clinically validated.

## Submission version

This academic candidate is based on GitHub main `f1f232a9f978a89383f3a94f27489c18b4e0383d`. See [FOP verification](docs/FOP_VERIFICATION.md) for the repaired routes, file formats and restart test. The source ZIP includes fictional seed data and a `SUBMISSION_VERSION.txt` manifest. The older freeze and presentation materials describe earlier revisions.

## Run V1 locally

Requirements: Java 17 or newer and PowerShell on Windows, or a POSIX shell on macOS/Linux. From the repository root:

```powershell
.\run-v1.ps1 -Offline
```

```sh
./run-v1.sh --offline
```

Keep the terminal open, then open [http://127.0.0.1:18120/](http://127.0.0.1:18120/) in Chrome or Edge. Complete the introduction with fictional details, then use **Type**. Offline mode needs a running local Java server and works without an API key or internet. The browser can still speak your own words and show fixed Quick say phrases during a Java outage if the page is already open and device speech is available.

## Run the Java checks

See the reproduction commands in [`V1_TEST_REPORT.md`](docs/V1_TEST_REPORT.md) and [`TEAM_HANDBOOK.md`](docs/TEAM_HANDBOOK.md). Automated checks use fictional data and local test servers; they do not prove clinical safety or successful live provider access.

## Privacy and known limits

- V17 saves the phrasebook, recent sentences, vocabulary, avatar, settings and guest linkage in Java-managed text files under `data/v1/`. The guest cookie identifies those records. Clearing the cookie loses access to that guest. The browser does not upload records from older browser storage automatically.
- If turning off AI or online voice fails to save, this browser pauses that scope and shows that the withdrawal is pending. It retries after reconnect or reload. The browser keeps a denial marker for that guest until they explicitly turn the scope back on, so a delayed response in another tab cannot re-enable sharing. Java stores and enforces the committed permissions. AI candidates offered for display are recorded in the server's text log. Turning a setting off cannot recall a request already sent.
- The V17 **Not right** action changes only the current Java turn. Separately remembered Java feedback is stored in text files and has AI reuse disabled by default. The backend can include only separately AI-reuse-permitted Java records in a consented online prompt; there is no V1 control to enable that per-record permission.
- Talk depends on Gemini access and microphone permission. The last recorded live Talk attempt returned HTTP 429, so successful live Talk is not established. The current-main checks and device status are listed in the report evidence.
- No physical phone or tablet was available for acceptance testing; device microphone, speaker, and mobile-browser checks are not claimed as passed.

Use fictional names and speech only. Never commit `config.txt`, API keys, or private `data/` files. Read [`AGENTS.md`](AGENTS.md) and [`TEAM_HANDBOOK.md`](docs/TEAM_HANDBOOK.md) before changing code.

## Project and evidence

- [Current team handbook](docs/TEAM_HANDBOOK.md)
- [Privacy behavior](docs/PRIVACY.md)
- [V1 integration details](docs/V1_INTEGRATION.md)
- [Historical V1 freeze record](docs/V1_FEATURE_FREEZE.md)
- [Test report and limitations](docs/V1_TEST_REPORT.md)
- [Submission checklist](docs/REPORT_GUIDE.md)
