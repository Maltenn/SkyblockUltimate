package io.github.maltenn.skyblockultimate.bench;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.custom.Template;
import io.github.maltenn.skyblockultimate.core.studio.Examples;
import io.github.maltenn.skyblockultimate.domain.chat.ChatPatterns;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.features.everyday.ChatAlerts;
import io.github.maltenn.skyblockultimate.testkit.Recording;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The examples players start from, against the features that feed them and the chat lines those read. */
class StudioExamplesTest {
    @TempDir
    Path dir;
    private ReplayHarness game;
    private final long[] now = {Instant.parse("2026-12-14T18:00:00Z").toEpochMilli()};

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(dir, () -> Instant.ofEpochMilli(now[0]), Bench.modules().toArray(ModuleDescriptor[]::new));
        game.warp("mini1", "hub", "Papaya", "00000000-0000-0000-0000-000000000000");
        run(2);
    }

    private void run(int seconds) {
        for (int i = 0; i < seconds * 20; i++) {
            now[0] += 50;
            game.ticks(1);
        }
    }

    @Test
    void everyValueOfAWidgetIsOneAFeaturePublishes() throws Exception {
        Set<String> published = new HashSet<>();
        // What the game itself says is a value from the moment it is said.
        for (Path file : FirstHours.files(Path.of(System.getProperty("sbu.recordings")))) {
            int n = 0;
            for (var fact : Recording.read(file).facts()) {
                game.accept(fact.fact());
                if (++n % 50 == 0) game.ticks(1);
            }
            run(1);
            game.session().values().published().forEach(id -> published.add(id.value()));
        }
        for (String island : List.of("hub", "garden")) {
            game.warp("mini2", island, "Papaya", "00000000-0000-0000-0000-000000000000");
            run(2);
            game.session().values().published().forEach(id -> published.add(id.value()));
        }
        for (var widget : Examples.WIDGETS) {
            var used = new ArrayList<String>();
            widget.lines().stream().map(Template::names).forEach(used::addAll);
            widget.showIf().ifPresent(e -> {
                Matcher names = Pattern.compile("[a-z_]+\\.[a-z_.]+").matcher(e.source());
                while (names.find()) used.add(names.group());
            });
            assertFalse(used.isEmpty(), widget.title());
            for (String value : used) assertTrue(published.contains(value), widget.title() + " uses " + value);
            game.services().custom().putWidget(widget);
        }
        run(1);
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    @Test
    void everyRuleRunsOnALineOrAnEventTheModKnows() throws Exception {
        for (var example : Examples.RULES) {
            var rule = example.rule();
            game.services().custom().putRule(rule);
            var effects = new ArrayList<String>();
            var heard = game.services().alerts().listen(new io.github.maltenn.skyblockultimate.api.alert.SoundLibrary.Listener() {
                @Override
                public void played(io.github.maltenn.skyblockultimate.api.alert.SoundChoice choice) {
                    effects.add("sound");
                }

                @Override
                public void missing(String name, String route) {
                }

                @Override
                public void rescanned(long files) {
                }
            });
            game.services().alerts().log().listen(entry -> effects.add(entry.kind() + " " + entry.text()));
            if (rule.when().trigger().isPresent()) {
                String event = rule.condition().map(c -> c.source().replaceAll(".*\"(.*)\"", "$1")).orElse("");
                game.services().triggers().fire(rule.when().trigger().get(), Map.of("event", event, "name", "Papaya",
                        "seconds", 300L, "item", "Aspect of the End", "coins", 1_250_000L));
            } else {
                String line = line(rule.name());
                if (rule.hide()) {
                    assertTrue(game.services().custom().decide(line).hide(), line);
                    effects.add("hidden");
                } else {
                    game.accept(new Facts.Chat(GameText.of(line), false));
                }
            }
            assertFalse(effects.isEmpty(), rule.name() + " did nothing");
            for (String effect : effects) assertFalse(effect.contains("{") || effect.contains(": -"), effect);
            heard.close();
            game.services().custom().removeRule(rule.name());
        }
        assertEquals(1, Examples.RULES.stream().filter(Examples.RuleExample::seen).count(), "only what a live recording shows is called seen");
    }

    /** A line from the pattern catalogue, never one made up here. */
    private static String line(String rule) throws Exception {
        return switch (rule) {
            case "Rare drop" -> ChatAlerts.RARE_DROP.examples().getFirst();
            case "Party message" -> pattern(ChatPatterns.class, "chat.channel.party").examples().getFirst();
            case "Private message" -> pattern(ChatPatterns.class, "chat.channel.private_from").examples().getFirst();
            case "Hide party joins" -> pattern(Class.forName("io.github.maltenn.skyblockultimate.features.everyday.PartyPatterns"),
                    "chat.party.member_joined").examples().getFirst();
            default -> throw new AssertionError("no known line for " + rule);
        };
    }

    private static TextPattern pattern(Class<?> in, String key) throws Exception {
        for (var field : in.getDeclaredFields()) {
            if (field.getType() != TextPattern.class) continue;
            field.setAccessible(true);
            var found = (TextPattern) field.get(null);
            if (found.key().equals(Id.of(key))) return found;
        }
        throw new AssertionError(key);
    }
}
