# MyWords — Class Map

A one-page guide to what every class in `src/mywords/` is for. Everything lives under `src/mywords/`, grouped into nine packages.

**How it all flows, in one sentence:** the browser (`browser.js`) POSTs to `/api/<action>` → `BrowserMain` routes it → `BrowserApp` dispatches → `AppController`/`logic`/`hybrid` do the business rules → `FileManager` persists to `data/*.txt` → the result goes back as the HTTP response.

## `model/` — the data objects (things that get stored)

| Class | What it is |
|---|---|
| `User` | **Abstract** parent class for all users — this is our inheritance hierarchy |
| `Communicator` | Subclass of `User` — the person with a communication difficulty (the main app user) |
| `Supporter` | Subclass of `User` — family/friend/caregiver who can view and help |
| `CommunicationProfile` | A communicator's settings: style, needs, consent, call target |
| `ConversationPartner` | A person the communicator talks to (with topic/relationship info) |
| `Phrase` | One saved sentence/phrase, with reuse flag |
| `Feedback` | A communicator's decision about an AI-suggested sentence (approve/edit/reject) |
| `Suggestion` | One candidate sentence offered to the user |
| `Codes` | Shared constant codes/labels used across records |

## `storage/` — file I/O (the "save and reload" requirement)

| Class | What it is |
|---|---|
| `FileManager` | The only writer of data files. Holds the plain arrays (`User[]`, `Phrase[]`, …), loads `data/*.txt` at startup (`loadAll()`), saves with a temp-file-then-move so a crash never corrupts data |
| `RecordCodec` | Converts objects ↔ text lines (the file format encoder/decoder) |

## `logic/` — business rules

| Class | What it is |
|---|---|
| `CommunicationRules` | Shared consent, permission-scope, and confirmation rules (who may do what) |
| `FeedbackManager` | Validates the communicator's approve/edit/reject choice on AI suggestions |
| `MemoryManager` | Searches consented phrase/feedback arrays for relevant examples to give the AI |
| `SuggestionService` | Validates AI candidates; falls back to saved phrases when AI is unavailable |
| `OfflineSuggestions` | Offline fallback layers — works with no internet and no AI |

## `hybrid/` — the offline "hybrid" communication engine

| Class | What it is |
|---|---|
| `HybridEngine` | The core engine combining offline layers + AI |
| `PhraseLibrary` | The built-in offline safe-phrase library |
| `EmergencyScreen` | Offline matching for the urgent-help screen (no dialing, just cues) |
| `IntentExpansion` | Filters V1 optional requests to safe, ordinary language |
| `OutputParser` | Parses the AI's reply into structured suggestions |
| `Text` | Text utilities (normalizing, matching) |
| `Language` | Enum of supported languages (EN/MS/ZH) |

## `ai/` — everything that talks to the AI provider

| Class | What it is |
|---|---|
| `AIConfig` | Reads API keys/settings from `config.txt` |
| `AIHelper` | Sends requests to the AI service |
| `AIResponseParser` | Parses raw AI text responses |
| `PromptBuilder` | Builds the prompts (rules + style examples) sent to the AI |
| `StyleExamples` | Curated "keywords → natural sentence" example pairs so the AI copies the right tone |
| `GenerationRequest` | The request object describing one AI generation call |
| `SemanticVerifier` | Double-checks AI candidates semantically (the V1 verifier protocol) |
| `MalaysianVocabulary` | Reads the editorial vocabulary bank (separate from the offline phrase library) |
| `TranscriptRefinement` | Refines speech transcripts without accepting arbitrary AI text |
| `GeminiTranscribe` / `GeminiWav` / `GeminiJson` | Speech-to-text (Gemini ASR) and its WAV/JSON helpers |
| `TtsPronunciations` | Text-to-speech pronunciation tweaks (never changes displayed text) |
| `V1Trace` | Optional debug diagnostics for one request |

## `web/` — the bridge between browser frontend and Java backend

| Class | What it is |
|---|---|
| `BrowserMain` | **The entry point of the web app.** Starts the HTTP server, serves `MyWords.html`/`mywords.css`/`browser.js`, and routes `/api/*` requests. Also handles security (origin checks) |
| `BrowserApp` | The dispatcher: takes each API action name (`suggest`, `word-add`, …) and runs it through the existing controller and domain objects |
| `BrowserForm` | Reads/validates form fields from requests (no JSON dependency) |
| `BrowserRecords` | Handles the supplementary record fields (FileManager still writes all files) |
| `BrowserHybridResponse` | Formats the hybrid-engine result into the reply sent to the browser |
| `BrowserSpeech` | Validates a V1 voice recording before passing it to the speech provider |
| `BrowserTts` | Validates one chosen sentence and passes it to the speaking voice |
| `BrowserV1` | The V1 (speech) profile and review actions over the same storage |

## `app/` — application entry points and orchestration

| Class | What it is |
|---|---|
| `Main` | Entry point for the console version: loads files, wires everything, catches exceptions |
| `AppController` | The main business orchestrator — all the operations (add user, add partner, add word, etc.) with validation and custom exceptions |
| `ConsoleMain` / `ConsoleMenu` | The text-menu interface (bonus console client) |
| `DemoData` | Seeds the demo account so evaluators can try it without signing up |
| `RequestSnapshot` | A snapshot of one suggestion request (used for the approve/reject flow) |

## `exception/` — custom exceptions

| Class | Thrown when |
|---|---|
| `InvalidInputException` | Bad input: empty fields, names too long, wrong permission, etc. |
| `StorageFullException` | An array is full (e.g., `MAX_USERS` reached) |
| `AIServiceException` | The AI provider call fails |

## `ui/`

| Class | What it is |
|---|---|
| `ReportGenerator` | Builds and writes the downloadable report from user-selected confirmed phrases |
