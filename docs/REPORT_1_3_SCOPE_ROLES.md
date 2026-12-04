# 1.3 Scope and User Roles

## User roles

| Role | Who they are | What they can do |
|---|---|---|
| **Communicator** | The person with expressive aphasia who uses MyWords | Use the HTML interface to choose a conversation partner, enter keywords by typing, pictures, or browser speech recognition, review sentence suggestions, and decide whether to use, edit, or reject them. The Communicator can manage profile preferences, partners, saved phrases, personal words, AI-sharing consent, and selected confirmed-phrase exports. |
| **Supporter** | A family member or carer linked to a communication profile | In the Java user model and Scanner flow, participate in the communication workflow and help edit profile settings or conversation partners only when authorised. A Supporter cannot change AI-sharing consent or add or authorise another Supporter. The current browser accounts represent Communicators. |

A Supporter’s authorisation is an application rule, not secure authentication. A Supporter must not grant AI-sharing consent or silently confirm a sentence on the Communicator’s behalf.

## Screens and interface scope

The HTML interface includes account and profile screens; Home with Call, Pictures, and Type paths; keyword listening and entry; candidate review and editing; read-aloud; people and call-target management; the My MyWords dashboard; and controls for saved phrases, feedback, personal words, privacy, language, voice, and display preferences. Browser speech recognition and read-aloud depend on browser and device support. A separate Scanner menu is available in Java and uses the same core controller and data files.

## Main business rules

1. **Suggestions remain choices.** AI may return one to three sentences. When AI sharing is off or AI is unavailable, the offline flow can combine matching saved phrases, built-in phrases, and a sentence formed from the entered keywords; this flow can offer up to four choices. No candidate is preselected or sent automatically.
2. **The Communicator reviews the wording.** A candidate is only a possibility. The Communicator may use it, edit it, reject it with a reason, or choose not to use any option. The system’s healthcare prompts are designed to avoid adding details that were not supplied; the prototype is not a clinical tool.
3. **Keep records in context.** Saved phrases and feedback are associated with a profile, partner, and context. Matching for another conversation uses that conversation’s records rather than unrelated profile or partner records.
4. **Consent choices are separate.** AI sharing is profile-level and off for a new profile. Saving a phrase or feedback and allowing that record to be reused as an AI example are separate choices. Only the Communicator can change AI-sharing consent; only the Communicator can add or authorise a Supporter.
5. **Supporter editing is limited.** An authorised Supporter may edit the linked profile’s settings and partners. An unauthorised Supporter cannot make those changes.
6. **Manual and offline paths remain available.** The Communicator can enter their own words, and saved phrases and built-in phrases can be offered without contacting the AI service.
7. **Storage errors are reported.** Java validates inputs and file records, enforces fixed-array capacities, and reports invalid input, storage limits, and file or AI-service errors. Individual files use a temporary-file replacement process; saving the full data set is not an all-files transaction.
