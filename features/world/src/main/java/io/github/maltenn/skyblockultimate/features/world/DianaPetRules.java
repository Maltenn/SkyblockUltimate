package io.github.maltenn.skyblockultimate.features.world;

import static io.github.maltenn.skyblockultimate.features.world.DianaGearPatterns.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import io.github.maltenn.skyblockultimate.api.ui.*;
import java.util.*;

/**
 * The two Autopet rules that take out a Griffin with a Four-Eyed Fish by themselves, as the Autopet menu last showed
 * them. The mod reads the menu and never changes a rule.
 */
final class DianaPetRules {
    enum Rule {
        BURROW("Digging a burrow", RULE_BURROW), KILL("Mythological kill", RULE_KILL),
        /** A second Griffin for damage: worth it, never missing. */
        COMBAT("Entering combat", RULE_COMBAT);

        final String label;
        final TextPattern when;

        Rule(String label, TextPattern when) {
            this.label = label;
            this.when = when;
        }
    }

    enum State {
        SET("Set"), OFF("Off"), MISSING("Missing");

        private final String label;

        State(String label) {
            this.label = label;
        }
    }

    private static final String LABEL = "rules1";
    private final Map<Rule, State> states = new EnumMap<>(Rule.class);

    static boolean menu(Menu menu) { return LineMatch.of(AUTOPET, menu.title()) != null; }

    /** Whether this says something new. */
    boolean read(Menu menu) {
        var now = new EnumMap<Rule, State>(Rule.class);
        int count = 0;
        for (var item : menu.items()) {
            var lore = item.lore();
            if (lore.stream().noneMatch(line -> LineMatch.of(RULE, line) != null)) continue;
            count++;
            String condition = "";
            boolean griffin = false, fish = false, relic = false, off = false;
            for (int i = 0; i < lore.size(); i++) {
                String line = lore.get(i);
                if (LineMatch.of(RULE_WHEN, line) != null && i + 1 < lore.size()) condition = lore.get(i + 1);
                griffin |= LineMatch.of(RULE_GRIFFIN, line) != null;
                fish |= LineMatch.of(RULE_FISH, line) != null;
                relic |= LineMatch.of(RULE_RELIC, line) != null;
                off |= LineMatch.of(RULE_OFF, line) != null;
            }
            if (!griffin || !fish && !relic) continue;
            for (var rule : Rule.values()) if ((rule == Rule.COMBAT ? relic : fish) && LineMatch.of(rule.when, condition) != null)
                now.merge(rule, off ? State.OFF : State.SET, (a, b) -> a == State.SET ? a : b);
        }
        // One rule can be the page that edits it, and other pages can hold the rest: then nothing is missing yet.
        if (count > 1 && !menu.title().contains("/")) {
            now.putIfAbsent(Rule.BURROW, State.MISSING);
            now.putIfAbsent(Rule.KILL, State.MISSING);
        }
        if (states.equals(now) || now.isEmpty()) return false;
        var before = Map.copyOf(states);
        states.putAll(now);
        return !before.equals(states);
    }

    /** Beside the Autopet menu. Empty until its rules were read. */
    Element panel(DianaGearMath math) {
        if (states.isEmpty()) return Element.EMPTY;
        var rows = new ArrayList<Element>();
        states.forEach((rule, state) -> rows.add(Ui.row(rule.label, state.label,
                state == State.SET ? Tone.SUCCESS : Tone.WARNING)));
        rows.add(Ui.hint("Equip a Griffin with Four-Eyed Fish"));
        var gain = math.gain(0d, 0d, DianaGearTable.amount("FOUR_EYED_FISH", "mf"), 0d);
        rows.add(Ui.hint("+2,000 coins per burrow · +5 Magic Find"
                + (gain.isPresent() ? String.format(Locale.ROOT, " (~+%.1f%%)", gain.getAsDouble() * 100) : "")));
        if (states.get(Rule.COMBAT) == null) rows.add(Ui.hint("For damage: a second Griffin with Hephaestus Relic on entering combat"));
        return Ui.card(Ui.header("Diana gear", Ui.value("Pet rules")), rows);
    }

    /** One line for the upgrade panel, empty when nothing is known to be missing. */
    String hint() {
        var open = states.entrySet().stream().filter(e -> e.getValue() != State.SET && e.getKey() != Rule.COMBAT).map(e -> e.getKey().label).toList();
        return open.isEmpty() ? "" : "Autopet: no Griffin rule for " + String.join(", ", open).toLowerCase(Locale.ROOT);
    }

    void save(Tracker tracker) {
        if (states.isEmpty()) return;
        var text = new StringJoiner(",");
        states.forEach((rule, state) -> text.add(rule + ":" + state));
        tracker.setLabel(LABEL, text.toString());
    }

    static DianaPetRules load(Tracker tracker) {
        var rules = new DianaPetRules();
        for (String part : tracker.label(LABEL).orElse("").split(",")) {
            var pair = part.split(":");
            try {
                if (pair.length == 2) rules.states.put(Rule.valueOf(pair[0]), State.valueOf(pair[1]));
            } catch (IllegalArgumentException ignored) {
                // The next look at the menu repairs it.
            }
        }
        return rules;
    }
}
