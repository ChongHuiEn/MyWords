# MyWords V1 stability handoff

The UX baseline is `90ff301`. The follow-up on `feature/v1-ux-refinement` changes what happens when the offline phrasebook runs out of matches and adds verification. The visual design comes from the accepted UX milestone.

## Component status

| Component | Status in `MyWords V1 UX` |
| --- | --- |
| ILMU Speech-to-Text | Integrated in `db27d89`. Talk records in the browser and Java sends the clip to ILMU. |
| Conservative AI Transcript Refinement | Integrated in `369d50e`, with the confirmed automatic food spelling repair in `91ea7c1`. Ineligible or uncertain wording is retained or offered for review. |
| Expanded Malaysian Vocabulary Bank | Integrated. `eeaf122` expands food vocabulary and `bd6f936` covers the protected cendol spelling path. The bank supplies scoped spelling evidence. |
| Malaysian code-switching preservation | Integrated in `0ca916a`, with the `walao` spelling follow-up in `05eea1f`. ASR omissions can still remove information before generation. |
| Hybrid + ILMU sentence generation | Integrated from the shared Hybrid implementation and V1 wiring in `57111bb`. Reviewed local options are checked first. Online generation requires consent. |
| Adaptive personalization and Check the Rejection | Integrated as V1's consented feedback and correction retrieval. Undo removes the saved decision by receipt. The optional local profile and familiar phrase trigger remain available. |
| Offline Intelligence | Integrated from the shared reviewed phrasebook, saved phrases and V1's safe local matching. Newer shared `main` suggestion-service changes are independent and still require reconciliation. |
| Latest ILMU Text-to-Speech | Independently developed in the original `MyWords V1 Integration` checkout. Its uncommitted preview was combined and tested in a temporary copy. The UX branch currently uses device TTS. |
| Male/female preference and mature pace | Included in the independent TTS preview. The provisional presets are male `voice_2` and female `voice_4` at 0.90×. Final voice and pace await listening approval. |

[ASR and refinement](V1_TRANSCRIPT_REFINEMENT.md) · [Code-switching evidence](V1_CODE_SWITCHING.md) · [V1 backend contracts](V1_INTEGRATION.md)

## Integration plan

1. Have each contributor finish and commit their own changes. Record the reviewed TTS commit and the relevant team approvals. Keep the original development checkout and the local `mywords-v1-ux-milestone` tag.
2. Create a clean sibling worktree **MyWords V1 Final** on **`feature/v1-final-integration`**, based on `feature/v1-ux-refinement`. Reconcile the then-current `origin/main` there and apply the reviewed TTS commits. The current shared head is `094bb0c`; compare its offline and saved-phrase changes against V1's Java matching and persistence behavior.
3. Resolve the overlapping browser scripts and launcher together. Keep the current UX interactions, existing speech and generation contracts, independent consent for microphone, suggestions, voice and remembered feedback, and the device fallback. Use an ignored local configuration and fresh fictional test data.
4. Run the Java and browser suites in the combined worktree, repeat the live speech journey against the actual combined commit, and complete phone testing. Use that worktree as the submission candidate after review. The user's approval is required before any merge or push to shared `main`.

## Verification

- **Live end to end.** In the temporary combined copy, Chrome MediaRecorder recorded synthetic Malay water and roti planta fixtures. ILMU ASR returned both transcripts. Java retained the water wording and applied an actual correction for the roti planta recording. The corrected text went straight into suggestions. The roti planta path used live ILMU sentence generation after consent.
- **Real playback.** Two ILMU WAV responses per fixture decoded to non-silent samples. Native Chrome Web Audio started both on its output destination. The first finished and the repeated playback stopped on command. The suite also verified real requests for Try again, a fresh Talk again recording, rejection and Undo.
- **Offline recovery.** The final Chrome regression confirmed that after the local phrasebook repeats its only match, Try again disappears and both Edit and Talk again remain available. A failed request still preserves prior cards and Undo. Six Java suites and thirteen JavaScript service and playback tests passed in the combined snapshot.
- **Boundaries of this evidence.** The live check used synthetic speech and desktop Chrome. It establishes native playback of non-silent samples. Physical microphone quality, phone audibility, silent-mode behavior, mobile browser differences, natural code-switching pronunciation and the final voice choice await device testing. The snapshot had pending TTS changes and needs a rerun after integration from reviewed commits.

To reproduce real playback on a combined build, start `./run-v1.sh --ilmu 18167` and run the Chrome check below. The WAV is a short synthetic Malay sample. For the known correction fixture, add `MYWORDS_UX_EXPECT_REFINEMENT="saya nak makan roti planta"` to assert the exact refined text.

```sh
MYWORDS_UX_LIVE_TTS=1 MYWORDS_UX_RECORDING=/absolute/path/to/synthetic-malay.wav \
  node tests/v1-ux-browser.mjs http://127.0.0.1:18167
```

## Phone checklist

Use the combined test build with fictional inputs. Android Chrome can reach V1's loopback server through USB port forwarding. Map phone port 18167 to `localhost:18167` on the Mac, then open `http://localhost:18167` on the phone. On iPhone, use an approved private HTTPS test URL serving the same V1 frontend and Java API. V1 binds to computer loopback by default. [Chrome USB port forwarding](https://developer.chrome.com/docs/devtools/remote-debugging/local-server/) · [Microphone secure contexts](https://developer.mozilla.org/en-US/docs/Web/Security/Defenses/Secure_Contexts)

1. **Microphone.** Allow access and say “Saya nak minum air” with a pause. Check that recording continues until Stop talking, suggestions appear automatically, and Heard is editable. Repeat with one fictional rojak phrase.
2. **Speech.** Enable the online voice for the visit. Tap a sentence, replay it, and stop midway. Confirm the selected words stay visible. Compare the male and female previews for clarity and pace.
3. **Call for attention.** At normal volume, have someone nearby listen for the two-tone pattern. Press Stop call midway, then try again in silent mode and record what actually happens.
4. **Accessibility.** Use portrait, largest text, dark mode and reduced motion. Check that Edit, Not right, Undo, Stop audio and Talk again stay legible and usable without horizontal scrolling.
5. **Offline.** Run `./run-v1.sh --offline 18167` on the Java host, keeping phone access connected. Check that Talk recovers to Type, `porridge` finds a local suggestion, and Call and Quick Needs still work. Try again once. If there is no new match, check that Edit and Talk again are offered. Device speech depends on the installed voice.
