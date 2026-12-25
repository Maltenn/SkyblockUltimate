package io.github.maltenn.skyblockultimate.features.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Party;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class KuudraRecapTest {
    private ReplayHarness game;
    private Values values;
    private Settings settings;

    @BeforeEach
    void start(@TempDir Path folder) {
        game = ReplayHarness.withServices(folder, () -> Instant.EPOCH,
                new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        values = game.kernel().services().get(Values.class);
        settings = game.kernel().services().get(Settings.class);
        game.accept(new Facts.HypixelHello("PRODUCTION"));
        game.accept(new Facts.Location("mini1A", "SKYBLOCK", null, "kuudra", null));
        game.accept(new Facts.Entities("Me", 0, 64, 0, List.of()));
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private void chat(String... lines) {
        for (String line : lines) game.accept(new Facts.Chat(GameText.of(line), false));
    }

    private void run() {
        chat("[NPC] Elle: " + KuudraPrePatterns.START.examples().getFirst(),
                "[MVP+] Alex recovered one of Elle's supplies! (1/6)",
                "Me recovered one of Elle's supplies! (2/6)", "Me recovered one of Elle's supplies! (3/6)",
                "Party > Sam: Sam recovered one of Elle's supplies! (4/6)",
                "[NPC] Elle: " + KuudraPatterns.COLLECTED.examples().getFirst(),
                "Alex recovered a Fuel Cell and charged the Ballista! (40%)",
                "[VIP] Alex destroyed one of Kuudra's pods!",
                " ☠ You were killed by Kuudra Follower.", " ☠ Robin fell into the lava and became a ghost.");
    }

    private Element card() {
        return KuudraOverviewCard.content(values);
    }

    @Test
    void staysAwayUnlessAsked() {
        run();
        chat("KUUDRA DOWN!");
        assertEquals(Element.EMPTY, card());
    }

    @Test
    void listsEveryoneOnceYouFirst() {
        settings.set(KuudraOverview.RECAP, true);
        run();
        assertFalse(card().toString().contains("Who did what"));
        chat("KUUDRA DOWN!");
        String text = card().toString();
        for (String part : List.of("2 supplies · 1 death", "1 supply · 1 fuel · pod", "Robin")) {
            assertTrue(text.contains(part), part + ": " + text);
        }
        assertTrue(text.indexOf("text=You") > 0 && text.indexOf("text=You") < text.indexOf("Alex"));
        assertFalse(text.contains("Sam"));
        chat(" ☠ Alex was killed by Lava.", "[NPC] Elle: " + KuudraPatterns.END.examples().getFirst());
        assertEquals(text, card().toString());
        game.ticks(400);
        assertEquals(Element.EMPTY, card());
    }

    @Test
    void youAreOneRowAlsoWithoutTheSuppliesHelper() {
        game.services().setParty(new Party() {
            @Override public Optional<String> localName() { return Optional.of("Me"); }
            @Override public boolean available() { return false; }
            @Override public boolean refresh() { return false; }
            @Override public Optional<String> name(String uuid) { return Optional.empty(); }
            @Override public Optional<String> uuid(String name) { return Optional.empty(); }
            @Override public Optional<Vec3> position(String uuid) { return Optional.empty(); }
        });
        settings.set(Setting.toggle("combat.kuudra_supplies.enabled", true), false);
        game.kernel().features().refresh();
        settings.set(KuudraOverview.RECAP, true);
        run();
        chat("KUUDRA DOWN!");
        assertTrue(card().toString().contains("2 supplies · 1 death"), card().toString());
    }

    @Test
    void theNextRunBeginsAtZero() {
        settings.set(KuudraOverview.RECAP, true);
        run();
        chat("KUUDRA DOWN!");
        chat("[NPC] Elle: " + KuudraPrePatterns.START.examples().getFirst(), "KUUDRA DOWN!");
        assertEquals(Element.EMPTY, card());
    }

    @Test
    void countsFreshToolsAndYourOwnArrows() {
        settings.set(KuudraOverview.RECAP, true);
        var type = values.publish(ValueKey.of("quiver.arrow_type", String.class));
        var arrows = values.publish(ValueKey.of("quiver.arrows", Long.class));
        type.set("Flint Arrow");
        arrows.set(2000L);
        run();
        chat("Your Fresh Tools Perk bonus doubles your building speed for the next 10 seconds!", "Party > Me: FRESH",
                "Party > [MVP+] Alex: FRESH");
        arrows.set(1500L);
        type.set("Toxic Arrow Poison");
        arrows.set(20L);
        type.set("Flint Arrow");
        arrows.set(1500L);
        arrows.set(2000L);
        arrows.set(1700L);
        chat("KUUDRA DOWN!");
        String text = card().toString();
        assertTrue(text.contains("2 supplies · 1 fresh · 800 arrows · 1 death"), text);
        assertTrue(text.contains("1 fuel · 1 fresh · pod"), text);
    }
}
