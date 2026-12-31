package io.github.maltenn.skyblockultimate.platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.api.feature.FeatureDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.world.MarkStyle;
import io.github.maltenn.skyblockultimate.core.setting.SettingNeeds;
import io.github.maltenn.skyblockultimate.core.setting.SettingsCatalog;
import io.github.maltenn.skyblockultimate.core.overlap.DoubledFeatures;
import io.github.maltenn.skyblockultimate.core.update.UpdateNotifier;
import io.github.maltenn.skyblockultimate.core.world.MarkCatalog;
import io.github.maltenn.skyblockultimate.platform.chat.ChatCopy;
import io.github.maltenn.skyblockultimate.platform.menu.CursorKeeper;
import io.github.maltenn.skyblockultimate.platform.net.OnlineFeatures;
import io.github.maltenn.skyblockultimate.platform.ui.Appearance;
import io.github.maltenn.skyblockultimate.platform.ui.NpcDialogueHost;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every feature and setting has words a player understands, and the words they would type find it
 * (docs/settings-search.md). The words live in {@code assets/sbu_<area>/lang/en_us.json}.
 */
class SettingsWordsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets");
    private static final Path QUERIES = Path.of("src/test/resources/settings-queries");
    private static final String PREFIX = "skyblockultimate.";
    private static final int LONGEST_NAME = 26;
    private static final int LONGEST_LINE = 95;
    /** A feature shows at most this many settings before "more". */
    private static final int MOST_IN_SIGHT = 10;
    /** How far down the results a feature may be and still count as found. */
    private static final int IN_REACH = 3;

    /** Areas whose settings are checked for switches that are missing from the screen. */
    private static final Set<String> ALL_LISTED = Set.of("everyday", "performance", "social", "items",
            "garden", "fishing", "foraging", "combat", "dungeons", "world", "mining");
    /** Not switches: what these features remember between sessions. */
    private static final Set<String> STORED = Set.of("everyday.cooldowns.learned", "everyday.profile.sheets",
            "everyday.tab_widgets.seen", "everyday.tab_widgets.retired", "everyday.tab_widgets.lines",
            "everyday.weather.learned", "foraging.critters.spots_data", "foraging.safari.spots_data", "world.tia_relays.learned", "items.fame.state", "items.shop_upgrades.accounts", "items.shopping_list.plans", "combat.rescue.learned", "combat.rescue.profiles", "combat.trevor.zones",
            "world.areas.learned", "world.enigma_souls.learned", "world.mirror_routes.learned",
            "world.rift_berberis.learned", "world.rift_dance.learned", "world.rift_effigies.learned",
            "world.rift_kloon.done", "world.rift_kloon.learned", "world.rift_timite.learned",
            "world.warp_suggest.learned", "dungeons.term_practice.practice_times", "mining.ability.learned",
            "mining.commission_route.learned", "mining.forge.saved", "mining.mineshaft_marks.state",
            "mining.mineshaft_marks.learned");

    private static final List<ModuleDescriptor> MODULES = modules();
    private static final Map<String, String> TEXT = new HashMap<>();
    private static final List<String> TWICE = new ArrayList<>();
    /** Reads its words when it is made, so only after {@link #TEXT} is filled. */
    private static final SettingsCatalog CATALOG;

    static {
        try (Stream<Path> spaces = Files.list(ASSETS)) {
            for (Path space : spaces.sorted().toList()) {
                Path file = space.resolve("lang/en_us.json");
                if (Files.exists(file)) {
                    JsonObject keys = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                    keys.entrySet().forEach(e -> {
                        if (TEXT.put(e.getKey(), e.getValue().getAsString()) != null) {
                            TWICE.add(e.getKey());
                        }
                    });
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(e);
        }
        CATALOG = new SettingsCatalog(MODULES, (key, fallback) -> TEXT.getOrDefault(PREFIX + key, fallback));
    }

    static List<ModuleDescriptor> modules() {
        List<ModuleDescriptor> out = new ArrayList<>();
        ServiceLoader.load(ModuleProvider.class).forEach(p -> out.addAll(p.modules()));
        // The parts of the mod that live in this project. Their descriptions need no running game.
        out.add(Appearance.module(() -> null,
                new NpcDialogueHost(() -> null, () -> false, Optional::empty, () -> null).feature()));
        out.add(ChatCopy.module());
        out.add(CursorKeeper.module());
        out.add(OnlineFeatures.module(() -> null, () -> null));
        var doubled = new DoubledFeatures(() -> null, () -> null, Runnable::run, (text, button, command) -> { }, card -> true);
        out.add(UpdateNotifier.create(() -> null, new UpdateNotifier.Environment("1.0.0", "26.4", false))
                .module(doubled.feature()));
        return out;
    }

    private static List<SettingsCatalog.Row> rows(SettingsCatalog.Kind kind) {
        return CATALOG.rows("").stream().filter(r -> r.kind() == kind).toList();
    }

    @Test
    void everyFeatureSaysWhatItIs() {
        List<String> problems = new ArrayList<>();
        Map<String, String> names = new HashMap<>();
        for (SettingsCatalog.Row row : rows(SettingsCatalog.Kind.FEATURE)) {
            String id = row.feature().id().value();
            String name = TEXT.get(PREFIX + "feature." + id);
            if (name == null) {
                problems.add(id + ": no name");
            } else if (name.length() > LONGEST_NAME) {
                problems.add(id + ": name longer than " + LONGEST_NAME);
            }
            if (row.description().isEmpty()) {
                problems.add(id + ": no description");
            } else if (row.description().length() > LONGEST_LINE) {
                problems.add(id + ": description longer than " + LONGEST_LINE);
            }
            String other = names.put(row.module() + " " + row.label(), id);
            if (other != null) {
                problems.add(id + ": same name as " + other);
            }
        }
        none(problems);
    }

    @Test
    void everySettingHasANameOfItsOwn() {
        List<String> problems = new ArrayList<>();
        for (SettingsCatalog.Row row : rows(SettingsCatalog.Kind.OPTION)) {
            String id = row.setting().id().value();
            String leaf = id.substring(id.lastIndexOf('.') + 1);
            if (!TEXT.containsKey(PREFIX + "setting." + id) && !TEXT.containsKey(PREFIX + "setting_word." + leaf)) {
                problems.add(id);
            } else if (row.label().length() > 40) {
                problems.add(id + ": name longer than 40");
            }
        }
        none(problems);
    }

    /** Two rows "Show card" under one feature, one a switch and one a choice: nobody knows which does what. */
    @Test
    void noFeatureHasTwoSettingsOfTheSameName() {
        List<String> problems = new ArrayList<>();
        Map<String, String> names = new HashMap<>();
        for (SettingsCatalog.Row row : rows(SettingsCatalog.Kind.OPTION)) {
            String id = row.setting().id().value();
            String owner = row.feature() == null ? row.module() : row.feature().id().value();
            // The screen gives every card its own row, unless the feature has that switch itself (CardSwitches).
            if (row.label().equals("Show card") && !(row.setting().kind() == Setting.Kind.TOGGLE && id.matches(".*\\.(hud|card)"))) {
                problems.add(id + ": \"Show card\" is the name of the card's own switch");
            }
            String other = names.put(owner + " | " + row.label(), id);
            if (other != null) {
                problems.add(id + ": same name as " + other + ", \"" + row.label() + "\"");
            }
        }
        none(problems);
    }

    /** The Mod part is made by the core, not by a feature area, and was once left out here. */
    @Test
    void theModsOwnPartIsChecked() {
        assertTrue(CATALOG.rows("").stream().filter(r -> r.setting() != null)
                .anyMatch(r -> r.setting().id().value().equals("sbu.update_check.channel")));
        assertTrue(CATALOG.rows("").stream().filter(r -> r.setting() != null)
                .anyMatch(r -> r.setting().id().value().equals("sbu.pause.minutes")));
    }

    /** "Needs Play a sound" names a setting that is there and can be what is asked of it ({@link Setting#onlyIf}). */
    @Test
    void whatASettingNeedsIsThere() {
        none(new SettingNeeds(CATALOG).problems());
    }

    /** Colors are picked or typed by name: {@link Setting#color}, never a text. */
    @Test
    void everyColorCanBePicked() {
        List<String> problems = new ArrayList<>();
        for (SettingsCatalog.Row row : rows(SettingsCatalog.Kind.OPTION)) {
            Setting<?> setting = row.setting();
            if (setting.kind() == Setting.Kind.TEXT && !COLOR_LISTS.contains(setting.id().value())
                    && (ColorCode.parse((String) setting.defaultValue()).isPresent()
                    || setting.id().value().matches(".*[._]colou?rs?(_.*)?"))) {
                problems.add(setting.id() + ": make it Setting.color(...)");
            }
        }
        none(problems);
    }

    /** Lists of "name=color", not one color. */
    private static final Set<String> COLOR_LISTS = Set.of("combat.mob_types.colors", "foraging.critters.color",
            // Island names.
            "performance.sky.color_islands");

    /** A limit that only fires a rule trigger shows nothing itself, so its words must not promise an alert. */
    @Test
    void aLimitForRulesSaysSo() {
        for (String id : List.of("everyday.pickup_log.alert_value", "items.experiment_profit.alert_value",
                "items.accessories.alert_per_mp")) {
            String words = TEXT.get(PREFIX + "setting." + id) + " " + TEXT.get(PREFIX + "setting." + id + ".desc");
            assertTrue(words.contains("rules"), id + ": " + words);
        }
    }

    /** {@code /sbu marks} shows every way a thing is marked, and everybody finds the things of an island there. */
    @Test
    void everyMarkIsInTheWalkthrough() {
        Set<String> marks = new java.util.TreeSet<>();
        rows(SettingsCatalog.Kind.OPTION).stream().filter(r -> MarkStyle.is(r.setting()))
                .forEach(r -> marks.add(r.setting().id().value()));
        assertEquals(marks, new java.util.TreeSet<>(MarkCatalog.named()), "core/src/main/resources/skyblockultimate/marks.tsv");
        assertEquals(List.of(), MarkCatalog.of(MODULES).stream().flatMap(a -> a.marks().stream())
                .filter(m -> m.name().length() > 34 || m.tag().length() > 10).map(MarkCatalog.Mark::name).toList());
    }

    /** What starts with a name over it, so that nobody adds one lightly (docs/marks.md). */
    @Test
    void onlyWhatMattersStartsWithAName() {
        List<String> named = rows(SettingsCatalog.Kind.OPTION).stream().map(SettingsCatalog.Row::setting)
                .filter(s -> MarkStyle.is(s) && MarkStyle.named((String) s.defaultValue())).map(s -> s.id().value()).sorted().toList();
        assertEquals(List.of("combat.trevor.mark", "dungeons.door_keys.mark", "dungeons.livid.mark",
                "dungeons.secret_tracker.mark", "foraging.queen_ant.mark", "mining.compass.mark",
                "mining.goblins.mark", "mining.metal.mark", "mining.mineshaft_marks.mark", "mining.puzzler.mark",
                "mining.treasure_chests.mark", "world.diana_burrows.mark", "world.diana_rare.mark", "world.enigma_souls.mark",
                "world.hoppity_eggs.guess_mark", "world.rift_buttons.mark"), named);
    }

    @Test
    void noFeatureOpensOnAWallOfSettings() {
        List<String> problems = new ArrayList<>();
        Map<String, List<SettingsCatalog.Row>> byFeature = new TreeMap<>();
        rows(SettingsCatalog.Kind.OPTION).forEach(r -> byFeature
                .computeIfAbsent(r.feature().id().value(), k -> new ArrayList<>()).add(r));
        byFeature.forEach((feature, options) -> {
            if (options.getFirst().module().equals("appearance")) {
                return; // A list of looks with pictures, kept whole on purpose (SettingsCatalog.split).
            }
            int shown = SettingsCatalog.split(options).main().size();
            if (shown > MOST_IN_SIGHT) {
                problems.add(feature + " shows " + shown + " of " + options.size() + ": mark fine tuning with .more()");
            }
        });
        none(problems);
    }

    /**
     * Only a feature's public settings reach the settings screen. A switch a player should have and nobody can find
     * is a bug; what a feature merely remembers through the settings file is named in {@link #STORED}.
     */
    @Test
    void noSwitchIsMissingFromTheScreen() throws ReflectiveOperationException {
        List<String> problems = new ArrayList<>();
        for (ModuleDescriptor module : MODULES) {
            if (!ALL_LISTED.contains(module.id().value())) {
                continue;
            }
            for (FeatureDescriptor feature : module.features()) {
                String id = feature.id().value();
                Set<String> listed = new HashSet<>();
                feature.settings().get().forEach(s -> listed.add(s.id().value()));
                for (Field field : feature.factory().get().getClass().getDeclaredFields()) {
                    if (field.getType() != Setting.class || !Modifier.isStatic(field.getModifiers())) {
                        continue;
                    }
                    field.setAccessible(true);
                    String setting = ((Setting<?>) field.get(null)).id().value();
                    if (setting.startsWith(id + ".") && !setting.equals(id + ".enabled") && !listed.contains(setting)
                            && !STORED.contains(setting)) {
                        problems.add(setting + ": make the field public, or name it in STORED");
                    }
                }
            }
        }
        none(problems);
    }

    /** What the word list of docs/settings-search.md rules out, with what to write instead. */
    private static final Map<String, String> NOT_IN_A_NAME = Map.of(
            "\\((%|ms|sec|seconds|min|minutes|hours|days|blocks|coins|slots|times)\\)$", "a unit follows a comma: \", seconds\"",
            " in (seconds|minutes|hours|days|blocks|coins|percent)$", "a unit follows a comma: \", blocks\"",
            "\\(.*\\b0\\b.*\\)$", "what 0 does belongs in the description",
            "^(Don.?t|Do not|No|Disable|Suppress) ", "a switch says what happens when it is on",
            "(?i)\\b(pop-?ups?|toasts?|banners?|rows? on the)\\b", "say small notice, big message or line");
    private static final java.util.regex.Pattern BRITISH = java.util.regex.Pattern.compile("(?i)\\b\\w*(colour|armour|favourite"
            + "|cancelled|behaviour|neighbour|travelling|labelled|catalogue|optimis|minimis|recognis|organis|defence)\\w*"
            + "|\\b(grey|centre|centred|maths|metres?)\\b");
    /** Keys an area still has to fix. Take a line out with its fix, never add one. */
    private static final Path STILL_WRONG = Path.of("src/test/resources/settings-words-todo.txt");

    @Test
    void namesFollowTheWordList() throws IOException {
        Set<String> later = new HashSet<>(Files.readAllLines(STILL_WRONG));
        List<String> problems = new ArrayList<>();
        new TreeMap<>(TEXT).forEach((key, text) -> {
            if (later.contains(key) || key.endsWith(".words") || key.endsWith(".same_words")) {
                return; // What players type is free.
            }
            if (BRITISH.matcher(text).find()) {
                problems.add(key + ": American spelling (" + text + ")");
            }
            if ((key.startsWith(PREFIX + "feature.") || key.startsWith(PREFIX + "setting")) && !key.endsWith(".desc")) {
                NOT_IN_A_NAME.forEach((wrong, instead) -> {
                    if (java.util.regex.Pattern.compile(wrong).matcher(text).find()) {
                        problems.add(key + ": " + instead + " (" + text + ")");
                    }
                });
            }
        });
        none(problems);
    }

    @Test
    void noWordsAreLeftOver() {
        assertEquals(List.of(), TWICE, "the same key in two files");
        Set<String> known = new HashSet<>();
        rows(SettingsCatalog.Kind.FEATURE).forEach(r -> known.add("feature." + r.feature().id().value()));
        rows(SettingsCatalog.Kind.OPTION).forEach(r -> known.add("setting." + r.setting().id().value()));
        Set<String> areas = new HashSet<>();
        MODULES.forEach(m -> areas.add(m.id().value()));
        List<String> problems = new ArrayList<>();
        for (String key : TEXT.keySet()) {
            String k = key.startsWith(PREFIX) ? key.substring(PREFIX.length()) : "";
            if (!k.startsWith("feature.") && !k.startsWith("setting.")) {
                continue;
            }
            String id = k.replaceFirst("\\.(desc|words)$", "");
            String area = id.split("\\.")[1];
            if (areas.contains(area) && !known.contains(id) && !known.contains(k)) {
                problems.add(key);
            }
        }
        none(problems);
    }

    /** One line per question in {@code settings-queries/<area>.txt}: {@code words a player types > feature id}. */
    @Test
    void aPlayersWordsFindTheFeature() throws IOException {
        List<String> problems = new ArrayList<>();
        int asked = 0;
        try (Stream<Path> files = Files.list(QUERIES)) {
            for (Path file : files.sorted().toList()) {
                for (String line : Files.readAllLines(file)) {
                    if (line.isBlank() || line.startsWith("#")) {
                        continue;
                    }
                    String[] parts = line.split(">");
                    asked++;
                    List<String> found = CATALOG.rows(parts[0].strip()).stream()
                            .filter(r -> r.kind() == SettingsCatalog.Kind.FEATURE)
                            .map(r -> r.feature().id().value()).toList();
                    int at = found.indexOf(parts[1].strip());
                    if (at < 0 || at >= IN_REACH) {
                        problems.add(line + "   (place " + (at + 1) + ", first " + found.stream().limit(3).toList() + ")");
                    }
                }
            }
        }
        assertTrue(asked > 0);
        none(problems);
    }

    /** A common word lists its good matches, not every setting whose line mentions it. */
    @Test
    void aCommonWordGivesNoEndlessList() {
        int rows = CATALOG.rows("waypoint").size();
        assertTrue(rows > 5 && rows < 70, "waypoint lists " + rows);
    }

    private static void none(List<String> problems) {
        assertTrue(problems.isEmpty(), () -> problems.size() + " problems (docs/settings-search.md):\n"
                + String.join("\n", problems));
    }

    /** {@code I18n.get} without values turns every "%" into "Format error": such texts go through {@code Words}. */
    @Test
    void aPercentSignIsNoFormatError() throws IOException {
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String code = Files.readString(file);
                for (int at = code.indexOf("I18n.get("); at >= 0; at = code.indexOf("I18n.get(", at + 1)) {
                    int depth = 1;
                    boolean values = false;
                    for (int i = at + 9; depth > 0; i++) {
                        char c = code.charAt(i);
                        depth += c == '(' ? 1 : c == ')' ? -1 : 0;
                        values |= depth == 1 && c == ',';
                    }
                    if (!values) {
                        problems.add(file.getFileName().toString());
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), () -> "use Words.of(key): " + problems);
    }
}
