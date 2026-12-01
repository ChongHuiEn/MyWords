"""Synthetic audio benchmark. Use a disposable MyWords V1 data directory."""
import argparse
import http.cookiejar
import json
from pathlib import Path
import re
import statistics
import subprocess
import sys
import time
import urllib.parse
import urllib.request
import uuid
import wave

FIXTURES = Path(__file__).with_name("v1-refinement-fixtures.json")


def generate(directory, cases):
    directory.mkdir(parents=True, exist_ok=True)
    for case in cases:
        samples = bytearray(5760)
        for index, (voice, words) in enumerate(case["segments"]):
            aiff = directory / f'{case["id"]}-{index}.aiff'
            pcm = aiff.with_suffix(".wav")
            subprocess.run(["say", "-v", voice, "-r", str(case["rate"]), "-o", str(aiff), words], check=True)
            subprocess.run(["afconvert", "-f", "WAVE", "-d", "LEI16@16000", "-c", "1",
                            str(aiff), str(pcm)], check=True)
            with wave.open(str(pcm), "rb") as segment:
                if not segment.getnframes():
                    raise RuntimeError(f"Speech synthesis yielded no audio for {case['id']}")
                samples.extend(segment.readframes(segment.getnframes()))
            samples.extend(bytes(round(case.get("pause", .08) * 32000)))
        with wave.open(str(directory / (case["id"] + ".wav")), "wb") as clip:
            clip.setparams((1, 2, 16000, 0, "NONE", "not compressed"))
            clip.writeframes(samples)


def tokens(text):
    return re.findall(r"[a-z0-9]+|[\u3400-\u9fff]", text.casefold())


def distance(reference, output):
    previous = list(range(len(output) + 1))
    for i, expected in enumerate(reference, start=1):
        current = [i]
        for j, word in enumerate(output, start=1):
            current.append(min(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + (word != expected)))
        previous = current
    return previous[-1]


def summarize(rows):
    reference = [tokens(row["spoken"]) for row in rows]
    raw = [tokens(row["raw"]) for row in rows]
    refined = [tokens(row["refinement"]["text"]) for row in rows]
    attempted = [row["refinement"]["elapsedMs"] for row in rows if row["refinement"]["attempted"]]
    summary = {
        "clips": len(rows),
        "referenceUnits": sum(len(words) for words in reference),
        "errorsRaw": sum(distance(expected, actual) for expected, actual in zip(reference, raw)),
        "errorsRefined": sum(distance(expected, actual) for expected, actual in zip(reference, refined)),
        "keywordHitsRaw": sum(row["keyword"].casefold() in row["raw"].casefold() for row in rows),
        "keywordHitsRefined": sum(row["keyword"].casefold() in row["refinement"]["text"].casefold() for row in rows),
        "correctToIncorrect": sum(expected == before and expected != after
                                  for expected, before, after in zip(reference, raw, refined)),
        "incorrectToCorrect": sum(expected != before and expected == after
                                  for expected, before, after in zip(reference, raw, refined)),
        "requests": len(attempted),
        "review": sum(row["refinement"]["requiresReview"] for row in rows),
        "medianRefinementMs": statistics.median(attempted) if attempted else 0,
        "medianCombinedMs": statistics.median(row["combinedMs"] for row in rows),
    }
    if all(row["baseline"] is not None for row in rows):
        summary["medianBaselineMs"] = statistics.median(row["baseline"]["ms"] for row in rows)
    return summary


def run(origin, directory, cases, out, online, baseline):
    opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))
    baseline_opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(http.cookiejar.CookieJar()))

    def post(url, client, route, fields=None, audio=None):
        headers = {"Origin": url, "Content-Type": "application/x-www-form-urlencoded"}
        body = urllib.parse.urlencode(fields or {}).encode()
        if audio is not None:
            headers.update({"Content-Type": "audio/wav", "X-MyWords-Audio-Consent": "yes"})
            body = audio
        request = urllib.request.Request(url + "/api/" + route, data=body, headers=headers)
        with client.open(request, timeout=50) as response:
            return json.load(response)

    partner = post(origin, opener, "demo")["user"]["members"]["Others"][0]["id"]
    if baseline:
        post(baseline, baseline_opener, "demo")
    if online:
        post(origin, opener, "consent", {"enabled": "true"})

    def suggest(words):
        result = post(origin, opener, "v1-suggest", {"partner": partner, "turn": str(uuid.uuid4()),
                      "keywords": words, "online": str(online).lower()})
        return {"action": result["action"], "suggestions": result["suggestions"]}

    rows = []
    with out.open("w", encoding="utf-8") as report:
        for case in cases:
            path = directory / (case["id"] + ".wav")
            body = path.read_bytes()
            with wave.open(str(path), "rb") as clip:
                seconds = round(clip.getnframes() / clip.getframerate(), 3)
            before = None
            if baseline:
                started = time.perf_counter()
                original = post(baseline, baseline_opener, "v1-transcribe", audio=body)
                before = {"text": original["text"], "ms": round((time.perf_counter() - started) * 1000)}
            started = time.perf_counter()
            result = post(origin, opener, "v1-transcribe", audio=body)
            combined_ms = round((time.perf_counter() - started) * 1000)
            raw = result["text"]
            refined = result["refinement"]
            raw_suggestions = suggest(raw) if raw else None
            refined_suggestions = suggest(refined["text"]) if raw != refined["text"] else raw_suggestions
            row = {"id": case["id"], "spoken": " ".join(words for _, words in case["segments"]),
                   "keyword": case["keyword"], "audioSeconds": seconds, "baseline": before,
                   "raw": raw, "refinement": refined, "combinedMs": combined_ms,
                   "rawSuggestions": raw_suggestions, "refinedSuggestions": refined_suggestions}
            line = json.dumps(row, ensure_ascii=False)
            print(line, flush=True)
            report.write(line + "\n")
            rows.append(row)
    print(json.dumps(summarize(rows), ensure_ascii=False), file=sys.stderr)


def loopback(value):
    if not re.fullmatch(r"http://127\.0\.0\.1:[0-9]{1,5}", value):
        raise argparse.ArgumentTypeError("Use a disposable MyWords server on 127.0.0.1.")
    return value


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("clips", type=Path)
    cli.add_argument("--generate", action="store_true", help="Generate synthetic recordings with macOS speech voices.")
    cli.add_argument("--url", type=loopback)
    cli.add_argument("--baseline", type=loopback, help="Second server started with --no-refinement.")
    cli.add_argument("--out", type=Path, help="Write the comparison as JSON Lines.")
    cli.add_argument("--online-generation", action="store_true", help="Permit ILMU generation for these fictional words.")
    args = cli.parse_args()
    cases = json.loads(FIXTURES.read_text(encoding="utf-8"))
    if args.generate:
        generate(args.clips, cases)
    if args.url and args.out:
        run(args.url, args.clips, cases, args.out, args.online_generation, args.baseline)
    elif not args.generate:
        cli.error("Provide --generate, or provide both --url and --out.")
