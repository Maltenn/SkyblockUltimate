package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextInputs.Hint;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.Waypoint;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

final class ShareFill {
    private ShareFill() {}

    sealed interface Result permits Ok, Problem {}
    record Problem(String label) implements Result {
        Problem {
            label = clip(plain(label), 80);
        }
    }
    record Ok(String line, String label, String kind, String channel, int x, int y, int z, String name)
            implements Result {
        Hint hint(boolean repeat) {
            return new Hint(repeat ? "Same as last share: Hypixel may refuse it" : label,
                    repeat || channel.equals("all chat") ? Tone.WARNING : Tone.SUCCESS, Optional.of(line));
        }
    }

    static Result build(ShareToken.Match match, String kind, Optional<Vec3> feet, List<Waypoint> saved,
                        String area, boolean areaNote) {
        String query = match.input().substring(match.end()).strip();
        int x, y, z;
        String note, preview;
        String name = "";
        if (kind.equals("here")) {
            if (feet.isEmpty()) return new Problem("Position unknown, try again");
            Vec3 point = feet.get();
            x = (int) Math.floor(point.x());
            y = (int) Math.floor(point.y());
            z = (int) Math.floor(point.z());
            note = query.isEmpty() && areaNote ? plain(area) : query;
            preview = "Here · " + x + " " + y + " " + z + (note.isEmpty() ? "" : " · " + note);
        } else {
            if (saved.isEmpty()) return new Problem("No waypoints here. Save one with /sbu waypoint add");
            Waypoint selected;
            if (query.isEmpty()) {
                if (feet.isEmpty()) return new Problem("Position unknown, try again");
                selected = saved.stream().min(Comparator.comparingDouble(w -> distance(feet.get(), w))).orElseThrow();
            } else {
                selected = saved.stream().filter(w -> w.name().equalsIgnoreCase(query)).findFirst().orElse(null);
                if (selected == null) {
                    var hits = saved.stream().filter(w -> w.name().regionMatches(true, 0, query, 0, query.length())).toList();
                    if (hits.isEmpty()) return new Problem("No waypoint \"" + query + "\" here");
                    if (hits.size() > 1) return new Problem(hits.size() + " waypoints start with \"" + query + "\", type more");
                    selected = hits.getFirst();
                }
            }
            x = selected.x();
            y = selected.y();
            z = selected.z();
            name = selected.name();
            note = name;
            preview = name + (feet.isPresent() ? " · " + Math.round(distance(feet.get(), selected)) + " m" : "");
        }
        String fill = String.format(Locale.ROOT, "x: %d, y: %d, z: %d", x, y, z)
                + (note.isEmpty() ? "" : " | " + note);
        String input = match.input();
        var line = new ShareToken.Match(input, match.channel(), match.start(), input.length()).apply(fill);
        if (line.isEmpty()) return new Problem("Message too long, shorten it");
        String suffix = " · Enter fills it in · " + match.channel() + (match.channel().equals("all chat") ? " (public)" : "");
        return new Ok(line.get(), clip(plain(preview), 80 - suffix.length()) + suffix, kind, match.channel(), x, y, z, name);
    }

    private static double distance(Vec3 point, Waypoint w) {
        return point.distanceTo(new Vec3(w.x(), w.y(), w.z()));
    }

    static String plain(String text) {
        StringBuilder out = new StringBuilder();
        ChatCoordPatterns.FORMAT.compiled().matcher(text).replaceAll("").codePoints()
                .filter(c -> !Character.isISOControl(c)).forEach(out::appendCodePoint);
        return out.toString().strip();
    }

    static String clip(String text, int limit) {
        if (text.length() <= limit) return text;
        return text.substring(0, Character.isHighSurrogate(text.charAt(limit - 1)) ? limit - 1 : limit).stripTrailing();
    }
}
