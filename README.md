# MyWords — Let Me Finish My Sentence

MyWords is a student communication-aid prototype for a fictional demonstration. It turns typed words into reviewable sentence suggestions and supports saved phrases, offline use, and spoken playback. It is not clinically validated.

## Submission version

The source baseline selected for these submission updates is GitHub `main` at **`6b6b15f36aef2691ffb722a348fc0a5b18782e97`** (8 December 2026, MYT). The fixes in this working copy are not committed yet, so the final submission commit will have a newer hash. The earlier [`V1_FEATURE_FREEZE.md`](docs/V1_FEATURE_FREEZE.md) describes a different historical build (`ac43b1a`); its results must not be presented as tests of this current version. See [`REPORT_GUIDE.md`](docs/REPORT_GUIDE.md) for the current packaging and report checklist.

## Run V1 locally

Requirements: Java 17 or newer and PowerShell on Windows, or a POSIX shell on macOS/Linux. From the repository root:

```powershell
.\run-v1.ps1 -Offline
```

```sh
./run-v1.sh --offline
```

Keep the terminal open, then open [http://127.0.0.1:18120/](http://127.0.0.1:18120/) in Chrome or Edge. Select **Try Demo** and use **Type** to try fictional keywords. The offline mode does not require an API key or internet connection. Use **Saved by you** sentences offline; V1 stores those in this browser's local storage. Clearing browser data removes them.

## Run the Java checks

See the reproduction commands in [`V1_TEST_REPORT.md`](docs/V1_TEST_REPORT.md) and [`TEAM_HANDBOOK.md`](docs/TEAM_HANDBOOK.md). Automated checks use fictional data and local test servers; they do not prove clinical safety or successful live provider access.

## Privacy and known limits

- The V1 phrasebook saved from the browser is kept in that browser and is available offline. It is not sent as an AI example.
- Java feedback is also stored locally. V1-created rejection feedback has AI reuse disabled. The backend can include only separately AI-reuse-permitted Java records in a consented online prompt; there is no V1 control to enable that per-record permission.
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
