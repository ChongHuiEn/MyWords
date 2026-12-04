# 1.2 Objectives

1. **Support sentence construction from keywords.** Offer candidate sentences based on a Communicator’s keywords, including Malaysian slang and rojak phrasing. AI may return one to three candidates; the offline flow can combine saved phrases, built-in phrases, and the Communicator’s own keywords.

2. **Keep the Communicator in control.** Let the Communicator review a suggestion and choose to use it, edit it, reject it, or continue without a suggestion. The app does not automatically select or send a candidate.

3. **Personalise suggestions with confirmed wording.** Use relevant saved phrases and permitted feedback for the same profile and conversation context. These examples are retrieved for a request; MyWords does not train or fine-tune an AI model.

4. **Respect privacy and separate consent choices.** Keep AI sharing, saving a confirmed phrase or feedback, and allowing a record to be reused as an AI example as distinct choices. Provide controls to review or delete learned records and personal words.

5. **Persist and validate application data.** Store application records in local `.txt` files through Java `FileManager`, using fixed-size arrays with counters, input and file validation, and custom exceptions for invalid input, storage limits, and AI-service failures.
