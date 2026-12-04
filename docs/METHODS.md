# 3.2 Key Methods and Business Rules

The methods below are implemented in the current MyWords source. Their responsibilities are described with the boundaries between the HTML adapter, shared controller, and storage/logic classes made explicit.

| Method | What the current implementation does |
|---|---|
| `FileManager.saveUser(User)` | Validates the user and required fields, updates an existing ID or appends to `users[]`, and throws `StorageFullException` if the array is full. It calls `commit()` to save. If a file write fails, `commit()` restores the in-memory arrays and counters. The five core text files are written sequentially, so this is not a transaction across all files. |
| `FileManager.deletePartner(profileId, partnerId)` | Confirms the partner belongs to the supplied profile, removes that partner’s phrases and feedback, shifts the remaining partner records left, and commits the change. |
| `AppController.createPartner(actingUser, ...)` | Checks that the acting user belongs to the profile and `canEditProfile()` permits editing. A Communicator or an authorised Supporter can add a partner; an unauthorised Supporter cannot. It validates the context against `Codes.CONTEXTS` (`FAMILY`, `FRIENDS`, `HEALTHCARE`, `OTHERS`) and validates the partner name and tone. |
| `AppController.addSupporter(...)` / `setSupporterAuthorization(...)` | Allows only the Communicator associated with the profile to add a Supporter or change that Supporter’s authorisation. A Supporter cannot grant themselves permission. |
| `AppController.updateProfileSettings(...)` | Allows the Communicator or an authorised Supporter associated with the profile to edit the language style and preferred tone. Both text fields are optional and limited to 120 characters. If saving fails, the method restores the old values on the profile object. |
| `AppController.requestSuggestions(RequestSnapshot)` | Rechecks the active profile/partner session and AI-sharing consent captured for the request. If consent is off, it uses the offline fallback. If `AIHelper` throws `AIServiceException`, it also uses the fallback, which may combine matching saved phrases, built-in phrases, and a sentence formed from the keywords. Other declared input, file, or storage exceptions can still be returned to the caller. |
| `SuggestionService.savedPhraseFallback(...)` | Returns up to three saved phrases that share keywords with the request, ranked by overlap and recency. The caller supplies the profile/partner-scoped phrases; this method itself does not select records by profile or partner. It does not call `keepOnTopic`. |
| `SuggestionService.isValidCandidateSet(candidates)` / `keepOnTopic(texts, keywords)` | These are separate helpers. `isValidCandidateSet` checks that there are one to three non-empty, valid, distinct sentences; it has no production call site in the current source. `AIHelper` calls `keepOnTopic` on parsed AI text: if some candidates overlap with the keywords, it can drop candidates with no overlap; if none overlap, it keeps them, since they may be translations. This word-overlap heuristic cannot prove a sentence preserves the intended meaning. |
| `FeedbackManager.createDecision(...)` / `createFeedback(...)` | `createDecision` accepts `APPROVE`, `EDIT`, `REJECT`, and `NONE_OF_THESE`; it throws `IllegalArgumentException` when values or required text/reasons are invalid. `EDIT` requires fresh confirmation of the edited text, and `REJECT` requires a non-`NONE` reason. The `createFeedback` adapter catches that exception and reports it as `InvalidInputException` to its caller. |
| `FeedbackManager.maySaveConfirmedPhrase(...)` | This helper returns whether storage is allowed and the decision can become a confirmed phrase. A fresh confirmation is required; an approved candidate or freshly confirmed edit can become a phrase, while rejection and `NONE_OF_THESE` cannot. AI reuse remains a separate consent field. It has no production call site in the current source. |
| `MemoryManager.selectPhrases(...)` / `selectFeedback(...)` | Filters the supplied records by explicit AI-reuse consent, matching context, valid content, and keyword overlap; returns up to three phrases and two feedback records. `AppController` obtains the candidate arrays for the active profile and partner before calling these methods. |
| `BrowserApp` and `BrowserMain` | `BrowserApp` handles browser actions and delegates relevant work to Java classes. Protected actions require a browser session; `BrowserMain` checks the request origin. The browser and Scanner interfaces do not route every action through identical code paths, but they share the Java backend and core data files. |
| `FileManager.loadAll()` | Reads the five core files into new arrays, installs them temporarily for cross-record validation, and restores the prior arrays if validation fails. A missing core file is treated as having no records. `browser.txt` has separate load/save methods; `ai_log.txt` is not loaded by `loadAll()`. |

## Source excerpts

**Permission check used for profile editing** (`AppController.canEdit`):

```java
    private boolean canEdit(User actingUser, String profileId)
    {
        if (actingUser == null || profileId == null)
        {
            return false;
        }
        boolean sameProfile = profileId.equals(actingUser.getProfileId());
        return sameProfile && actingUser.canEditProfile();
    }
```

The call to `actingUser.canEditProfile()` uses the `User` reference and invokes the concrete subclass implementation. `Communicator` and `Supporter` therefore produce different permission results.

**Phrase storage decision** (`FeedbackManager.maySaveConfirmedPhrase`):

```java
    public boolean maySaveConfirmedPhrase(Feedback feedback, boolean freshConfirmation,
                                          boolean allowPhraseStorage) {
        return allowPhraseStorage
                && CommunicationRules.mayBecomeConfirmedPhrase(feedback, freshConfirmation);
    }
```

This helper checks whether the decision and confirmation permit a phrase to be stored. The separate `allowAIReuse` flag controls whether an eligible record may later be used as an AI example.

