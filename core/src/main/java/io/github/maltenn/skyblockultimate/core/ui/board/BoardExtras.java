package io.github.maltenn.skyblockultimate.core.ui.board;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.ui.EditList.Option;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The scoreboard lines the player adds to the server's own: a word and a text with values in braces, saved as
 * {@code Bank={skyblock.bank:short};Ping={connection.ping}}. A line is left out while a value of it is unknown,
 * while they are all zero, and while the server sends a line of the same word itself.
 */
public record BoardExtras(Map<String, Template> lines) {
    static final int MOST = 12;
    private static final int LONGEST = 24;
    static final BoardExtras NONE = new BoardExtras(Map.of());

    /** Ready-made lines, by the word they show with. */
    static final Map<String, String> READY = ready(
            "Bank", "{skyblock.bank:short}",
            "Magical Power", "{accessory.magical_power:comma}",
            "Power stone", "{accessory.power}",
            "Pet", "{pet.name}",
            "Cookie", "{cookie.seconds_left:time}",
            "Arrows", "{quiver.arrows:comma}",
            "Party", "{party.size}",
            "Mayor", "{mayor.name}",
            "Mithril Powder", "{mining.powder_mithril:short}",
            "Gemstone Powder", "{mining.powder_gemstone:short}",
            "Glacite Powder", "{mining.powder_glacite:short}",
            "Cold", "{mining.cold}",
            "North Stars", "{skyblock.north_stars:comma}",
            "Dark Auction", "{event.dark_auction.seconds:time}",
            "My clock", "{clock.local}",
            "Ping", "{connection.ping} ms");

    public BoardExtras {
        lines = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(lines));
    }

    private static Map<String, String> ready(String... pairs) {
        var map = new LinkedHashMap<String, String>();
        for (int i = 0; i < pairs.length; i += 2) map.put(pairs[i], pairs[i + 1]);
        return java.util.Collections.unmodifiableMap(map);
    }

    static List<Option> options() {
        var options = new ArrayList<Option>();
        options.add(new Option("", "My own"));
        READY.keySet().forEach(name -> options.add(new Option(name, name)));
        return options;
    }

    /** Leaves out what it cannot read, so one bad entry does not take the others along. */
    public static BoardExtras parse(String text) {
        var lines = new LinkedHashMap<String, Template>();
        for (String entry : text.split(";")) {
            int at = entry.indexOf('=');
            if (at < 1 || lines.size() >= MOST) continue;
            try {
                lines.put(entry.substring(0, at).strip(), template(entry.substring(at + 1)));
            } catch (IllegalArgumentException unreadable) {
                // The rest still shows.
            }
        }
        return lines.isEmpty() ? NONE : new BoardExtras(lines);
    }

    /** A text whose values can exist: a name no value can have would be an error with every look at the scoreboard. */
    private static Template template(String text) {
        var template = Template.parse(text);
        for (String name : template.names()) {
            try {
                Id.of(name);
            } catch (IllegalArgumentException wrong) {
                throw new IllegalArgumentException("There is no value " + name + ", names look like skyblock.bank");
            }
        }
        return template;
    }

    public String save() {
        var parts = new ArrayList<String>();
        lines.forEach((word, text) -> parts.add(word + "=" + text.source()));
        return String.join(";", parts);
    }

    /** @throws IllegalArgumentException with a message for the player */
    BoardExtras with(String name, String text) {
        String word = name.replace(';', ' ').replace('=', ' ').strip();
        while (word.startsWith("-") || word.startsWith("#") || word.startsWith("+")) word = word.substring(1).strip();
        if (word.isEmpty()) throw new IllegalArgumentException("Give the line a name");
        if (word.length() > LONGEST) throw new IllegalArgumentException("A name has at most " + LONGEST + " characters");
        if (text.isBlank()) throw new IllegalArgumentException("Write what it shows, such as {skyblock.bank:short}");
        if (!lines.containsKey(word) && lines.size() >= MOST) {
            throw new IllegalArgumentException("At most " + MOST + " lines of your own");
        }
        var next = new LinkedHashMap<>(lines);
        next.put(word, template(text.replace(';', ',').strip()));
        return new BoardExtras(next);
    }

    BoardExtras without(String word) {
        var next = new LinkedHashMap<>(lines);
        next.remove(word);
        return new BoardExtras(next);
    }

    /** The board with these lines under the server's. */
    public Board apply(Board board, Function<String, Object> lookup, int argb) {
        if (lines.isEmpty()) return board;
        var rows = new ArrayList<>(board.rows());
        for (var line : lines.entrySet()) {
            String said = said(line.getValue(), lookup);
            if (said == null || has(board, line.getKey())) continue;
            rows.add(new Board.Value(line.getKey(), said, argb, null, false));
        }
        return rows.size() == board.rows().size() ? board
                : new Board(board.title(), board.place(), board.icon(), board.when(), board.tint(), rows);
    }

    private static String said(Template text, Function<String, Object> lookup) {
        var names = text.names();
        boolean something = names.isEmpty();
        for (String name : names) {
            Object value = lookup.apply(name);
            if (value == null || value.toString().isBlank()) return null;
            something |= !(value instanceof Number number) || number.doubleValue() != 0;
        }
        return something ? text.render(lookup) : null;
    }

    private static boolean has(Board board, String word) {
        for (Board.Row row : board.rows()) {
            if (row instanceof Board.Value value && value.label().equals(word)
                    || row instanceof Board.Heading heading && heading.word().equals(word)) return true;
        }
        return false;
    }
}
