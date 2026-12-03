# MyWords V1 interaction refinement

## Taps before and after

| Journey | Mandatory taps with permissions already granted |
| --- | --- |
| Reported earlier Talk journey | **5**. Talk → Stop talking → Find sentences → select a sentence → Speak. |
| Checked-out V1 baseline at `05eea1f` | **3** for a clean Talk transcript. This build already advanced usable speech and spoke from Talk result cards. Typed local results still needed selection followed by Speak. |
| Refined Talk journey | **3**. Talk → Stop talking → tap the intended sentence. |
| Refined typed local journey | **3** including entry into Type. Type → Find sentences → tap the intended sentence. Typing is counted separately. The baseline used **4** taps. |

First-use microphone disclosure and browser permission still apply. Online sentence generation has a separate prompt when local assistance is insufficient. Unusable recordings stay editable, with Talk again and Quick Needs available.

## State and recovery

| State | What the communicator sees or can do |
| --- | --- |
| Home | The whole rounded Talk button has a soft outline that expands by 8–10 pixels over two 2.7-second cycles. It stops on interaction and is absent in reduced motion. |
| Pressed | Buttons acknowledge presses with the existing short shrink and release. |
| Recording | The waveform starts at the MediaRecorder start event and ends on Stop. Brief pauses leave recording active. |
| Transcribing | A short status and dots replace the waveform. Cancel is a separate target, so a second tap at the Stop location leaves processing running. |
| Finding sentences | The existing Java Hybrid pipeline processes the words. Edit and Talk again offer a way out of a pending request. |
| Suggestions ready | Up to three speaker cards appear together. The Heard row opens transcript editing, regeneration, and direct playback of original or edited words. |
| Speaking | The selected card is highlighted. The speaker icon animates after playback starts. Stop audio is available during preparation and playback. Another sentence interrupts the active one. |
| Completed or failed | The chosen card stays visible. Tap it again to repeat. A failed playback leaves the words available on screen and offers Retry audio. |
| Rejected | Not right is separate from playback. Undo restores the card and reverses its remembered effect when applicable. Optional feedback still needs explicit permission to be remembered. |

Try again sends the same submitted words through the existing pipeline. It hides dismissed matches for those words during the visit, including differences in case, spacing and terminal full stops. When the offline phrasebook has no distinct match, the screen points to editing or recording again immediately. Online retries remain bounded at two. A failed retry keeps the prior cards and Undo. Talk again starts a fresh recording.

## Call for attention

The local Web Audio pattern plays a softly ramped pair of tones around 523 and 698 Hz, pauses, then repeats once. It runs for about 2.15 seconds. The control shows when it is active and becomes Stop call. Speech playback and the call sound interrupt one another to avoid competing audio.

[Whole-button ripple captured in Chrome](media/v1-talk-ripple.gif)

## Verification

- **Offline browser and mocked media.** Chrome exercised actual MediaRecorder events and one non-empty recording with a stubbed ASR reply, then used the running Java app to produce local suggestions. Speech synthesis callbacks were stubbed for deterministic keyboard playback, switching, stop, completion, failure and retry checks. The attention chime used real Web Audio start, stop and completion callbacks.
- **Live provider.** Chrome MediaRecorder recorded a synthetic Malay speech stream. Java sent it to live ILMU ASR and automatically returned local suggestions. An independent fictional typed request used live ILMU generation after the communicator opted in.
- **Java.** Eleven suites passed after compiling all Java and test sources with `--release 17`. The HTTP suites cover offline phrases, consent, stored rejection and Undo, profile persistence, cancellation, and ASR validation.
- **Responsive.** Chrome checked 320, 390, 430, 768 and 1,440 CSS-pixel widths across the homepage and result checks. Narrow results were exercised with dark mode, largest Malay text, reduced motion, and 44-pixel result targets. The browser inspector found zero failures and the same five homepage style advisories before and after.
- **Physical testing pending.** Phone and tablet speaker audibility, silent mode, microphone behavior, and assistive technology on physical devices still need checking. Synthetic speech does not establish performance with natural speech or people with aphasia.

Run `./run-v1.sh --offline 18163`, then use `node tests/v1-ux-browser.mjs http://127.0.0.1:18163` with Node 22+ and Chrome. Set `CHROME` if Chrome is installed at a different location. `node --test tests/v1-services.test.mjs` runs the service unit tests. For a live provider check, start V1 with `--ilmu` and set `MYWORDS_UX_RECORDING` to a short synthetic Malay WAV of “Saya nak minum air” with trailing silence.

The change is in the V1 browser UI and local audio service. Java API signatures, provider configuration, Hybrid + ILMU, Offline Intelligence, Check the Rejection, personalization storage, and saved phrases use the existing implementation. The separate online TTS preview depends on the pending TTS changes in the original checkout. A temporary combined copy passed the Chrome interaction suite, two TTS-specific Java suites and 13 JavaScript tests. The original checkout retains its pending work. The follow-up [integration handoff](V1_STABILITY_HANDOFF.md) records live TTS, offline recovery and the phone checklist.
