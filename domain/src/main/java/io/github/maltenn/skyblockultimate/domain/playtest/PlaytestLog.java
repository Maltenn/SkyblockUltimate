package io.github.maltenn.skyblockultimate.domain.playtest;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * Lines of the playtest marker file ({@code <recording>.playtest.jsonl}), written next to the
 * {@code /sbu record} file. Each line is one JSON object with {@code type}, {@code wall}
 * (milliseconds since the epoch, the clock the microphone file and other audio recorders share) and
 * {@code tick} (the recording's tick, to line up with the facts). {@code tools/playtest/report.py}
 * reads them; docs/guides/playtest.md describes the format.
 */
public final class PlaytestLog {
    public static final int FORMAT = 1;
    private static final Gson GSON = new Gson();

    private PlaytestLog() {
    }

    public static String session(long wall, long tick, String recording, String scope, int steps) {
        JsonObject o = base("session", wall, tick);
        o.addProperty("format", FORMAT);
        o.addProperty("recording", recording);
        o.addProperty("scope", scope.isEmpty() ? "all" : scope);
        o.addProperty("steps", steps);
        return GSON.toJson(o);
    }

    public static String step(long wall, long tick, PlaytestScript.Step step, int position, int of) {
        JsonObject o = base("step", wall, tick);
        o.addProperty("step", step.id());
        o.addProperty("area", step.area());
        o.addProperty("title", step.title());
        o.addProperty("position", position);
        o.addProperty("of", of);
        o.add("judge", array(step.judge()));
        o.add("features", array(step.features()));
        return GSON.toJson(o);
    }

    /** The player moved past a step: {@code how} is {@code done}, {@code skipped} or {@code back}. */
    public static String left(long wall, long tick, String stepId, String how) {
        JsonObject o = base("left", wall, tick);
        o.addProperty("step", stepId);
        o.addProperty("how", how);
        return GSON.toJson(o);
    }

    /** A moment the player marked (key or {@code /sbu playtest mark}), with optional typed text. */
    public static String mark(long wall, long tick, String note) {
        JsonObject o = base("mark", wall, tick);
        o.addProperty("note", note);
        return GSON.toJson(o);
    }

    /** Something the recording guide ticked off during this step. */
    public static String captured(long wall, long tick, String key, String hint) {
        JsonObject o = base("captured", wall, tick);
        o.addProperty("key", key);
        o.addProperty("hint", hint);
        return GSON.toJson(o);
    }

    /**
     * The microphone changed: {@code state} is {@code on} (with the file and the wall time of its
     * first sample), {@code off} or {@code failed} (with the reason).
     */
    public static String mic(long wall, String state, String file, int sampleRate, String detail) {
        JsonObject o = base("mic", wall, -1);
        o.addProperty("state", state);
        if (file != null) {
            o.addProperty("file", file);
            o.addProperty("rate", sampleRate);
        }
        if (detail != null) {
            o.addProperty("detail", detail);
        }
        return GSON.toJson(o);
    }

    public static String end(long wall, long tick, String reason) {
        JsonObject o = base("end", wall, tick);
        o.addProperty("reason", reason);
        return GSON.toJson(o);
    }

    private static JsonObject base(String type, long wall, long tick) {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        o.addProperty("wall", wall);
        if (tick >= 0) {
            o.addProperty("tick", tick);
        }
        return o;
    }

    private static JsonArray array(Iterable<String> values) {
        JsonArray a = new JsonArray();
        values.forEach(a::add);
        return a;
    }
}
