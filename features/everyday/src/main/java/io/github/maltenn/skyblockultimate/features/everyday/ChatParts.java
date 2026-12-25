package io.github.maltenn.skyblockultimate.features.everyday;

import static io.github.maltenn.skyblockultimate.features.everyday.ChatParts.Kind.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;

/** All offsets are UTF-16 indices into the untouched plain line. */
final class ChatParts {
    private ChatParts() {}

    enum Kind { CHANNEL, DIRECTION, LEVEL, EMBLEM, ISLAND, GUEST, RANK, NAME, BADGE, GUILD_RANK, SEPARATOR, MESSAGE }
    record Part(Kind kind, int start, int end) {}
    record Parts(String line, String channel, List<Part> tokens, boolean staff, boolean youtube) {
        Part find(Kind kind) {
            for (Part part : tokens) if (part.kind == kind) return part;
            return null;
        }

        Part digits() {
            Part level = find(LEVEL);
            return level == null ? null : new Part(LEVEL, level.start + 1, level.end - 1);
        }
    }

    static Optional<Parts> split(String line, String islandId) {
        if (line.indexOf(": ") < 0) return Optional.empty();
        boolean direct = line.startsWith("From ") || line.startsWith("To ");
        boolean channelled = line.startsWith("Party > ") || line.startsWith("Guild > ")
                || line.startsWith("Officer > ") || line.startsWith("Co-op > ");
        boolean local = !direct && !channelled;
        var key = channelled ? ChatFormatPatterns.CHANNEL
                : direct ? ChatFormatPatterns.PRIVATE : ChatFormatPatterns.PUBLIC;
        Matcher match = key.compiled().matcher(line);
        if (!match.matches()) return Optional.empty();

        List<Part> parts = new ArrayList<>();
        String channel;
        if (local) {
            channel = "public";
            if (match.start("level") >= 0) parts.add(new Part(LEVEL, match.start("level") - 1, match.end("level") + 1));
        } else if (direct) {
            channel = "private";
            add(parts, match, DIRECTION, "direction");
        } else {
            channel = match.group("channel");
            parts.add(new Part(CHANNEL, 0, match.end("channel") + 2));
        }
        if (!direct) add(parts, match, EMBLEM, "emblem");

        int rank = match.start("rank");
        int end = match.end("rank");
        boolean staff = false;
        boolean youtube = false;
        if (local && islandId.equals("private_island")) {
            int start = match.start("island");
            if (rank >= 0 && !ChatFormatPatterns.HYPIXEL_RANK.compiled().matcher(line).region(rank, end).matches()) {
                if (start < 0) start = rank;
                rank = -1;
            }
            if (start >= 0) {
                int limit = rank < 0 ? end : match.end("island");
                int firstEnd = line.indexOf(']', start) + 1;
                boolean guest = match.start("island") >= 0 ? match.start("guest") >= 0
                        : ChatFormatPatterns.GUEST.compiled().matcher(line).region(start, firstEnd).matches();
                parts.add(new Part(guest ? GUEST : ISLAND, start, firstEnd));
                if (firstEnd < limit) parts.add(new Part(ISLAND, firstEnd + 1, limit));
            }
        }
        if (rank >= 0) {
            staff = ChatFormatPatterns.STAFF_RANK.compiled().matcher(line).region(rank, end).matches();
            youtube = match.start("youtube") >= 0;
            // Away from home keep ambiguous extra brackets attached to the rank.
            if (local && !islandId.equals("private_island") && match.start("island") >= 0) {
                rank = match.start("island");
            }
            parts.add(new Part(RANK, rank, end));
        }
        add(parts, match, NAME, "name");
        if (!direct) add(parts, match, BADGE, "badge");
        if (!local && !direct) add(parts, match, GUILD_RANK, "guildRank");
        parts.add(new Part(SEPARATOR, match.start("message") - 2, match.start("message")));
        add(parts, match, MESSAGE, "message");
        return Optional.of(new Parts(line, channel, List.copyOf(parts), staff, youtube));
    }

    private static void add(List<Part> parts, Matcher match, Kind kind, String group) {
        if (match.start(group) >= 0) parts.add(new Part(kind, match.start(group), match.end(group)));
    }
}
