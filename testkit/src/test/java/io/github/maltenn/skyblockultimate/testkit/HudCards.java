package io.github.maltenn.skyblockultimate.testkit;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.hud.HudWidget;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.module.ModuleProvider;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.TreeMap;

/** Every HUD card the features register, collected by visiting each island with everything on. */
final class HudCards {
    private static final List<String> ISLANDS = List.of("dynamic", "hub", "garden", "garden_instanced", "farming_1",
            "combat_1", "combat_2", "combat_3", "crimson_isle", "mining_1", "mining_2", "mining_3", "crystal_hollows",
            "mineshaft", "foraging_1", "foraging_2", "foraging_3", "dungeon_hub", "dungeon", "kuudra", "rift",
            "fishing_1", "winter", "safari");

    /** Starts the line with the names of a card's columns. */
    static final String NAMES = "Columns:";

    private HudCards() {
    }

    static Map<Id, HudWidget> all(Path folder) {
        List<ModuleDescriptor> modules = new ArrayList<>();
        ServiceLoader.load(ModuleProvider.class).forEach(provider -> modules.addAll(provider.modules()));
        Map<Id, HudWidget> cards = new TreeMap<>(java.util.Comparator.comparing(Id::value));
        Instant now = Instant.parse("2026-12-19T12:00:00Z");
        ReplayHarness game = ReplayHarness.withServices(folder, () -> now, modules.toArray(ModuleDescriptor[]::new));
        Settings settings = game.kernel().services().get(Settings.class);
        for (ModuleDescriptor module : modules) {
            module.features().forEach(feature ->
                    settings.set(io.github.maltenn.skyblockultimate.api.setting.Setting.toggle(
                            feature.id().value() + ".enabled", feature.enabledByDefault()), true));
        }
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        for (String island : ISLANDS) {
            game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, island, null));
            game.ticks(2);
            game.hud().widgets().forEach(id -> {
                var card = game.hud().widget(id);
                // A shared place answers with the card whose turn it is while its own feature is not here.
                if (card.id().equals(id)) cards.putIfAbsent(id, card);
            });
        }
        return cards;
    }

    /** One line per row of the card: "[icon]" for an icon, "—" for a meter, spans joined as drawn. */
    static List<String> lines(Element card) {
        List<String> out = new ArrayList<>();
        walk(card, out);
        return out;
    }

    private static void walk(Element e, List<String> out) {
        switch (e) {
            case Element.Box b when b.child() instanceof Element.Flow f && !f.horizontal() -> walk(f, out);
            case Element.Flow f when !f.horizontal() -> f.children().forEach(c -> walk(c, out));
            case Element.Box b when b.child() instanceof Element.Bar -> out.add("—");
            case Element.Empty _ -> { }
            default -> {
                StringBuilder line = new StringBuilder(e instanceof Element.Columns row && row.names() ? NAMES : "");
                inline(e, line);
                out.add(line.toString().strip());
            }
        }
    }

    private static void inline(Element e, StringBuilder line) {
        switch (e) {
            case Element.Text t -> {
                for (Span s : t.spans()) {
                    line.append(s.text());
                }
            }
            case Element.Box b -> inline(b.child(), line);
            case Element.Flex f -> inline(f.child(), line);
            case Element.Flow f -> f.children().forEach(c -> inline(c, line));
            case Element.Columns row -> {
                inline(row.label(), line);
                row.cells().forEach(cell -> inline(cell, line.append("  ")));
            }
            case Element.Stack s -> s.children().forEach(c -> inline(c, line));
            case Element.Bar _, Element.Ring _ -> line.append("—");
            case Element.Reveal r -> line.append('[').append(r.itemId()).append("] ").append(r.title()).append("  ").append(r.line());
            case Element.WornSet set -> line.append("[worn set] ");
            case Element.ItemIcon i -> line.append('[').append(i.itemId()).append("] ");
            case Element.Spacer _ -> line.append("  ");
            case Element.Pixels _, Element.Empty _ -> { }
        }
    }
}
