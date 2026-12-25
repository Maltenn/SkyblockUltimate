package io.github.maltenn.skyblockultimate.features.everyday;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Reads a task shared from SkyHanni or NotEnoughUpdates. Both copy one task as Base64 of a prefix and JSON (label,
 * seconds, the text to look for and how). What it asks for is turned into our own words: their regular expressions
 * become plain text with {@code *}, colour codes go, and a text they compare whole is looked for anywhere in the line.
 */
final class TodoImport {
    private static final List<String> PREFIXES = List.of("SH:CUSTOMTODO/", "NEU:CUSTOMTODO/");
    private static final ZoneId EASTERN = ZoneId.of("America/New_York");

    /** Far more than a real task has. Longer or deeper texts would only be there to do harm. */
    private static final int LONGEST = 1000, DEEPEST = 20;

    private TodoImport() {}

    static boolean is(String text) {
        return json(text) != null;
    }

    private static String json(String text) {
        try {
            String plain = new String(Base64.getDecoder().decode(text.strip()), StandardCharsets.UTF_8);
            return PREFIXES.stream().filter(plain::startsWith).findFirst().map(p -> plain.substring(p.length())).orElse(null);
        } catch (IllegalArgumentException noBase64) {
            return null;
        }
    }

    static TodoBook read(String text) {
        JsonObject o;
        try {
            o = JsonParser.parseString(json(text)).getAsJsonObject();
        } catch (JsonParseException | IllegalStateException e) {
            throw new IllegalArgumentException("This to-do code is damaged");
        }
        String target = string(o, "triggerTarget", "CHAT");
        String where = switch (target) {
            case "CHAT" -> "";
            case "ACTION_BAR", "ACTIONBAR" -> "bar: ";
            case "TAB_LIST", "TAB" -> "tab: ";
            case "SIDEBAR", "SCOREBOARD" -> "sidebar: ";
            default -> throw new IllegalArgumentException("This task reads the "
                    + target.toLowerCase(java.util.Locale.ROOT).replace('_', ' ') + ". Tasks here read chat, tab, sidebar and action bar");
        };
        // Old codes use && for a colour.
        String label = string(o, "label", "").replaceAll("(?:§|&&).", "").strip();
        if (label.isEmpty()) label = "Imported task";
        if (label.length() > 40) label = label.substring(0, 40).strip();
        String wanted = string(o, "trigger", "").replaceAll("§.", "").strip();
        if (wanted.length() > LONGEST || depth(wanted) > DEEPEST)
            throw new IllegalArgumentException("Its chat pattern is too long to use here");
        String chat = string(o, "triggerMatcher", "CONTAINS").equals("REGEX") ? words(wanted) : wanted.replace('*', ' ').strip();
        if (!chat.isEmpty() && !TodoWords.usable(chat)) throw new IllegalArgumentException("Its chat pattern is too broad to use here");
        if (!chat.isEmpty()) chat = where + chat;
        int count = Math.clamp(number(o, "totalTriggers", 1), 1, 100);
        long seconds = number(o, "timer", 0);
        String reset = "minutes";
        int hour = 0, hours = 0, minutes = 0;
        if (flag(o, "cronEnabled")) {
            var daily = java.util.regex.Pattern.compile("0 \\d{1,2} (\\d{1,2}) (\\*|\\?|\\d{1,2}(?:,\\d{1,2})*|L) \\* (?:\\*|\\?)(?: \\*)?")
                    .matcher(string(o, "cronExpression", "").strip());
            if (!daily.matches()) throw new IllegalArgumentException("Its schedule is not once a day. Add it by hand with /sbu todo edit");
            hour = hypixelHour(Integer.parseInt(daily.group(1)) % 24, ZoneId.systemDefault(), Instant.now());
            // A few hours of difference between the zones can put the reset on the day beside it, which is close enough.
            reset = daily.group(2).matches("[*?]") ? "daily" : daily.group(2).replace("L", "last");
        } else if (flag(o, "isResetOffset")) {
            // They count from midnight UTC, tasks here from midnight on Hypixel.
            reset = "daily";
            var day = Instant.now().atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay(ZoneOffset.UTC);
            hour = day.plusSeconds(seconds % 86_400).withZoneSameInstant(EASTERN).getHour();
        } else if (seconds % 3600 == 0 && seconds > 0 || seconds > 86_400) {
            reset = "hours";
            hours = (int) Math.min(168, (seconds + 3599) / 3600);
        } else {
            minutes = (int) Math.max(1, (seconds + 59) / 60);
        }
        String icon = string(o, "icon", "").strip();
        if (!icon.matches("[a-z0-9_.-]{1,64}|[A-Z0-9_:;]{1,64}")) icon = "";
        var book = new TodoBook("");
        book.add(new TodoTask(ListIds.free(label, "task", 24, taken -> false), label, reset, hour, hours, count,
                "", "", "", chat, List.of(), minutes, icon));
        return book;
    }

    /** Their schedule goes by the computer's clock, tasks here by Hypixel's. */
    static int hypixelHour(int hour, ZoneId zone, Instant now) {
        return now.atZone(zone).withHour(hour).withMinute(0).withZoneSameInstant(EASTERN).getHour();
    }

    /** How deep the brackets go. */
    private static int depth(String regex) {
        int depth = 0, most = 0;
        for (int i = 0; i < regex.length(); i++) {
            if (regex.charAt(i) == '(') most = Math.max(most, ++depth);
            else if (regex.charAt(i) == ')' && depth > 0) depth--;
        }
        return most;
    }

    private static String string(JsonObject o, String key, String otherwise) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : otherwise;
    }

    private static int number(JsonObject o, String key, int otherwise) {
        try {
            return o.has(key) ? o.get(key).getAsInt() : otherwise;
        } catch (RuntimeException e) {
            return otherwise;
        }
    }

    private static boolean flag(JsonObject o, String key) {
        return string(o, key, "false").equals("true");
    }

    /** A regular expression in plain words. What stands for changing text becomes {@code *}. */
    static String words(String regex) {
        var out = new ArrayList<String>();
        for (String one : split(regex)) {
            String words = plain(one).replaceAll("(?:\\s*\\*)+\\s*", " * ").strip();
            words = words.replaceAll("^(?:\\* ?)+|(?: ?\\*)+$", "").strip();
            if (words.isEmpty()) return "";
            if (!out.contains(words)) out.add(words);
        }
        return String.join(" | ", out);
    }

    /** The choices at the top, not those inside brackets. */
    private static List<String> split(String regex) {
        var out = new ArrayList<String>();
        int depth = 0, from = 0;
        for (int i = 0; i < regex.length(); i++) {
            char c = regex.charAt(i);
            if (c == '\\') i++;
            else if (c == '(') depth++;
            else if (c == ')') depth--;
            else if (c == '|' && depth == 0) {
                out.add(regex.substring(from, i));
                from = i + 1;
            }
        }
        out.add(regex.substring(from));
        return out;
    }

    private static String plain(String regex) {
        var out = new StringBuilder();
        int i = 0;
        while (i < regex.length()) {
            char c = regex.charAt(i);
            String piece;
            if (c == '\\' && i + 1 < regex.length()) {
                char next = regex.charAt(i + 1);
                piece = next == 's' ? " " : next == 'b' ? "" : Character.isLetterOrDigit(next) ? "*" : "" + next;
                i += 2;
            } else if (c == '[') {
                int end = regex.indexOf(']', i + 2);
                piece = "*";
                i = end < 0 ? regex.length() : end + 1;
            } else if (c == '(') {
                int depth = 0, end = i;
                for (; end < regex.length(); end++) {
                    char d = regex.charAt(end);
                    if (d == '\\') end++;
                    else if (d == '(') depth++;
                    else if (d == ')' && --depth == 0) break;
                }
                String inside = regex.substring(i + 1, Math.min(end, regex.length()));
                boolean around = inside.startsWith("?=") || inside.startsWith("?!") || inside.startsWith("?<=") || inside.startsWith("?<!");
                piece = around ? "" : shared(split(inside.replaceFirst("^\\?(?::|<\\w+>)", "")).stream().map(TodoImport::plain).toList());
                i = Math.min(end, regex.length() - 1) + 1;
            } else if (c == '^' || c == '$') {
                piece = "";
                i++;
            } else {
                piece = c == '.' ? "*" : "" + c;
                i++;
            }
            // How often: a piece that may be missing or come again is no fixed text.
            if (i < regex.length() && "?*+{".indexOf(regex.charAt(i)) >= 0) {
                boolean once = regex.charAt(i) == '+';
                if (!(once && piece.equals(" "))) piece = piece.isEmpty() ? "" : once && !piece.equals("*") ? piece + "*" : "*";
                if (regex.charAt(i) == '{') i = Math.max(i, regex.indexOf('}', i));
                i++;
                if (i < regex.length() && "?+".indexOf(regex.charAt(i)) >= 0) i++;
            }
            out.append(piece);
        }
        return out.toString();
    }

    /** What all choices start and end with, and {@code *} between. */
    private static String shared(List<String> choices) {
        String first = choices.getFirst();
        if (choices.size() == 1) return first;
        int start = 0, end = 0, shortest = choices.stream().mapToInt(String::length).min().orElse(0);
        while (start < shortest && same(choices, start, false)) start++;
        while (end < shortest - start && same(choices, end, true)) end++;
        // Whole words only: "Green" and "Golden" share no G.
        if (start < shortest) start = first.lastIndexOf(' ', start - 1) + 1;
        String tail = first.substring(first.length() - end);
        if (end < first.length() && tail.indexOf(' ') >= 0) tail = tail.substring(tail.indexOf(' '));
        else if (end < shortest) tail = "";
        return first.substring(0, start) + "*" + tail;
    }

    private static boolean same(List<String> choices, int at, boolean fromEnd) {
        return choices.stream().map(s -> s.charAt(fromEnd ? s.length() - 1 - at : at)).distinct().count() == 1;
    }
}
