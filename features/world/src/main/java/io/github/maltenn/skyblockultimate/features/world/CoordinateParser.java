package io.github.maltenn.skyblockultimate.features.world;

import java.util.Optional;
import java.util.regex.Pattern;

/** Scan a player's message, giving explicit axes priority over any unlabelled numbers. */
record CoordinateParser(boolean allowBare) {
    static final int MAX_HORIZONTAL = 10_000;
    /** The narrow space inside a number, as French and others write 1 250 000. */
    private static final Pattern THOUSANDS = Pattern.compile("(?<=[0-9])\u202f(?=[0-9]{3}(?![0-9]))");

    record Found(int x, int y, int z, String note) {}
    private record NumberAt(int block, int end) {}

    Optional<Found> parse(String message) {
        // Every accepted form has three numbers. Removing formatting cannot add digits.
        int digits = 0;
        for (int i = 0; i < message.length() && digits < 3; i++) {
            if (digit(message.charAt(i))) digits++;
        }
        if (digits < 3) return Optional.empty();
        String plain = ChatCoordPatterns.FORMAT.compiled().matcher(message).replaceAll("");
        if (plain.indexOf('\u202f') >= 0) plain = THOUSANDS.matcher(plain).replaceAll("");
        String text = ChatCoordPatterns.SPACE.compiled().matcher(plain).replaceAll(" ");
        var sbo = ChatCoordPatterns.SBO.compiled().matcher(text);
        if (sbo.matches()) text = sbo.group("body");
        var spawn = ChatCoordPatterns.INQUISITOR.compiled().matcher(text);
        if (spawn.matches()) {
            // Treat the explicit Coords label like axes, including small numbers near the origin.
            var point = triple("x:" + spawn.group("x") + " y:" + spawn.group("y") + " z:" + spawn.group("z"), 0, true);
            if (point == null) return Optional.empty();
            return Optional.of(new Found(point.x, point.y, point.z, "Minos Inquisitor " + spawn.group("area").strip()));
        }
        for (int i = 0; i < text.length(); i++) {
            if (Character.toLowerCase(text.charAt(i)) != 'x' || Character.isLetterOrDigit(at(text, i - 1))) continue;
            Found found = triple(text, i, true);
            if (found != null) return Optional.of(found);
        }
        if (!allowBare) return Optional.empty();
        Found only = null;
        for (int i = 0; i < text.length(); i++) {
            if (!startsNumber(text, i) || !boundary(text, i)) continue;
            Found found = triple(text, i, false);
            if (found == null) continue;
            if (only != null) return Optional.empty();
            only = found;
        }
        return Optional.ofNullable(only);
    }

    private static boolean boundary(String s, int i) {
        char before = at(s, i - 1);
        if (Character.isLetterOrDigit(before) || ".,+/:#$-".indexOf(before) >= 0) return false;
        // Do not restart on the last three numbers of a longer run.
        int previous = i - 1;
        if (before == ' ') {
            previous--;
            if (at(s, previous) == ',') previous--;
            if (digit(at(s, previous))) return false;
        }
        return true;
    }

    private static Found triple(String s, int start, boolean labelled) {
        NumberAt x = number(s, start, labelled ? 'x' : 0);
        if (x == null) return null;
        NumberAt y = number(s, separator(s, x.end, labelled), labelled ? 'y' : 0);
        if (y == null) return null;
        NumberAt z = number(s, separator(s, y.end, labelled), labelled ? 'z' : 0);
        if (z == null || Math.abs(x.block) > MAX_HORIZONTAL || Math.abs(z.block) > MAX_HORIZONTAL
                || y.block < -64 || y.block > 319) return null;
        int end = z.end;
        char next = at(s, end);
        if ((next == '.' || next == ',') && digit(at(s, end + 1))) return null;
        if (!labelled) {
            if ("%:/".indexOf(next) >= 0 || startsNumber(s, separator(s, end, false))) return null;
            if (Math.abs(x.block) < 10 && Math.abs(y.block) < 10 && Math.abs(z.block) < 10) return null;
        }
        int left = start - 1;
        if (at(s, left) == ' ') left--;
        int right = skipSpace(s, end);
        if ((at(s, left) == '(' && at(s, right) == ')') || (at(s, left) == '[' && at(s, right) == ']')) {
            start = left;
            end = right + 1;
        }
        String note = trim(s.substring(0, start)) + " " + trim(s.substring(end));
        return new Found(x.block, y.block, z.block, note.strip());
    }

    private static String trim(String part) {
        return ChatCoordPatterns.EDGE.compiled().matcher(part).replaceAll("");
    }

    private static int separator(String s, int i, boolean labelled) {
        int start = i;
        if (labelled) {
            while (" ,|/".indexOf(at(s, i)) >= 0) i++;
            return i == start ? -1 : i;
        }
        if (at(s, i) == ',') i++;
        return at(s, i) == ' ' ? i + 1 : -1;
    }

    private static NumberAt number(String s, int i, char axis) {
        if (i < 0) return null;
        if (axis != 0) {
            if (Character.toLowerCase(at(s, i)) != axis) return null;
            i = skipSpace(s, i + 1);
            if (at(s, i) != ':' && at(s, i) != '=') return null;
            i = skipSpace(s, i + 1);
        }
        int start = i;
        if (at(s, i) == '-') i++;
        int whole = i;
        while (digit(at(s, i))) i++;
        if (i == whole || i - whole > 7) return null;
        if (at(s, i) == '.' && digit(at(s, i + 1))) {
            int fraction = ++i;
            while (digit(at(s, i))) i++;
            if (i - fraction > 3) return null;
        }
        if (Character.isLetterOrDigit(at(s, i))) return null;
        return new NumberAt((int) Math.floor(Double.parseDouble(s.substring(start, i))), i);
    }

    private static boolean startsNumber(String s, int i) {
        return digit(at(s, i)) || (at(s, i) == '-' && digit(at(s, i + 1)));
    }

    private static boolean digit(char c) {
        return c >= '0' && c <= '9';
    }

    private static int skipSpace(String s, int i) {
        return at(s, i) == ' ' ? i + 1 : i;
    }

    private static char at(String s, int i) {
        return i < 0 || i >= s.length() ? 0 : s.charAt(i);
    }
}
