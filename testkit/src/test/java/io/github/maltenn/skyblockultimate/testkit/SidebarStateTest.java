package io.github.maltenn.skyblockultimate.testkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.EventPriority;
import io.github.maltenn.skyblockultimate.api.skyblock.AreaChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.PurseChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SidebarStateTest {
    private static final Id TEST = Id.of("test");

    private final ReplayHarness harness = new ReplayHarness();
    private final Values values = harness.kernel().services().get(Values.class);
    private final List<String> events = new ArrayList<>();

    SidebarStateTest() {
        harness.kernel().events().subscribe(TEST, PurseChanged.class, EventPriority.NORMAL,
                e -> events.add("purse " + e.difference()));
        harness.kernel().events().subscribe(TEST, AreaChanged.class, EventPriority.NORMAL,
                e -> events.add("area " + e.previous().orElse("-") + " > " + e.current()));
    }

    private static Facts.Scoreboard sidebar(String... lines) {
        return new Facts.Scoreboard(GameText.of("SKYBLOCK"), Arrays.stream(lines).map(GameText::of).toList());
    }

    private static Facts.Location skyblock(String island) {
        return new Facts.Location("mini1A", "SKYBLOCK", null, island, null);
    }

    @Test
    void readsPurseBitsAndAreaAndReportsChanges() {
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(skyblock("hub"));
        harness.accept(sidebar("12/14/26 m1A", "", " Late Winter 14th", " \u23E3 Village", "", "Purse: 1,000", "Bits: 250"));

        assertEquals(Optional.of(1000L), values.get(SkyblockValues.PURSE));
        assertEquals(Optional.of(250L), values.get(SkyblockValues.BITS));
        assertEquals(Optional.of("Village"), values.get(SkyblockValues.AREA));

        harness.accept(sidebar(" \u23E3 Farm", "Purse: 1,250 (+250)", "Bits: 250"));
        harness.accept(sidebar(" \u23E3 Farm", "Bits: 250"));
        harness.accept(sidebar(" \u23E3 Farm", "Piggy: 900", "Bits: 250"));

        assertEquals(List.of("area - > Village", "purse 250", "area Village > Farm", "purse -350"), events);
        assertEquals(Optional.of(900L), values.get(SkyblockValues.PURSE));
    }

    @Test
    void aSidebarThatArrivedBeforeTheLocationIsStillRead() {
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(sidebar(" \u23E3 Village", "Purse: 40"));
        assertTrue(values.get(SkyblockValues.PURSE).isEmpty(), "not on SkyBlock yet");
        harness.accept(skyblock("hub"));
        assertEquals(Optional.of(40L), values.get(SkyblockValues.PURSE));
    }

    @Test
    void areaResetsPerIslandAndEverythingIsWithdrawnOutsideSkyblock() {
        harness.accept(new Facts.HypixelHello("PRODUCTION"));
        harness.accept(skyblock("hub"));
        harness.accept(sidebar(" \u23E3 Village", "Purse: 40"));

        harness.accept(skyblock("garden"));
        assertEquals(Optional.of(40L), values.get(SkyblockValues.PURSE));
        harness.accept(sidebar(" \u23E3 The Garden", "Purse: 40"));

        harness.accept(new Facts.Location("lobby1", "MAIN", "lobby1", null, null));
        assertEquals(java.util.Set.of(SkyblockValues.ALPHA.id(), SkyblockValues.ENVIRONMENT.id(), SkyblockValues.LOBBY.id()), values.published(),
                "only the network values stay outside SkyBlock");
        harness.accept(sidebar("Purse: 99"));
        assertTrue(values.get(SkyblockValues.PURSE).isEmpty());

        assertEquals(List.of("area - > Village", "area - > The Garden"), events);
        assertTrue(harness.errors().isEmpty(), harness.errors().toString());
    }
}
