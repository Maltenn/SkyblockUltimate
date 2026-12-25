package io.github.maltenn.skyblockultimate.domain.tab;

import io.github.maltenn.skyblockultimate.api.skyblock.PetPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.domain.item.LorePatterns;
import io.github.maltenn.skyblockultimate.domain.text.CleanText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;

/**
 * The order in which our tab list shows Hypixel's lines (Marc, round 15: players on the left,
 * everything else on the right, always sorted the same way). Hypixel mixes the place, your profile,
 * this island's widgets, your skills and the events, in an order that changes per island, and
 * repeats the player heading over an empty column. Here every line gets one place:
 *
 * <ul>
 *   <li>the player lists, each heading once;
 *   <li>the strip: where you are, your profile, your pet;
 *   <li>the groups: this place first, then you (skills, stats), then what is coming up.
 * </ul>
 *
 * <p>Nothing is dropped: a line the strip does not show stays in a group, and a widget we do not know
 * counts as part of this place. Pure; lines are named by their slot so the caller can draw the
 * original text with its colours and heads.
 */
public final class TabSheet {
    /** The heading over what is left of the Area section, whose first line stands in the strip. */
    public static final String HERE = "This place";
    private static final Set<String> YOU = Set.of("Skills", "Stats");
    private static final Set<String> SOON = Set.of("Event", "Election", "Fire Sales");

    /** A group of lines: a heading, what the heading itself says after the colon, and the slots under it. */
    public record Group(Part part, String title, String value, List<Integer> slots) {
        public Group {
            slots = List.copyOf(slots);
        }
    }

    /** What a group is about, for its colour and place. */
    public enum Part { PLAYERS, HERE, YOU, SOON }

    /** One block of the strip: a name and a quiet line under it. */
    public record Block(String title, String detail) {
    }

    /** Players on the left; the strip and the groups on the right. */
    public record Plan(List<Group> players, List<Block> strip, List<Group> groups) {
        public Plan {
            players = List.copyOf(players);
            strip = List.copyOf(strip);
            groups = List.copyOf(groups);
        }
    }

    private final PatternCatalog catalog;

    public TabSheet(PatternCatalog catalog) {
        this.catalog = catalog;
    }

    /** The plan, or empty when this is not Hypixel's usual SkyBlock list (a dungeon, a loading server). */
    public Optional<Plan> plan(List<String> slots) {
        List<Group> players = new ArrayList<>();
        List<Widget> widgets = new ArrayList<>();
        boolean inPlayers = false;
        Widget open = null;
        for (int i = 0; i < slots.size(); i++) {
            String cleaned = CleanText.clean(slots.get(i));
            String text = cleaned.strip();
            if (text.isEmpty()) {
                open = null;
                continue;
            }
            if (matches(TabPatterns.PLAYERS_HEADER, text)) {
                inPlayers = true;
                open = null;
                String name = TabListParser.name(text);
                if (players.isEmpty() || !players.getLast().title().equals(name)) {
                    players.add(new Group(Part.PLAYERS, name, inParentheses(text), List.of()));
                }
                continue;
            }
            if (matches(TabPatterns.INFO_HEADER, text)) {
                inPlayers = false;
                open = null;
                continue;
            }
            boolean indented = Character.isWhitespace(cleaned.charAt(0));
            if (inPlayers && !indented && !matches(TabPatterns.KNOWN_WIDGET, TabListParser.name(text))) {
                Group last = players.getLast();
                List<Integer> more = new ArrayList<>(last.slots());
                more.add(i);
                players.set(players.size() - 1, new Group(last.part(), last.title(), last.value(), more));
                continue;
            }
            inPlayers = false;
            if (indented && open != null) {
                open.slots.add(i);
            } else {
                open = new Widget(TabListParser.name(text), afterName(text));
                widgets.add(open);
            }
        }
        Widget area = find(widgets, "Area");
        if (area == null || players.isEmpty()) {
            return Optional.empty();
        }
        players.removeIf(group -> group.slots().isEmpty());

        List<Block> strip = new ArrayList<>();
        strip.add(new Block(area.value, take(area, slots, "Server")));
        Widget profile = find(widgets, "Profile");
        if (profile != null) {
            strip.add(new Block(profile.value, profileLine(profile, slots)));
        }
        Widget pet = find(widgets, "Pet");
        if (pet != null && !pet.slots.isEmpty()) {
            String name = text(slots, pet.slots.removeFirst());
            strip.add(petBlock(name, pet.slots.isEmpty() ? "" : text(slots, pet.slots.removeFirst())));
        }

        List<Group> here = new ArrayList<>();
        List<Group> you = new ArrayList<>();
        List<Group> soon = new ArrayList<>();
        for (Widget widget : widgets) {
            boolean shown = widget == area || widget == profile || widget == pet;
            if (shown && widget.slots.isEmpty()) {
                continue;
            }
            Part part = widget == profile || SOON.contains(widget.name) ? Part.SOON
                    : widget == pet || YOU.contains(widget.name) ? Part.YOU : Part.HERE;
            Group group = new Group(part, widget == area ? HERE : widget.name, shown ? "" : widget.value, widget.slots);
            (part == Part.HERE ? here : part == Part.YOU ? you : soon).add(group);
        }
        here.addAll(you);
        here.addAll(soon);
        return Optional.of(new Plan(players, strip, here));
    }

    /** "Bee" over "Level 100, max", like the profile beside it; a line we cannot read stays as sent. */
    private Block petBlock(String line, String progress) {
        Matcher pet = catalog.compiled(PetPatterns.LABEL).matcher(line);
        if (!pet.matches()) {
            return new Block(line, progress);
        }
        String level = "Level " + pet.group("level");
        boolean max = catalog.compiled(LorePatterns.PET_MAX).matcher(progress).matches();
        return new Block(pet.group("name"), progress.isEmpty() ? level : level + ", " + (max ? "max" : progress));
    }

    /** "Level 246, bank 24.6M", from the lines we can read; the rest of the profile stays a group. */
    private String profileLine(Widget profile, List<String> slots) {
        List<String> parts = new ArrayList<>(2);
        for (int i = 0; i < profile.slots.size(); ) {
            String text = text(slots, profile.slots.get(i));
            Matcher level = catalog.compiled(TabPatterns.SKYBLOCK_LEVEL).matcher(text);
            Matcher bank = catalog.compiled(TabPatterns.BANK).matcher(text);
            if (level.matches()) {
                parts.add("Level " + level.group("level"));
            } else if (bank.matches()) {
                parts.add("bank " + bank.group("bank").strip());
            } else {
                i++;
                continue;
            }
            profile.slots.remove(i);
        }
        return String.join(", ", parts);
    }

    /** Removes the widget's line with this label and returns its value. */
    private static String take(Widget widget, List<String> slots, String label) {
        for (int i = 0; i < widget.slots.size(); i++) {
            String text = text(slots, widget.slots.get(i));
            if (TabListParser.name(text).equals(label)) {
                widget.slots.remove(i);
                return afterName(text);
            }
        }
        return "";
    }

    private static String text(List<String> slots, int slot) {
        return CleanText.clean(slots.get(slot)).strip();
    }

    private static Widget find(List<Widget> widgets, String name) {
        for (Widget widget : widgets) {
            if (widget.name.equals(name)) {
                return widget;
            }
        }
        return null;
    }

    private static String afterName(String header) {
        String rest = header.substring(TabListParser.name(header).length()).strip();
        rest = rest.startsWith(":") ? rest.substring(1).strip() : rest;
        return rest.startsWith("(") && rest.endsWith(")") ? rest.substring(1, rest.length() - 1) : rest;
    }

    private static String inParentheses(String header) {
        return afterName(header);
    }

    private boolean matches(TextPattern declared, String text) {
        return catalog.compiled(declared).matcher(text).matches();
    }

    private static final class Widget {
        final String name;
        final String value;
        final List<Integer> slots = new ArrayList<>();

        Widget(String name, String value) {
            this.name = name;
            this.value = value;
        }
    }
}
