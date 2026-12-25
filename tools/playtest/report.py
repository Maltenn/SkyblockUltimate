"""Turn a guided playtest into a per-step feedback report.

Reads the marker file that `/sbu playtest` writes next to a recording (`<name>.playtest.jsonl`),
transcribes the microphone file(s) on this computer with Whisper, and puts every spoken remark,
marked moment and capture under the step it happened in. Nothing is uploaded anywhere.

    python tools/playtest/report.py                       # newest playtest in the default folder
    python tools/playtest/report.py <folder or .playtest.jsonl> [--model small] [--language en]
    python tools/playtest/report.py <log> --audio obs.mkv --audio-start "2026-12-17 20:15:03"
    python tools/playtest/report.py <log> --audio obs.mkv --audio-offset -2.5   # fine-tune sync
    python tools/playtest/report.py <log> --no-audio      # markers and captures only

Transcription needs `pip install faster-whisper` (preferred, no ffmpeg needed) or
`pip install openai-whisper` (needs ffmpeg). Transcripts are cached next to the audio as
`<audio>.transcript.json`, so running again is quick. Writes `<name>.report.md` and
`<name>.report.json` next to the log. docs/guides/playtest.md has the whole flow.
"""
from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import sys
from pathlib import Path

ROUTE = Path(__file__).resolve().parents[2] / "domain/src/main/resources/skyblockultimate/playtest.json"
OUTSIDE = "_between"


# ---------------------------------------------------------------- reading

def read_log(path: Path) -> list[dict]:
    events = []
    for n, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        line = line.strip()
        if not line:
            continue
        try:
            events.append(json.loads(line))
        except json.JSONDecodeError:
            print(f"warning: {path.name} line {n} is not JSON, skipped", file=sys.stderr)
    events.sort(key=lambda e: e.get("wall", 0))
    return events


def find_log(target: Path) -> Path:
    if target.is_file():
        return target
    logs = sorted(target.glob("*.playtest.jsonl"), key=lambda p: p.stat().st_mtime)
    if not logs:
        raise SystemExit(f"No *.playtest.jsonl in {target}. Run /sbu playtest start in game first.")
    return logs[-1]


def default_folder() -> Path:
    """The Prism dev instance's recordings folder on Marc's PC, else the current folder."""
    appdata = os.environ.get("APPDATA")
    if appdata:
        prism = Path(appdata) / "PrismLauncher/instances/SkyblockUltimate-Dev/minecraft/skyblockultimate/recordings"
        if prism.is_dir():
            return prism
    return Path.cwd()


def load_route() -> dict:
    """Step id -> step from the route in the repository (for steps not visited and missing titles)."""
    if not ROUTE.is_file():
        return {}
    steps = {}
    for area in json.loads(ROUTE.read_text(encoding="utf-8"))["areas"]:
        for step in area["steps"]:
            sid = area["id"] + "." + step["id"]
            steps[sid] = {"id": sid, "area": area["id"], "area_name": area["name"], "title": step["title"],
                          "judge": step.get("judge", []), "features": step.get("features", []),
                          "optional": step.get("optional", False)}
    return steps


# ---------------------------------------------------------------- timeline

def intervals(events: list[dict]) -> list[dict]:
    """Each time a step was on screen: {step, title, start, end} in wall milliseconds."""
    out, current = [], None
    last_wall = events[-1]["wall"] if events else 0
    for e in events:
        kind = e.get("type")
        if kind == "step":
            if current:
                current["end"] = e["wall"]
            current = {"step": e["step"], "title": e.get("title", e["step"]), "area": e.get("area", ""),
                       "judge": e.get("judge", []), "features": e.get("features", []),
                       "start": e["wall"], "end": None, "how": None}
            out.append(current)
        elif kind in ("left", "end") and current:
            current["end"] = e["wall"]
            current["how"] = e.get("how") or e.get("reason")
            current = None
    if current:
        current["end"] = last_wall
    return out


def step_at(spans: list[dict], wall: float) -> str:
    for span in spans:
        if span["start"] <= wall < span["end"] or (span["start"] == span["end"] == wall):
            return span["step"]
    return OUTSIDE


def audio_files(events: list[dict], folder: Path) -> list[tuple[Path, float]]:
    """(file, wall ms of its first sample) for every microphone start in the log."""
    out = []
    for e in events:
        if e.get("type") == "mic" and e.get("state") == "on" and e.get("file"):
            out.append((folder / e["file"], float(e["wall"])))
    return out


def parse_start(text: str) -> float:
    """A local date and time such as 2026-12-17 20:15:03 (or ISO with zone) to epoch ms."""
    moment = dt.datetime.fromisoformat(text.strip().replace(" ", "T", 1))
    if moment.tzinfo is None:
        moment = moment.astimezone()  # local time on this PC
    return moment.timestamp() * 1000


# ---------------------------------------------------------------- transcription

def transcribe(audio: Path, model: str, language: str | None) -> list[dict]:
    """Segments [{start, end, text}] in seconds from the start of the file; cached beside it."""
    cache = audio.with_name(audio.name + ".transcript.json")
    if cache.is_file() and cache.stat().st_mtime >= audio.stat().st_mtime:
        saved = json.loads(cache.read_text(encoding="utf-8"))
        # Another --model or --language asks for a new transcript. Older files do not say the language.
        if saved.get("model") == model and saved.get("language", language) == language:
            return saved["segments"]
    segments = None
    try:
        from faster_whisper import WhisperModel  # type: ignore
        print(f"Transcribing {audio.name} with faster-whisper ({model}) on this PC...", file=sys.stderr)
        found, _ = WhisperModel(model, device="auto", compute_type="default").transcribe(
            str(audio), language=language, vad_filter=True)
        segments = [{"start": s.start, "end": s.end, "text": s.text.strip()} for s in found]
    except ImportError:
        try:
            import whisper  # type: ignore
            print(f"Transcribing {audio.name} with openai-whisper ({model}) on this PC...", file=sys.stderr)
            result = whisper.load_model(model).transcribe(str(audio), language=language)
            segments = [{"start": s["start"], "end": s["end"], "text": s["text"].strip()} for s in result["segments"]]
        except ImportError:
            raise SystemExit("No local Whisper found. Install one:  pip install faster-whisper\n"
                             "(or run with --no-audio for a report without speech).")
    cache.write_text(json.dumps({"model": model, "language": language, "segments": segments}, ensure_ascii=False, indent=1),
                     encoding="utf-8")
    return segments


# ---------------------------------------------------------------- report

def build(events: list[dict], speech: list[dict], route: dict) -> dict:
    """speech: [{wall, text}] in wall ms. Returns the report as data."""
    spans = intervals(events)
    session = next((e for e in events if e.get("type") == "session"), {})
    origin = session.get("wall") or (events[0]["wall"] if events else 0)
    steps: dict[str, dict] = {}

    def entry(sid: str) -> dict:
        if sid not in steps:
            known = route.get(sid, {})
            span = next((s for s in spans if s["step"] == sid), {})
            steps[sid] = {"step": sid, "title": span.get("title") or known.get("title") or "Between steps",
                          "area": span.get("area") or known.get("area", ""),
                          "judge": span.get("judge") or known.get("judge", []),
                          "features": span.get("features") or known.get("features", []),
                          "seconds": 0.0, "outcome": None, "speech": [], "marks": [], "captured": []}
        return steps[sid]

    for span in spans:
        e = entry(span["step"])
        e["seconds"] += max(0, span["end"] - span["start"]) / 1000
        if span["how"]:
            e["outcome"] = span["how"]
    for line in speech:
        entry(step_at(spans, line["wall"]))["speech"].append(
            {"at": (line["wall"] - origin) / 1000, "text": line["text"]})
    for e in events:
        if e.get("type") == "mark":
            entry(step_at(spans, e["wall"]))["marks"].append({"at": (e["wall"] - origin) / 1000,
                                                              "note": e.get("note", "")})
        elif e.get("type") == "captured":
            entry(step_at(spans, e["wall"]))["captured"].append(e.get("key", ""))
    visited = [s["step"] for s in spans]
    scope = session.get("scope", "all")
    not_visited = [sid for sid, s in route.items()
                   if sid not in visited and (scope == "all" or s["area"] == scope)]
    order = list(dict.fromkeys(visited + [sid for sid in steps if sid not in visited]))
    mics = [e for e in events if e.get("type") == "mic"]
    end = events[-1]["wall"] if events else origin
    return {"recording": session.get("recording"), "scope": scope, "started": origin,
            "minutes": round((end - origin) / 60000, 1), "steps": [steps[s] for s in order],
            "not_visited": [{"step": sid, "title": route[sid]["title"], "optional": route[sid]["optional"]}
                            for sid in not_visited],
            "microphone": [{k: m.get(k) for k in ("state", "file", "detail")} for m in mics]}


def clock(seconds: float) -> str:
    seconds = max(0, int(seconds))
    h, rest = divmod(seconds, 3600)
    return f"{h}:{rest // 60:02d}:{rest % 60:02d}" if h else f"{rest // 60:02d}:{rest % 60:02d}"


def markdown(report: dict) -> str:
    started = dt.datetime.fromtimestamp(report["started"] / 1000).strftime("%Y-%m-%d %H:%M")
    out = [f"# Playtest report, {started}", "",
           f"Scope **{report['scope']}**, {report['minutes']} minutes, recording `{report['recording']}`.", ""]
    for m in report["microphone"]:
        if m["state"] == "failed":
            out.append(f"> Microphone failed: {m['detail']}")
    out += ["| Step | Time | Remarks | Marks | Captured | Result |", "| --- | --- | --- | --- | --- | --- |"]
    for s in report["steps"]:
        out.append(f"| {s['title']} | {clock(s['seconds'])} | {len(s['speech'])} | {len(s['marks'])} | "
                   f"{len(s['captured'])} | {s['outcome'] or ''} |")
    out.append("")
    for s in report["steps"]:
        out += [f"## {s['title']}", ""]
        if s["step"] != OUTSIDE:
            out.append(f"`{s['step']}`" + (f", features: {', '.join(s['features'])}" if s["features"] else ""))
            if s["judge"]:
                out.append("Asked: " + " ".join(s["judge"]))
            out.append("")
        lines = [(x["at"], f"- `{clock(x['at'])}` {x['text']}") for x in s["speech"]]
        lines += [(x["at"], f"- `{clock(x['at'])}` **✦ marked**" + (f": {x['note']}" if x["note"] else ""))
                  for x in s["marks"]]
        out += [text for _, text in sorted(lines, key=lambda t: t[0])] or ["- (nothing said)"]
        if s["captured"]:
            out += ["", "Captured: " + ", ".join(f"`{k}`" for k in s["captured"])]
        out.append("")
    if report["not_visited"]:
        out += ["## Not visited", ""]
        out += [f"- {n['title']} (`{n['step']}`)" + (" (optional)" if n["optional"] else "")
                for n in report["not_visited"]]
        out.append("")
    return "\n".join(out)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("target", nargs="?", help="a .playtest.jsonl file or the recordings folder")
    parser.add_argument("--model", default="small", help="Whisper model: tiny, base, small, medium, large-v3")
    parser.add_argument("--language", default="en", help="spoken language, or 'auto'")
    parser.add_argument("--audio", type=Path, help="use this audio file instead of the mod's microphone file")
    parser.add_argument("--audio-start", help="local time the --audio file began, e.g. '2026-12-17 20:15:03'")
    parser.add_argument("--audio-offset", type=float, default=0.0,
                        help="seconds to add to every remark's time (positive: the audio started later)")
    parser.add_argument("--transcript", type=Path, help="a ready transcript JSON ({segments:[{start,end,text}]})")
    parser.add_argument("--no-audio", action="store_true", help="markers and captures only")
    args = parser.parse_args(argv)

    log = find_log(Path(args.target) if args.target else default_folder())
    events = read_log(log)
    folder = log.parent
    language = None if args.language == "auto" else args.language

    if args.no_audio:
        sources = []
    elif args.audio or args.transcript:
        if args.audio_start:
            start = parse_start(args.audio_start)
        else:
            mics = audio_files(events, folder)
            session = next((e for e in events if e.get("type") == "session"), None)
            start = mics[0][1] if mics else (session or events[0])["wall"]
        sources = [(args.audio, start)]
    else:
        sources = audio_files(events, folder)
        if not sources:
            print("No microphone file in this playtest; the report has markers and captures only.", file=sys.stderr)

    speech = []
    for audio, start in sources:
        if args.transcript:
            segments = json.loads(args.transcript.read_text(encoding="utf-8"))["segments"]
        elif audio is None or not audio.is_file():
            print(f"warning: audio file {audio} not found, skipped", file=sys.stderr)
            continue
        else:
            segments = transcribe(audio, args.model, language)
        for seg in segments:
            middle = (seg["start"] + seg["end"]) / 2 + args.audio_offset
            if seg["text"].strip():
                speech.append({"wall": start + middle * 1000, "text": seg["text"].strip()})

    report = build(events, speech, load_route())
    base = log.name[: -len(".playtest.jsonl")] if log.name.endswith(".playtest.jsonl") else log.stem
    md, js = folder / f"{base}.report.md", folder / f"{base}.report.json"
    md.write_text(markdown(report), encoding="utf-8")
    js.write_text(json.dumps(report, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"Wrote {md}\n  and {js}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
