## 2.2 Class Descriptions

| Class Name | Type | Purpose / Responsibility |
|---|---|---|
| `User` | Abstract | Parent class for all users; holds shared identity fields and defines the behaviour that subclasses must provide |
| `Communicator` | Subclass of `User` | The person with a communication difficulty; the main app user who requests suggestions and saves phrases |
| `Supporter` | Subclass of `User` | A family member, friend or caregiver who can view profiles and help manage partners within granted permission |
| `CommunicationProfile` | Class | Stores one communicator's settings: communication style, practical needs, consent switch and call target |
| `ConversationPartner` | Class | Represents a person the communicator talks to, with their relationship/topic information |
| `Phrase` | Class | One saved sentence/phrase, including whether the communicator marked it for reuse |
| `Feedback` | Class | Records the communicator's decision (approve / edit / reject) about one AI-suggested sentence |
| `Suggestion` | Class | One candidate sentence offered to the communicator during a conversation |
| `Codes` | Class | Shared constant codes and labels used when records are written to file |
| `FileManager` | Class | The only writer of data files; keeps objects in plain arrays with counter variables, loads `data/*.txt` at startup and saves with a temp-file-then-move so data is never corrupted |
| `RecordCodec` | Class | Converts objects to text lines and back (the file format encoder/decoder used by `FileManager`) |
| `CommunicationRules` | Class | Shared business rules for consent, permission scope and confirmation (who is allowed to do what) |
| `FeedbackManager` | Class | Validates the communicator's approve/edit/reject choice before it is stored |
| `MemoryManager` | Class | Searches the consented phrase and feedback arrays for relevant examples to include in AI prompts |
| `SuggestionService` | Class | Validates AI candidate sentences; falls back to relevant saved phrases when the AI is unavailable |
| `OfflineSuggestions` | Class | Offline fallback layers that work with no internet and no AI, using saved phrases and the built-in library |
| `HybridEngine` | Class | The core hybrid engine that combines the offline layers with AI generation |
| `PhraseLibrary` | Class | The built-in offline library of safe everyday phrases |
| `EmergencyScreen` | Class | Offline cue matching for the urgent-help screen (shows help cues; does not dial or diagnose) |
| `IntentExpansion` | Class | Restricts optional V1 requests to ordinary, safe language without sensitive details |
| `OutputParser` | Class | Parses the AI's raw reply into structured suggestion objects |
| `Text` | Class | Text helper utilities (normalizing and matching strings) |
| `Language` | Enum | The supported interface languages (EN / MS / ZH) |
| `AIConfig` | Class | Reads the AI provider settings and API key from `config.txt` |
| `AIHelper` | Class | Sends requests to the AI service and returns the raw response |
| `AIResponseParser` | Class | Parses the raw AI text response into individual candidate sentences |
| `PromptBuilder` | Class | Builds the prompts (rules plus style examples) that are sent to the AI |
| `StyleExamples` | Class | A team-curated set of "keywords → natural sentence" example pairs so the AI copies the right tone |
| `GenerationRequest` | Class | The request object describing one AI generation call |
| `SemanticVerifier` | Class | Double-checks AI candidate sentences semantically (the V1 verifier protocol) |
| `MalaysianVocabulary` | Class | Reads the editorial vocabulary bank, kept separate from the offline safe-phrase library |
| `TranscriptRefinement` | Class | Refines a reviewed vocabulary span in a speech transcript without accepting arbitrary AI text |
| `GeminiTranscribe` | Class | Speech-to-text: sends a V1 recording to the Gemini ASR provider |
| `GeminiWav` | Class | Builds/validates the WAV audio format used by the speech-to-text call |
| `GeminiJson` | Class | Minimal JSON reading helpers for the Gemini provider replies |
| `TtsPronunciations` | Class | Text-to-speech pronunciation adjustments; never changes the text shown in the app |
| `V1Trace` | Class | Optional diagnostics for one loopback request, cleared when the reply is sent |
| `BrowserMain` | Class | Entry point of the web app: starts the HTTP server, serves the HTML/CSS/JS frontend and routes all `/api/*` requests, including origin security checks |
| `BrowserApp` | Class | The API dispatcher: takes each action name from the frontend (`suggest`, `word-add`, …) and runs it through the existing controller and domain objects |
| `BrowserForm` | Class | Reads and validates form fields from HTTP requests without a JSON dependency |
| `BrowserRecords` | Class | Handles the supplementary record fields from the browser; `FileManager` remains the only file writer |
| `BrowserHybridResponse` | Class | Formats the hybrid-engine result into the reply sent to the browser |
| `BrowserSpeech` | Class | Validates a V1 voice recording before handing it to the server-side speech provider |
| `BrowserTts` | Class | Validates one selected V1 sentence and passes it to the configured speaking voice |
| `BrowserV1` | Class | Implements the V1 speech-mode profile and review actions over the same Java storage |
| `Main` | Class | Entry point for the console version: loads the data files, wires the objects together and catches exceptions |
| `AppController` | Class | The main business orchestrator: all operations (add user, add partner, add word, …) with validation and the custom exceptions |
| `ConsoleMain` | Class | Starts the bonus console (text-menu) client |
| `ConsoleMenu` | Class | The interactive text-menu screens for the console client |
| `DemoData` | Class | Seeds the demo account so evaluators can try the app without signing up |
| `RequestSnapshot` | Class | A snapshot of one suggestion request, used by the approve/reject flow |
| `InvalidInputException` | Custom exception | Thrown for invalid input: empty fields, names too long, wrong permission, etc. |
| `StorageFullException` | Custom exception | Thrown when a storage array is full (e.g. `MAX_USERS` reached) |
| `AIServiceException` | Custom exception | Thrown when the AI provider call fails |
| `ReportGenerator` | Class | Builds and writes the downloadable report from only the user-selected confirmed phrases |
