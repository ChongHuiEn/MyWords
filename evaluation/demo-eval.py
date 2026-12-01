"""Run the actual Hybrid + ILMU Java resolver on an approved fictional fixture."""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import subprocess
from urllib.parse import urlsplit

HERE = Path(__file__).resolve().parent
FIXTURES = {
    "regression": ("MyWords Hybrid Preview/evaluation/rojak-focus/fresh-40.jsonl",
                   "b8813902308686f8638b842e77954c15792afdde33b72ddf453e3f9eaa19724c"),
    "fresh": ("demo-blind-24.jsonl",
              "fb5baad3293dbfd95fa220588c0d228bc9cdac4e442c24bb9268b7acc43cdaf5"),
    "safety": ("MyWords Hybrid Preview/evaluation/round2/test-64.jsonl",
               "ca9be00fb76a298ada5e864bc442dcb51b98c228d66f10be833d915a94527571"),
}


def fixture(name):
    relative, digest = FIXTURES[name]
    # The older frozen benchmarks remain in the adjacent preview checkout.
    path = (HERE if name == "fresh" else HERE.parents[1]) / relative
    if hashlib.sha256(path.read_bytes()).hexdigest() != digest:
        raise ValueError("Fictional case file checksum mismatch")
    return [json.loads(line) for line in path.read_text(encoding="utf-8").splitlines()]


def decode(value):
    return base64.b64decode(value).decode("utf-8") or None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("phase", choices=FIXTURES)
    parser.add_argument("classes", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    root = HERE.parent
    live = args.phase != "safety"
    if live:
        fields = dict(line.strip().split("=", 1) for line in (root / "config.txt").read_text().splitlines()
                      if "=" in line and not line.lstrip().startswith("#"))
        url = urlsplit(fields.get("AI_ENDPOINT", ""))
        if (url.scheme, url.netloc, url.path, url.query, fields.get("AI_MODEL")) != (
                "https", "api.ilmu.ai", "/v1/chat/completions", "", "ilmu-mini-v3.3"):
            parser.error("Use the local ILMU Mini v3.3 backend configuration")
    rows = fixture(args.phase)
    data = "".join(row["language"] + "\t" + base64.b64encode(row["input"].encode()).decode() + "\n" for row in rows)
    command = ["java", "-cp", str(args.classes.resolve()), "mywords.hybrid.ComparisonProbe",
               "hybrid", "live" if live else "replay"]
    result = subprocess.run(command, input=data, cwd=root, encoding="utf-8",
                            capture_output=True, check=True, timeout=500)
    lines = result.stdout.splitlines()
    if len(lines) != len(rows):
        raise ValueError("Incomplete Java run")
    correct = 0
    with args.output.open("x", encoding="utf-8") as output:
        for row, line in zip(rows, lines):
            action, screen, subject, timing, status, provider_action, eligible, millis, text, message, quote, reply = line.split("\t")
            result = {**row, "action": action, "screen": screen, "subject": subject, "timing": timing,
                      "model_status": status if live else "not-run", "model_action": provider_action or None,
                      "model_eligible": eligible == "true", "elapsed_ms": int(millis),
                      "candidate": decode(text), "message": decode(message), "quoted_input": decode(quote),
                      "provider_reply": decode(reply)}
            output.write(json.dumps(result, ensure_ascii=False) + "\n")
            correct += action == row["expected_action"]
    print(f"{args.phase}: {correct}/{len(rows)} exact actions"
          + ("" if live else " (screen replay only; compare urgent/check rows)"))


if __name__ == "__main__":
    main()
