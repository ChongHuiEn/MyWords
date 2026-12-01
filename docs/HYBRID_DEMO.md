# Run the MyWords internal demo

The internal demo uses the existing MyWords HTML interface and the Java Hybrid + ILMU engine. Use fictional inputs only. The local server binds to loopback and keeps its data in this checkout. Hosted mode (such as Railway) continues to use its existing suggestion engine.

## Start

From the repository root with JDK 17 or newer:

```sh
./run-demo.sh          # Hybrid with local suggestions and no provider calls
./run-demo.sh --ilmu   # Hybrid with optional ILMU, still subject to in-app consent
```

Run one command at a time. Open [the local demo](http://127.0.0.1:18119/). If port 18119 is in use, pass a port such as `./run-demo.sh --ilmu 18120` and open the address printed in the terminal. Press Ctrl+C to stop.

The ILMU command reads the local, Git-ignored `config.txt`. This checkout can reuse an existing local config. If setting up a fresh copy, copy [the example](../config.example.txt) to `config.txt`, set `AI_ENDPOINT=https://api.ilmu.ai/v1/chat/completions` and `AI_MODEL=ilmu-mini-v3.3`, and enter your backend key there. The key stays outside the page and JavaScript. A provider failure returns local fallback. Use this setting with the fictional demo account.

## Try the complete flow

1. Open the menu, choose **AI suggestions**, read the notice and choose **Turn on**. The checkbox is independent of whether the server started in ILMU mode.
2. Choose **Type** and enter `Can put the blue folder dekat meja, lepas lunch only?`. Choose **Done, make sentences**. Review the suggestion, then choose **Use this** to reach the existing Speak screen. **Just this once** is the default.
3. Try `printer, paper` to test whether ILMU offers up to three different meanings. Try `hungry, 苹果` to check that a completed suggestion keeps the Chinese word. A clear request may only support one meaning. Read each suggestion before choosing.
4. Enter `Need another… wait, let me count the folders.` to see **How many do you need?** without a model request.
5. Turn AI sharing off. **Pictures → Drink** still offers a ready-made sentence. An unfamiliar request can be used as entered or taken to **Write it myself**.

### Provider and browser boundary

`POST /api/suggest` accepts the existing same-origin session cookie and form fields `partner` and `keywords`, with an optional language override. Hybrid returns v1 JSON with the existing action, message, candidates, and screen metadata. The model may return up to three distinct meanings. Java checks each candidate before the browser displays it. The browser uses the existing status banner to display clarification and local emergency guidance. A candidate source is `AI`, `LOCAL`, `SAVED` or the teammate UI’s existing `KEYWORDS` label for the user's original wording on fallback. Choosing a card stays a user action.

With consent, the hybrid provider receives only the typed words and resolved language code. Saved phrases, feedback, and personal dictionary entries stay local in this preview. Validated AI sentences enter the existing local display log before being returned. The separate manual and Call controls stay available. Automated safety recognition remains incomplete. Keep patient deployment blocked pending separate validation.

The prompt asks ILMU to keep the speaker’s content words in their original language and script and add the grammar needed to express a plausible meaning. The communicator confirms or edits the intended sentence.

[Final demo evaluation](../evaluation/DEMO_REPORT.md) · [Blinded reviewer packet](../evaluation/NATIVE_REVIEW.md)
