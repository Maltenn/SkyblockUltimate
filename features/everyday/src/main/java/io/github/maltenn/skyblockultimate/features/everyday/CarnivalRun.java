package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.CarnivalPatterns.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CarnivalRun {
    /** Source: community wiki via docs/game/islands-events-mayors, UNVERIFIED. */
    static final int POINTS_PER_TOKEN = 100;
    static final int TICKETS_PER_GAME = 5;

    long earned() { return score / POINTS_PER_TOKEN; }

    enum State { IDLE, PLAYING, ENDED }
    State state = State.IDLE;
    CarnivalGame game;
    long score, gain, time, streak, kills, tokens, fish, diamonds;
    String accuracy = "";
    String fruits = "";
    long endedAt;
    private long missing = -1;
    private boolean lingering;

    boolean playing() { return state == State.PLAYING; }

    void leave() {
        state = State.IDLE;
        game = null;
        tokens = 0;
        lingering = false;
    }

    void start(CarnivalGame next, long now) {
        game = next;
        state = State.PLAYING;
        score = time = gain = streak = kills = fish = diamonds = 0;
        accuracy = fruits = "";
        missing = now;
        lingering = false;
    }

    boolean end(CarnivalGame title, long now) {
        if (!playing() || game != title) return false;
        lingering = missing < 0;
        state = State.ENDED;
        endedAt = now;
        return true;
    }

    boolean timeout(long now) {
        return missing >= 0 && now - missing >= 3000 && end(game, now);
    }

    /** Returns true only on a new game. Ignore the previous title while the result box clears. */
    boolean sidebar(List<String> lines, long now) {
        CarnivalGame title = null;
        tokens = 0;
        for (String raw : lines) {
            String line = raw.strip();
            var m = GAME.compiled().matcher(line);
            if (m.matches()) title = CarnivalGame.named(m.group("game"));
            if (line.startsWith("Carnival")) tokens = number(TOKENS, line, "tokens");
        }
        if (title == null) {
            lingering = false;
            if (playing() && missing < 0) missing = now;
            return false;
        }
        if (lingering && game == title) return false;
        boolean started = !playing() || game != title;
        if (started) start(title, now);
        missing = -1;
        long previous = score;
        long previousKills = kills;
        gain = 0;
        time = 0;
        for (String raw : lines) {
            String line = raw.strip();
            if (line.startsWith("Score")) {
                score = number(SCORE, line, "score");
                gain = number(SCORE, line, "gain");
            } else if (line.startsWith("Time")) {
                var m = TIME_LEFT.compiled().matcher(line);
                if (m.matches()) time = seconds(m.group("time"));
            } else if (line.startsWith("Catch Streak")) {
                long next = number(STREAK, line, "streak");
                fish += Math.max(0, next - streak);
                streak = next;
            } else if (line.startsWith("Kills")) {
                kills = number(KILLS, line, "kills");
            } else if (line.startsWith("Accuracy")) {
                var m = ACCURACY.compiled().matcher(line);
                accuracy = m.matches() ? m.group("accuracy") : "";
            } else if (FRUITS.compiled().matcher(line).matches()) fruits = line.substring(8);
        }
        if (!started && kills == previousKills + 1 && score-previous == ShootoutMarks.Type.DIAMOND.points) diamonds++;
        return started;
    }

    private static long number(TextPattern pattern, String text, String group) {
        var m = pattern.compiled().matcher(text);
        if (!m.matches() || m.group(group) == null) return 0;
        try { return Long.parseLong(m.group(group).replace(",", "")); }
        catch (NumberFormatException ignored) { return 0; }
    }

    static long seconds(String text) {
        try {
            String clean = text.strip().replace(",", "").replace(" ", "").replace("s", "");
            if (clean.endsWith("m") || clean.endsWith("h")) clean += "0";
            clean = clean.replace("m", ":").replace("h", ":");
            return SpookyPatterns.seconds(clean);
        } catch (NumberFormatException ignored) { return 0; }
    }
}
