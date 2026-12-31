package io.github.maltenn.skyblockultimate.core.text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SkyBlock's short, fixed phrases in another language (docs/languages.md): whole lines only, never a word inside a
 * sentence. The file has one phrase in a line, {@code English = own}, under headings. A heading that is no {@link Place}
 * names a list of words, which a phrase uses by that name: {@code {button} to {action}!}. {@code {n}} is a number with
 * its signs and icons, any other name without a list, such as {@code {text}}, is whatever stands there. Immutable.
 */
public final class Glossary {
    /** Where a phrase counts. Those under {@code [any]} count everywhere. */
    public enum Place { LINES, NAMES, CHAT, NPC }

    /**
     * A part of the translated line.
     *
     * @param own the new words, in the style of the letter at {@code from}; null for the game's own letters from
     *     {@code from} to {@code to}
     */
    public record Piece(String own, int from, int to) {}

    private static final int LONGEST = 200;
    private static final int MOST = 4000;
    private static final String NUMBER = "n";
    private static final String ANY = "any";
    private static final Pattern HOLE = Pattern.compile("\\{([a-z]+)(\\d*)}");
    private static final Pattern HEADING = Pattern.compile("\\[([a-z]+)]");
    private static final String SPEAKER = "[NPC] ";

    /** Text, or a hole: {@code hole} is its whole name, {@code list} the name without its number. */
    private record Part(String text, String hole, String list) {}

    private record Phrase(List<Part> english, List<Part> own) {}

    private record Entry(String heading, String english, String own) {}

    private final List<Entry> entries;
    private final Map<String, Map<String, String>> words = new HashMap<>();
    /** Phrases without holes. */
    private final Map<Place, Map<String, String>> whole = new HashMap<>();
    /** Phrases with holes by their first letter; 0 for those that begin with a hole. */
    private final Map<Place, Map<Character, List<Phrase>>> open = new HashMap<>();

    private Glossary(List<Entry> entries, Consumer<String> problems) {
        this.entries = List.copyOf(entries);
        for (Place place : Place.values()) {
            whole.put(place, new HashMap<>());
            open.put(place, new HashMap<>());
        }
        for (Entry entry : entries) {
            if (places(entry.heading()).isEmpty()) {
                // The first one counts: a player's own words come before the bundled ones.
                words.computeIfAbsent(entry.heading(), name -> new HashMap<>()).putIfAbsent(entry.english(), entry.own());
            }
        }
        for (Entry entry : entries) {
            for (Place place : places(entry.heading())) phrase(place, entry, problems);
        }
    }

    private static List<Place> places(String heading) {
        if (heading.equals(ANY)) return List.of(Place.values());
        for (Place place : Place.values()) {
            if (place.name().toLowerCase(Locale.ROOT).equals(heading)) return List.of(place);
        }
        return List.of();
    }

    private void phrase(Place place, Entry entry, Consumer<String> problems) {
        List<Part> english = parts(entry.english());
        List<Part> own = parts(entry.own());
        if (english.stream().allMatch(part -> part.hole() == null) && own.stream().allMatch(part -> part.hole() == null)) {
            whole.get(place).putIfAbsent(entry.english(), entry.own());
            return;
        }
        Set<String> holes = new HashSet<>();
        for (int i = 0; i < english.size(); i++) {
            Part part = english.get(i);
            if (part.hole() == null) continue;
            if (!holes.add(part.hole())) {
                problems.accept("Twice {" + part.hole() + "} in: " + entry.english());
                return;
            }
        }
        for (Part part : own) {
            if (part.hole() != null && !holes.contains(part.hole())) {
                problems.accept("No {" + part.hole() + "} in the English of: " + entry.own());
                return;
            }
        }
        Part first = english.getFirst();
        open.get(place).computeIfAbsent(first.hole() == null ? first.text().charAt(0) : 0, letter -> new ArrayList<>())
                .add(new Phrase(english, own));
    }

    private static List<Part> parts(String text) {
        var parts = new ArrayList<Part>();
        Matcher hole = HOLE.matcher(text);
        int from = 0;
        while (hole.find()) {
            if (hole.start() > from) parts.add(new Part(text.substring(from, hole.start()), null, null));
            parts.add(new Part(null, hole.group(1) + hole.group(2), hole.group(1)));
            from = hole.end();
        }
        if (from < text.length()) parts.add(new Part(text.substring(from), null, null));
        return parts;
    }

    /**
     * @param problems told about each line that cannot be used; the others still count
     */
    public static Glossary read(String file, Consumer<String> problems) {
        var entries = new ArrayList<Entry>();
        String heading = ANY;
        int number = 0;
        for (String raw : file.split("\\R")) {
            number++;
            String line = raw.strip();
            if (number == 1 && line.startsWith("\uFEFF")) line = line.substring(1).strip(); // Windows Notepad
            if (line.isEmpty() || line.startsWith("#")) continue;
            Matcher found = HEADING.matcher(line);
            if (found.matches()) {
                heading = found.group(1);
                continue;
            }
            int cut = line.indexOf(" = ");
            String english = cut < 0 ? "" : line.substring(0, cut).strip();
            String own = cut < 0 ? "" : line.substring(cut + 3).strip();
            if (!usable(english) || !usable(own)) {
                problems.accept("Line " + number + " is not \"English = your words\"");
            } else if (entries.size() >= MOST) {
                problems.accept("Only the first " + MOST + " phrases are used");
                break;
            } else {
                entries.add(new Entry(heading, english, own));
            }
        }
        return new Glossary(entries, problems);
    }

    static boolean usable(String text) {
        return !text.isBlank() && text.length() <= LONGEST && text.indexOf('§') < 0
                && text.codePoints().noneMatch(Character::isISOControl);
    }

    /** These phrases first, then the ones of {@code other}. */
    public Glossary over(Glossary other) {
        var both = new ArrayList<>(entries);
        both.addAll(other.entries);
        return new Glossary(both, problem -> { });
    }

    public int size() {
        return entries.size();
    }

    /** The English side of every phrase under a heading. */
    public List<String> english(String heading) {
        return entries.stream().filter(entry -> entry.heading().equals(heading)).map(Entry::english).toList();
    }

    /** The headings in use. */
    public Set<String> headings() {
        var found = new HashSet<String>();
        for (Entry entry : entries) found.add(entry.heading());
        return found;
    }

    /** One word of a list, such as a statistic's name. */
    public Optional<String> word(String list, String english) {
        var known = words.get(list);
        if (known == null) return Optional.empty();
        String own = known.get(english);
        // A word written small in the file stands for every spelling of it.
        return Optional.ofNullable(own != null ? own : known.get(english.toLowerCase(Locale.ROOT)));
    }

    /** The line in the other language, or an empty list when it stays as it is. Space around it is kept. */
    public List<Piece> line(Place place, String line) {
        int from = 0;
        int to = line.length();
        while (from < to && Character.isWhitespace(line.charAt(from))) from++;
        while (to > from && Character.isWhitespace(line.charAt(to - 1))) to--;
        if (from == to || to - from > LONGEST) return List.of();
        if (place == Place.CHAT && line.startsWith(SPEAKER, from)) {
            int said = line.indexOf(": ", from);
            if (said < 0) return List.of();
            from = said + 2;
            place = Place.NPC;
        }
        var pieces = new ArrayList<Piece>();
        if (from > 0) pieces.add(new Piece(null, 0, from));
        String core = line.substring(from, to);
        String fixed = whole.get(place).get(core);
        if (fixed != null) {
            pieces.add(new Piece(fixed, from, to));
        } else {
            if (core.isEmpty()) return List.of();
            var letters = open.get(place);
            if (!(fits(letters.get(core.charAt(0)), core, from, pieces) || fits(letters.get((char) 0), core, from, pieces))) {
                return List.of();
            }
        }
        if (to < line.length()) pieces.add(new Piece(null, to, line.length()));
        return List.copyOf(pieces);
    }

    private boolean fits(List<Phrase> phrases, String line, int shift, List<Piece> out) {
        if (phrases == null) return false;
        for (Phrase phrase : phrases) {
            var held = new HashMap<String, int[]>();
            if (!match(phrase.english(), 0, line, 0, held)) continue;
            int at = 0;
            for (Part part : phrase.own()) {
                if (part.hole() == null) {
                    out.add(new Piece(part.text(), shift + at, shift + at));
                    continue;
                }
                int[] range = held.get(part.hole());
                String own = words.containsKey(part.list())
                        ? word(part.list(), line.substring(range[0], range[1])).orElseThrow() : null;
                out.add(new Piece(own, shift + range[0], shift + range[1]));
                at = Math.min(range[1], line.length() - 1);
            }
            return true;
        }
        return false;
    }

    /** The shortest text in each hole that lets the rest fit. */
    private boolean match(List<Part> parts, int index, String line, int at, Map<String, int[]> held) {
        if (index == parts.size()) return at == line.length();
        Part part = parts.get(index);
        if (part.hole() == null) {
            return line.startsWith(part.text(), at) && match(parts, index + 1, line, at + part.text().length(), held);
        }
        String next = index + 1 < parts.size() ? parts.get(index + 1).text() : null;
        for (int end = at + 1; end <= line.length(); end++) {
            if (index + 1 == parts.size()) {
                end = line.length();
            } else if (next != null) {
                end = line.indexOf(next, end);
                if (end < 0) return false;
            }
            if (holds(part, line, at, end) && match(parts, index + 1, line, end, held)) {
                held.put(part.hole(), new int[] {at, end});
                return true;
            }
        }
        return false;
    }

    private boolean holds(Part part, String line, int from, int to) {
        if (words.containsKey(part.list())) return word(part.list(), line.substring(from, to)).isPresent();
        if (!part.list().equals(NUMBER)) return true;
        boolean digit = false;
        for (int i = from; i < to; i++) {
            char c = line.charAt(i);
            digit |= Character.isDigit(c);
            if (Character.isLetter(c) && "kMBxhms".indexOf(c) < 0) return false;
        }
        return digit;
    }
}
