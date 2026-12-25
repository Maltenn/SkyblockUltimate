package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.studio.Examples;
import io.github.maltenn.skyblockultimate.core.studio.Names;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The list of values and events the build reads out of the sources. */
class StudioNamesTest {
    /** One per SkyBlock event, made while the game runs. */
    private static final Set<String> LATER = Set.of("event.dark_auction.seconds", "event.jacobs_contest.seconds");

    private static Names names() throws Exception {
        try (var in = StudioNamesTest.class.getResourceAsStream("/assets/skyblockultimate/studio/names.tsv")) {
            return new Names(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList(), FEATURES::get);
        }
    }

    /** What the settings call each feature, as the game has it. */
    private static final Map<String, String> FEATURES = features();
    /** Words of the code that a player never says. */
    private static final Pattern CODE = Pattern.compile("(?i)[_{}<>\\\\]|\\b(ids?|eta|ms|millis|avg|num|idx|cur|prev|cfg|tmp|bool|null|bps|kc|hud|btn|str|val|px|"
            + "init|impl|enum|ticker|publisher|state machine)\\b|\\b(\\w+) \\2\\b");
    private static final int LONGEST = 56;

    private static Map<String, String> features() {
        String start = "skyblockultimate.feature.";
        try (var in = StudioNamesTest.class.getResourceAsStream("/assets/skyblockultimate/lang/en_us.json")) {
            var out = new HashMap<String, String>();
            JsonParser.parseString(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject().asMap()
                    .forEach((key, name) -> {
                        if (key.startsWith(start)) out.put(key.substring(start.length()), name.getAsString());
                    });
            return out;
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** The rules make a name for every new value and event. Only one they cannot make a clear name for needs a line. */
    @Test
    void everyNameIsClearToAPlayer() throws Exception {
        var names = names();
        var wrong = new ArrayList<String>();
        check(names.values(), "", wrong);
        check(names.events(), "!", wrong);
        assertTrue(wrong.isEmpty(), () -> """
                The widget and rule editor cannot show these names to a player. For each, add a line with a plain name to
                core/src/main/resources/skyblockultimate/studio/names.tsv: the id, a tab, the name ("!" before the id of an event).
                A value says what it is and its unit ("Seconds until the next egg"), an event reads on from When ("An egg appears").
                """ + String.join("\n", wrong));
    }

    private static void check(List<Names.Entry> entries, String mark, List<String> wrong) {
        var taken = new HashMap<String, String>();
        for (var entry : entries) {
            String name = entry.name(), id = mark + entry.id();
            String twin = taken.putIfAbsent(entry.heading() + "/" + name.toLowerCase(java.util.Locale.ROOT), id);
            String why = name.isBlank() ? "has no name" : name.length() > LONGEST ? "is longer than " + LONGEST + " letters"
                    : name.length() < 3 ? "says too little" : !entry.inner() && CODE.matcher(name).find() ? "has a word of the code or one twice"
                    : name.matches(".* \\d+") && !Names.byHand().contains(id) && !entry.id().matches(".*\\d+") ? "shares its name with another" : twin != null ? "is called the same as " + twin : "";
            if (!why.isEmpty()) wrong.add(id + "\t" + name + "\t(" + why + ")");
        }
    }

    @Test
    void theNamesByHandAreOfValuesAndEventsThatExist() throws Exception {
        var names = names();
        var gone = Names.byHand().stream().filter(id -> id.startsWith("!") ? names.event(id.substring(1)).isEmpty() : names.value(id).isEmpty())
                .sorted().toList();
        assertEquals(List.of(), gone, "these ids are gone: remove or rename their lines in core/src/main/resources/skyblockultimate/studio/names.tsv");
    }

    @Test
    void theWordsAPlayerTypesFindTheValue() throws Exception {
        var names = names();
        for (String[] asked : new String[][] {{"money", "skyblock.purse"}, {"cookie timer", "cookie.seconds_left"}, {"lag", "connection.tps"},
                {"mob health", "combat.target_health"}, {"visitors", "garden.visitors"}, {"skill xp", "skill.xp_per_hour"},
                {"coins hour", "coins.per_hour"}, {"god pot", "effects.god_seconds_left"}, {"magical power", "accessory.magical_power"},
                {"mp", "accessory.magical_power"}, {"accessory power", "accessory.magical_power"}, {"free slots", "inventory.empty_slots"}}) {
            var found = names.search(asked[0]).stream().map(Names.Entry::id).limit(8).toList();
            assertTrue(names.value(asked[1]).isEmpty() || found.contains(asked[1]), asked[0] + " finds " + found);
            assertTrue(names.value(asked[1]).isPresent(), asked[1]);
        }
    }

    @Test
    void theCommonNamesAreOfValuesAndEventsThatExist() throws Exception {
        var names = names();
        assertTrue(names.values().size() > 3_000 && names.events().size() > 900, names.values().size() + " and " + names.events().size());
        assertEquals(List.of(), names.unknown());
        for (var entry : names.values()) assertFalse(entry.name().isBlank(), entry.id());
        for (var entry : names.events()) assertFalse(entry.name().isBlank(), entry.id());
    }

    @Test
    void theExamplesUseThem() throws Exception {
        var names = names();
        for (var widget : Examples.WIDGETS) {
            for (var line : widget.lines()) for (String value : line.names()) assertTrue(LATER.contains(value) || names.value(value).isPresent(), value);
        }
        for (var example : Examples.RULES) {
            var trigger = example.rule().when().trigger();
            if (trigger.isEmpty()) continue;
            var event = names.event(trigger.get().value()).orElseThrow(() -> new AssertionError(trigger.get()));
            var used = new HashSet<String>();
            var rule = example.rule();
            List.of(rule.title(), rule.line(), rule.toast(), rule.chat()).forEach(t -> t.map(Template::names).ifPresent(used::addAll));
            rule.condition().ifPresent(c -> used.add(c.source().split(" ")[0]));
            assertTrue(event.fields().containsAll(used), rule.name() + " uses " + used + " of " + event.fields());
        }
    }
}
