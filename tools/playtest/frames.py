"""Cut a playtest screen recording into still frames per step, for review.

The player runs `/sbu playtest start` and records the screen (OBS, the Xbox Game Bar or the
Snipping Tool). This script lines the video up with the marker file that the playtest writes
(`<name>.playtest.jsonl`), takes a frame every few seconds of each step, plus frames around every
moment the player flagged with `\\`, and writes `review.md` (each step with what to check and its
frames) next to them. A reviewer, person or assistant, then looks at the frames and checks that the
mod's numbers and warnings match the game. Nothing is uploaded anywhere.

    python tools/playtest/frames.py "E:/Videos/2026-12-17 15-08-49.mp4"
    python tools/playtest/frames.py <video> --log <.playtest.jsonl or folder> [--every 2]
    python tools/playtest/frames.py <video> --start "2026-12-17 15:08:49"   # name has no time
    python tools/playtest/frames.py <video> --offset 1.5                    # fine-tune sync

Needs ffmpeg and ffprobe on PATH. The video's start time comes from its file name (OBS, Game Bar
and Snipping Tool all put the local start time there), else from the file's own creation tag.
Frames go to `<video name>.review/` next to the video. docs/guides/playtest.md has the whole flow.
"""
from __future__ import annotations

import argparse
import datetime as dt
import json
import re
import shutil
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import report  # noqa: E402

# 2026-12-17 15-08-49, 2026-12-17_15.08.49, 2026-12-17 150849, 20261217-150849 ...
NAME_TIME = re.compile(r"(\d{4})-?(\d{2})-?(\d{2})[ _T-]+(\d{2})[-.:]?(\d{2})[-.:]?(\d{2})")


def start_from_name(name: str) -> float | None:
    """Epoch ms of the local date and time in a video file name, or None."""
    match = NAME_TIME.search(name)
    if not match:
        return None
    y, mo, d, h, mi, s = (int(g) for g in match.groups())
    try:
        moment = dt.datetime(y, mo, d, h, mi, s).astimezone()  # local time on this PC
    except ValueError:
        return None
    return moment.timestamp() * 1000


def probe(video: Path) -> tuple[float, float | None]:
    """(duration in seconds, start time in epoch ms from the creation tag or None)."""
    out = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration:format_tags=creation_time",
                          "-of", "json", str(video)], capture_output=True, text=True, check=True).stdout
    fmt = json.loads(out).get("format", {})
    duration = float(fmt.get("duration") or 0)
    tag = (fmt.get("tags") or {}).get("creation_time")
    start = None
    if tag:
        try:
            start = dt.datetime.fromisoformat(tag.replace("Z", "+00:00")).timestamp() * 1000
        except ValueError:
            start = None
    return duration, start


def plan(spans: list[dict], marks: list[dict], video_start: float, duration: float, every: float) -> list[dict]:
    """For every step span that the video covers: its window in video seconds and the frame times."""
    out = []
    for span in spans:
        begin = (span["start"] - video_start) / 1000
        end = (span["end"] - video_start) / 1000
        if end <= 0 or begin >= duration:
            out.append({**span, "in_video": False, "begin": begin, "finish": end, "times": [], "marks": []})
            continue
        begin, end = max(begin, 0.0), min(end, duration)
        times, t = [], begin + min(1.0, (end - begin) / 2)  # skip the first second: the panel is still changing
        while t < end:
            times.append(round(t, 2))
            t += every
        if not times:
            times.append(round((begin + end) / 2, 2))
        flagged = []
        for mark in marks:
            at = (mark["wall"] - video_start) / 1000
            if begin <= at < end:
                flagged.append({"at": round(at, 2), "note": mark.get("note", ""),
                                "times": [round(max(at - 1, 0), 2), round(at, 2), round(min(at + 1, duration), 2)]})
        out.append({**span, "in_video": True, "begin": round(begin, 2), "finish": round(end, 2),
                    "times": times, "marks": flagged})
    return out


def frame_name(index: int, step: str, seconds: float, tag: str = "") -> str:
    safe = re.sub(r"[^a-z0-9_.-]", "_", step.lower())
    return f"{index:02d}_{safe}_{report.clock(seconds).replace(':', '-')}{tag}.jpg"


def extract(video: Path, seconds: float, target: Path, width: int) -> None:
    if target.exists():
        return
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-ss", f"{seconds:.2f}", "-i", str(video), "-frames:v", "1",
                    "-vf", f"scale={width}:-2", "-q:v", "3", str(target)], check=True)


def markdown(video: Path, steps: list[dict], route: dict, offset_note: str) -> str:
    lines = [f"# Playtest review: {video.name}", "",
             f"Video start lined up {offset_note}. For each step, look at its frames and check each line",
             "under **check**: does the mod's number or warning match what the game shows? Note what",
             "does not match, and anything flagged by the player (**flagged**).", ""]
    for i, step in enumerate(steps, 1):
        info = route.get(step["step"], {})
        lines.append(f"## {i}. {step.get('title') or info.get('title', step['step'])}  `{step['step']}`")
        if not step["in_video"]:
            lines += ["", "_Not in this video._", ""]
            continue
        lines.append(f"Video {report.clock(step['begin'])} to {report.clock(step['finish'])}"
                     + (f", left as {step['how']}" if step.get("how") else ""))
        todo = info.get("todo", [])
        if todo:
            lines.append("")
            lines += [f"- do: {t}" for t in todo]
        judge = step.get("judge") or info.get("judge", [])
        if judge:
            lines.append("")
            lines += [f"- **check:** {j}" for j in judge]
        features = step.get("features") or info.get("features", [])
        if features:
            lines.append(f"- features: {', '.join(features)}")
        lines.append("")
        lines += [f"![{report.clock(t)}]({name})" for t, name in step["frames"]]
        for mark in step["marks"]:
            lines.append("")
            lines.append(f"**flagged** at {report.clock(mark['at'])}" + (f": {mark['note']}" if mark["note"] else ""))
            lines += [f"![flag {report.clock(t)}]({name})" for t, name in mark["frames"]]
        lines.append("")
    return "\n".join(lines) + "\n"


def route_with_todo() -> dict:
    steps = report.load_route()
    if report.ROUTE.is_file():
        for area in json.loads(report.ROUTE.read_text(encoding="utf-8"))["areas"]:
            for step in area["steps"]:
                sid = area["id"] + "." + step["id"]
                if sid in steps:
                    steps[sid]["todo"] = step.get("todo", [])
    return steps


def find_log_for(video_start: float, folder: Path) -> Path:
    """The marker file whose session started closest after (or just before) the video started."""
    best, best_gap = None, None
    for log in folder.glob("*.playtest.jsonl"):
        events = report.read_log(log)
        if not events:
            continue
        first, last = events[0]["wall"], events[-1]["wall"]
        if last < video_start:
            continue
        gap = abs(first - video_start)
        if best_gap is None or gap < best_gap:
            best, best_gap = log, gap
    if best is None:
        raise SystemExit(f"No playtest in {folder} overlaps this video. Pass --log.")
    return best


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("video", type=Path)
    parser.add_argument("--log", type=Path, help="the .playtest.jsonl, or its folder (default: the dev instance's)")
    parser.add_argument("--start", help="local time the video started, e.g. 2026-12-17 15:08:49")
    parser.add_argument("--offset", type=float, default=0.0, help="seconds to add to the video start")
    parser.add_argument("--every", type=float, default=2.0, help="seconds between frames in a step")
    parser.add_argument("--width", type=int, default=1600, help="frame width in pixels")
    parser.add_argument("--out", type=Path, help="frame folder (default: <video>.review next to the video)")
    args = parser.parse_args(argv)

    for tool in ("ffmpeg", "ffprobe"):
        if not shutil.which(tool):
            raise SystemExit(f"{tool} is not on PATH (Windows: winget install ffmpeg).")
    video = args.video.resolve()
    duration, tag_start = probe(video)
    if args.start:
        video_start, how = report.parse_start(args.start), "from --start"
    elif (named := start_from_name(video.name)) is not None:
        video_start, how = named, "from the file name"
    elif tag_start is not None:
        video_start, how = tag_start, "from the video's creation tag"
    else:
        raise SystemExit("Cannot tell when the video started. Pass --start \"YYYY-MM-DD HH:MM:SS\".")
    video_start += args.offset * 1000
    note = how + (f" plus {args.offset:+.1f} s" if args.offset else "")

    if args.log and args.log.is_file():
        log = args.log
    else:
        log = find_log_for(video_start, args.log or report.default_folder())
    events = report.read_log(log)
    spans = report.intervals(events)
    marks = [e for e in events if e.get("type") == "mark"]
    steps = plan(spans, marks, video_start, duration, args.every)
    if not any(s["in_video"] for s in steps):
        raise SystemExit(f"None of the {len(steps)} steps in {log.name} falls inside this video "
                         f"(start {how}). Check --start or --offset.")

    out = args.out or video.with_name(video.stem + ".review")
    out.mkdir(parents=True, exist_ok=True)
    count = 0
    for i, step in enumerate(steps, 1):
        step["frames"] = []
        for t in step["times"]:
            name = frame_name(i, step["step"], t)
            extract(video, t, out / name, args.width)
            step["frames"].append((t, name))
            count += 1
        for mark in step["marks"]:
            mark["frames"] = []
            for t in mark["times"]:
                name = frame_name(i, step["step"], t, "_flag")
                extract(video, t, out / name, args.width)
                mark["frames"].append((t, name))
                count += 1
    (out / "review.md").write_text(markdown(video, steps, route_with_todo(), note), encoding="utf-8")
    (out / "review.json").write_text(json.dumps({"video": video.name, "log": log.name, "start": video_start,
                                                 "steps": steps}, indent=1), encoding="utf-8")
    print(f"{count} frames for {sum(s['in_video'] for s in steps)} steps in {out}")
    print(f"Open {out / 'review.md'}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
