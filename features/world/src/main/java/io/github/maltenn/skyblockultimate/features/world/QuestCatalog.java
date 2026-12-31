package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Hypixel's island chapters with their tasks, and the quests of its Quest Log, as they come with the mod. Names are the
 * game's, hints are ours. Read when first asked for.
 */
final class QuestCatalog {
    /** What shows that a task is done. The page of the chapter in the game always has the last word. */
    enum Goal { HAND, NPC, AREA, ISLAND, OWN, WEAR, COLL, CATCH, SHARD }

    /** @param names ids or names, by goal; {@code level} is a collection's tier */
    record Done(Goal goal, List<String> names, int level) {
        private static final Done HAND = new Done(Goal.HAND, List.of(), 0);

        private static Done read(String text) {
            if (text.isEmpty()) return HAND;
            int at = text.indexOf(':');
            var goal = Goal.valueOf(text.substring(0, at).toUpperCase(Locale.ROOT));
            String rest = text.substring(at + 1);
            if (goal != Goal.COLL) return new Done(goal, List.of(rest.split(",")), 0);
            int level = rest.lastIndexOf(':');
            return new Done(goal, List.of(rest.substring(0, level)), Integer.parseInt(rest.substring(level + 1)));
        }
    }

    /** A place of {@link AreaPlaces}. */
    record Where(String island, AreaPlaces.Kind kind, String name) {
        private static Where read(String text, String island) {
            if (text.isEmpty()) return null;
            int at = text.indexOf(':'), other = text.indexOf('@');
            return new Where(other < 0 ? island : text.substring(other + 1),
                    AreaPlaces.Kind.valueOf(text.substring(0, at).toUpperCase(Locale.ROOT)),
                    text.substring(at + 1, other < 0 ? text.length() : other));
        }
    }

    /**
     * @param id for saves, unique on its island and never changed
     * @param title as in the game
     * @param at where to go, or null for no place: anywhere on the island, or in the game when {@link #anywhere}
     */
    record Task(String id, String title, String hint, Where at, Done done) {
        private static final List<String> ANYWHERE = List.of("Hold", "Wear", "Craft", "Apply", "Give", "Summon", "Max", "Get", "Purchase");

        /** Whether it is no matter on which island the player does it, such as a craft. */
        boolean anywhere() {
            return at == null && (ANYWHERE.contains(title.substring(0, Math.max(0, title.indexOf(' ')))) || title.endsWith(" Sweep"));
        }
    }

    record Chapter(int number, List<Task> tasks) {
        String roman() { return QuestCatalog.roman(number); }
    }

    /**
     * The chapters of one island.
     *
     * @param name as in the menu Chapters
     * @param command what follows {@code /chapters}
     * @param opener who opens them
     */
    record Chapters(String id, String name, String command, String island, Where opener, String icon, List<Chapter> list) {
        int size() { return list.stream().mapToInt(chapter -> chapter.tasks.size()).sum(); }
        Chapter chapter(int number) { return list.get(number - 1); }
    }

    record Quest(String id, String name, Where at, String hint) {}

    private static final class Loaded {
        private static final List<Chapters> CHAPTERS = chapters();
        private static final List<Quest> QUESTS = rows("quests.tsv", 4).stream()
                .map(row -> new Quest(row[0], row[1], Where.read(row[2], ""), row[3])).toList();
        private static final Map<String, TextPattern> CATCHES = rows("chapter_catches.tsv", 2).stream()
                .collect(Collectors.toUnmodifiableMap(row -> row[0], row -> caught(row[0], row[1])));
    }

    private QuestCatalog() {}

    static List<Chapters> sets() { return Loaded.CHAPTERS; }
    static List<Quest> quests() { return Loaded.QUESTS; }
    /** What chat says when a sea creature of a task is hooked, by its name. */
    static Map<String, TextPattern> catches() { return Loaded.CATCHES; }

    /** Letters and digits only, so an icon or a full stop makes no difference. */
    static String fold(String name) {
        var folded = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isLetterOrDigit(c)) folded.append(Character.toLowerCase(c));
        }
        return folded.toString();
    }

    static String roman(int number) { return List.of("I", "II", "III", "IV", "V", "VI", "VII", "VIII").get(number - 1); }

    private static Chapters set(String id, String name, String command, String island, String opener, String icon) {
        return new Chapters(id, name, command, island, new Where(island, AreaPlaces.Kind.NPC, opener), icon, new ArrayList<>());
    }

    private static List<Chapters> chapters() {
        var sets = new LinkedHashMap<String, Chapters>();
        // In the order of the game's menu.
        for (var set : List.of(
                set("golemforge", "Golemforge", "golemforge", "gold_mine", "Golemsmith Gabriel", "minecraft:copper_block"),
                set("deep_caverns", "Deep Caverns", "caverns", "deep_caverns", "Lift Operator (Lapis Quarry)", "minecraft:lapis_ore"),
                set("fishing_outpost", "Fishing Outpost", "outpost", "hub", "Fisherman Gerald", "minecraft:fishing_rod"),
                set("backwater_bayou", "Backwater Bayou", "bayou", "backwater_bayou", "Jonesy", "minecraft:lily_pad"),
                set("lotus_atoll", "Lotus Atoll", "lotus", "lotus_atoll", "Researcher Betty", "minecraft:pink_petals"),
                set("moonglade_marsh", "Moonglade Marsh", "moonglade", "galatea", "Hina", "minecraft:mangrove_propagule"),
                set("torrhus_canyon", "Torrhus Canyon", "torrhus", "torrhus_canyon", "Helia", "minecraft:honeycomb"))) sets.put(set.id, set);
        for (String[] row : rows("chapters.tsv", 7)) {
            var set = sets.get(row[0]);
            int number = Integer.parseInt(row[1]);
            while (set.list.size() < number) set.list.add(new Chapter(set.list.size() + 1, new ArrayList<>()));
            set.chapter(number).tasks.add(new Task(row[2], row[3], row[4], Where.read(row[5], set.island), Done.read(row[6])));
        }
        return List.copyOf(sets.values());
    }

    private static TextPattern caught(String name, String lines) {
        var all = lines.split("\\|");
        var examples = new ArrayList<>(Arrays.asList(all));
        examples.add("Double Hook! " + all[0]);
        return TextPattern.of("chat.world.quest_catch." + name.toLowerCase(Locale.ROOT).replace(' ', '_'),
                "(?:Double Hook! )?(?:" + Arrays.stream(all).map(Pattern::quote).collect(Collectors.joining("|")) + ")",
                examples.toArray(String[]::new));
    }

    private static List<String[]> rows(String file, int fields) {
        var stream = Objects.requireNonNull(QuestCatalog.class.getResourceAsStream("/data/world/" + file), file);
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().filter(line -> !line.startsWith("#")).skip(1).map(line -> {
                String[] row = line.split("\t", -1);
                if (row.length != fields) throw new IllegalStateException(file + ": " + line);
                return row;
            }).toList();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read " + file, e);
        }
    }
}
