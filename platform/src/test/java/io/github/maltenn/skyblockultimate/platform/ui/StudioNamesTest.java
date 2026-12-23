package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.studio.Examples;
import io.github.maltenn.skyblockultimate.core.studio.Names;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The list of values and events the build reads out of the sources. */
class StudioNamesTest {
    /** One per SkyBlock event, made while the game runs. */
    private static final Set<String> LATER = Set.of("event.dark_auction.seconds", "event.jacobs_contest.seconds");

    private static Names names() throws Exception {
        try (var in = StudioNamesTest.class.getResourceAsStream("/assets/skyblockultimate/studio/names.tsv")) {
            return new Names(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().toList(), id -> "");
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
