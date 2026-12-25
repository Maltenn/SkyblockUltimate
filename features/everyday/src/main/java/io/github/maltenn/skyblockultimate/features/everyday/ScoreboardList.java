package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.hud.SidebarLines;
import io.github.maltenn.skyblockultimate.api.setting.ScopedRows;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.Sidebar;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.DisplayMasks;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The scoreboard's lines as they are now, and the player's own, for the editor ({@code /sbu scoreboard edit}). */
public final class ScoreboardList implements EditList {
    private static final Map<String, String> NAMES = Map.of("date", "SkyBlock date", "time", "SkyBlock time", "area", "Place",
            "area_detail", "Under the place", "server", "Real date and server", "profile_mode", "Profile type",
            "footer", "Website");
    /** Ready-made lines, by the word they show with. */
    static final Map<String, String> READY = ready(
            "Bank", "{skyblock.bank:short}",
            "Accessory Power", "{accessory.magical_power:comma}",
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
    private final Settings settings;
    private final SkyblockState state;
    private final SidebarLines lines;
    private final DisplayMasks masks;
    private final Values values;

    public ScoreboardList(Settings settings, SkyblockState state, SidebarLines lines, DisplayMasks masks, Values values) {
        this.settings = settings;
        this.state = state;
        this.lines = lines;
        this.masks = masks;
        this.values = values;
    }

    /** The island the player is on, as a list of its own is saved under; empty outside SkyBlock. */
    static String island(Values values) {
        String id = Islands.id(values.get(SkyblockValues.ISLAND).orElse(""));
        return ScopedRows.valid(id) ? id : "";
    }

    /** The island whose own list is edited, or empty for the list that counts everywhere. */
    String scope() {
        String here = island(values);
        return ScopedRows.has(settings.get(ScoreboardLines.LINES), here) ? here : "";
    }

    static String islandName(String id) {
        return Character.toUpperCase(id.charAt(0)) + id.substring(1).replace('_', ' ');
    }

    @Override public String title() {
        String scope = scope();
        return scope.isEmpty() ? "Scoreboard lines" : "Scoreboard lines: " + islandName(scope) + " only";
    }
    @Override public String hint() { return "Pick a line or write your own, such as Bank: {skyblock.bank:short}"; }
    @Override public boolean ordered() { return true; }
    @Override public boolean removable(String id) { return id.startsWith("#"); }

    private ScoreboardBook book() {
        return new ScoreboardBook(ScopedRows.rows(settings.get(ScoreboardLines.LINES), island(values)));
    }

    private void save(ScoreboardBook book) {
        settings.set(ScoreboardLines.LINES, ScopedRows.with(settings.get(ScoreboardLines.LINES), scope(), book.save()));
    }

    private static Map<String, String> ready(String... pairs) {
        var lines = new LinkedHashMap<String, String>();
        for (int i = 0; i < pairs.length; i += 2) lines.put(pairs[i], pairs[i] + ": " + pairs[i + 1]);
        return Collections.unmodifiableMap(lines);
    }

    /** The ready-made line of that name, or the text itself. */
    static String line(String typed) {
        return READY.entrySet().stream().filter(ready -> ready.getKey().equalsIgnoreCase(typed.strip()))
                .map(Map.Entry::getValue).findFirst().orElse(typed);
    }

    static String name(String kind) {
        return NAMES.getOrDefault(kind, Character.toUpperCase(kind.charAt(0)) + kind.substring(1).replace('_', ' '));
    }

    @Override public List<Entry> entries() {
        var book = book();
        Sidebar board = state.sidebar();
        var entries = new LinkedHashMap<String, Entry>();
        for (var part : ScoreboardPlan.parts(board, book)) {
            String id = part.id();
            entries.computeIfAbsent(id, _ -> part.lines().isEmpty() ? own(id, book.own.get(id))
                    : line(id, part.lines().stream().map(i -> masked(board.lines().get(i))).collect(Collectors.joining(" / ")),
                            !book.hidden.contains(id)));
        }
        for (String id : book.hidden) entries.computeIfAbsent(id, _ -> line(id, "Not on the scoreboard now", false));
        return List.copyOf(entries.values());
    }

    private static Entry line(String id, String now, boolean shown) {
        return new Entry(id, name(id), now, shown, List.of(Field.onOff("on", "Show", shown)));
    }

    private Entry own(String id, ScoreboardBook.Own own) {
        var filled = ScoreboardPlan.filled(own.text(), lines::fill);
        return new Entry(id, filled.map(text -> text.replaceAll("§.", "")).orElse(own.text()),
                filled.isPresent() ? "Yours" : "Yours, waits for its value", own.on(),
                List.of(new Field("text", "Text", Type.LINE, own.text()), Field.onOff("on", "Show", own.on())));
    }

    private String masked(String line) {
        var out = new StringBuilder(line);
        for (var mask : masks.masks(DisplayMasks.Surface.SIDEBAR, line)) out.replace(mask.start(), mask.end(), mask.with());
        return out.toString();
    }

    @Override public void set(String id, String field, String value) {
        var book = book();
        var own = book.own.get(id);
        if (own != null) {
            book.own.put(id, field.equals("text") ? new ScoreboardBook.Own(text(value), own.on())
                    : new ScoreboardBook.Own(own.text(), value.equals("true")));
        } else if (!id.startsWith("#") && field.equals("on")) {
            if (value.equals("true")) book.hidden.remove(id);
            else book.hidden.add(id);
        }
        save(book);
    }

    /** A line that can be shown, or a reason for the player. */
    private String text(String typed) {
        String text = typed.strip();
        if (text.isEmpty()) throw new IllegalArgumentException("Type the text of the line");
        if (text.length() > ScoreboardBook.TEXT_LIMIT) {
            throw new IllegalArgumentException("At most " + ScoreboardBook.TEXT_LIMIT + " characters");
        }
        if (text.chars().anyMatch(c -> Character.isISOControl(c) || c == '§')) {
            throw new IllegalArgumentException("Use plain text, with &a for a color");
        }
        lines.fill(text);
        return text;
    }

    @Override public void remove(String id) {
        var book = book();
        if (book.own.remove(id) == null) return;
        book.order.remove(id);
        save(book);
    }

    @Override public List<Field> blank() {
        var options = new ArrayList<Option>();
        options.add(new Option("", "My own"));
        READY.keySet().forEach(name -> options.add(new Option(name, name)));
        return List.of(new Field("pick", "Line", Type.CHOICE, "Bank", options),
                new Field("text", "Text", Type.LINE, "", "Instead of the one above"));
    }

    @Override public String add(Map<String, String> values) {
        var book = book();
        String typed = values.getOrDefault("text", "");
        String text = text(typed.isBlank() ? READY.getOrDefault(values.getOrDefault("pick", ""), "") : typed);
        if (book.own.values().stream().anyMatch(own -> own.text().equals(text))) {
            throw new IllegalArgumentException("That line is there already");
        }
        String id = book.add(text);
        save(book);
        return id;
    }

    @Override public String move(String id, int by) {
        var shown = entries().stream().map(Entry::id).toList();
        int at = shown.indexOf(id);
        if (at < 0 || at + by < 0 || at + by >= shown.size()) return id;
        String other = shown.get(at + by);
        if (ScoreboardPlan.fixed(id) || ScoreboardPlan.fixed(other)) {
            throw new IllegalArgumentException("Date, place, coins and the website keep their place");
        }
        var book = book();
        var now = new ArrayList<>(ScoreboardPlan.parts(state.sidebar(), book).stream().map(ScoreboardPlan.Part::id)
                .filter(part -> !ScoreboardPlan.fixed(part)).distinct().toList());
        int from = now.indexOf(id);
        int to = now.indexOf(other);
        if (from < 0 || to < 0) throw new IllegalArgumentException("That line is not on the scoreboard now");
        now.set(from, other);
        now.set(to, id);
        book.order(now);
        save(book);
        return id;
    }
}
