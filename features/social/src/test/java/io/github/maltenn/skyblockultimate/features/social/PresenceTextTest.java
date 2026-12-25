package io.github.maltenn.skyblockultimate.features.social;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.presence.PresenceActivity;
import io.github.maltenn.skyblockultimate.features.social.PresenceText.Options;
import io.github.maltenn.skyblockultimate.features.social.PresenceText.Snapshot;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PresenceTextTest {
    private final Snapshot hub = new Snapshot("hub", "Village", "", "", "");

    private PresenceActivity build(Snapshot s, String first, String second, String privacy, String timer) {
        return PresenceText.build(s, new Options(first, second, "{slayer.boss}", "test", privacy, timer), 42, 11);
    }

    private PresenceActivity normal(String mode, String floor, String boss) {
        return build(new Snapshot(mode, "", floor, boss, ""), "island", "activity", "normal", "session");
    }

    @Test void choices() {
        var base = build(hub, "island", "activity", "normal", "session");
        assertEquals("Hub", base.details());
        assertEquals("Village", base.state());
        assertEquals("Hub", base.largeText());
        assertEquals(11, base.startEpochSecond());
        assertEquals(Set.of("skyblock.server"), base.hiddenValues());
        var cash = build(hub, "purse", "bits", "normal", "island");
        assertEquals("{skyblock.purse:short} coins", cash.details());
        assertEquals("{skyblock.bits:short} bits", cash.state());
        assertEquals(42, cash.startEpochSecond());
        var area = build(hub, "area", "level", "normal", "off");
        assertEquals("Village", area.details());
        assertEquals("Level {skyblock.level}", area.state());
        assertEquals(0, area.startEpochSecond());
        assertEquals("{slayer.boss}", build(hub, "custom", "none", "normal", "off").details());
        assertEquals("", build(hub, "custom", "none", "normal", "off").state());
    }

    @Test void modesAndPriority() {
        assertEquals(normal("dynamic","",""), normal("private_island","",""));
        assertEquals("Dwarven Mines", normal("mining_3","","").details());
        assertEquals("Crystal Hollows", normal("crystal_hollows","","").details());
        assertEquals("Catacombs F7", normal("dungeon","F7","boss").details());
        assertEquals("In F7", normal("dungeon","F7","boss").state());
        assertEquals("Slayer: Wolf", normal("hub","","Wolf").state());
        assertEquals("", normal("hub","","").state());
        assertEquals("Foo{{}bar", normal("foo{bar","","").details());
        for (String mode : Set.of("garden", "dynamic")) {
            var visit = build(new Snapshot(mode, "Plot - 12", "", "", ""), "area", "activity", "normal", "off");
            assertEquals("", visit.details());
            assertEquals("", visit.state());
        }
    }

    @Test void privacy() {
        var money = build(hub, "purse", "bits", "no_coins", "session");
        assertEquals(Set.of("skyblock.server", "skyblock.purse", "skyblock.bits", "skyblock.bank",
                "skyblock.gems", "coins.", "prices."), money.hiddenValues());
        assertEquals("", money.details() + money.state());
        var location = build(hub, "island", "activity", "no_location", "session");
        assertEquals(Set.of("skyblock.server", "skyblock.island", "skyblock.area", "skyblock.tab.area",
                "dungeon.", "slayer.", "garden."), location.hiddenValues());
        assertEquals("SkyBlock", location.details());
        assertEquals("", location.state() + location.largeText());
        assertEquals("", build(hub, "area", "none", "no_location", "session").details());
        var stream = build(hub, "custom", "custom", "streamer", "island");
        assertEquals("Playing SkyBlock", stream.details());
        assertEquals("", stream.state() + stream.largeText());
        assertEquals(0, stream.startEpochSecond());
        assertTrue(stream.hiddenValues().containsAll(money.hiddenValues()));
        assertTrue(stream.hiddenValues().containsAll(location.hiddenValues()));
    }

    @Test void richerActivity() {
        var farm = new Snapshot("garden", "", "", "", "", "Wheat", "Cultivating", "Euclid's Wheat Hoe", 0);
        var shown = build(farm, "held", "activity", "normal", "off");
        assertEquals("Euclid's Wheat Hoe", shown.details());
        assertEquals("Farming Wheat · milestone {garden.milestone.tier}", shown.state());
        assertEquals("Cultivating · {items.held_stacking_count:short}",
                build(farm, "held", "activity", "no_location", "off").state());
        var gone = new Snapshot("garden", "", "", "", "", "Wheat", "", "", 7);
        assertEquals("Away for 7 min", build(gone, "island", "activity", "no_location", "off").state());
        assertEquals("", build(gone, "island", "activity", "streamer", "off").state());
        assertEquals("2 h", PresenceText.away(150));
    }

    @Test void awayNeedsFiveStillMinutes() {
        var spot = new Vec3(1, 2, 3);
        var clock = new AwayClock(0);
        clock.read(spot, new Look(0, 0), 0);
        clock.read(spot, new Look(0, 0), 299);
        assertEquals(0, clock.minutes(299));
        assertEquals(5, clock.minutes(300));
        clock.read(spot, new Look(4, 0), 301);
        assertEquals(0, clock.minutes(400));
        assertEquals(5, clock.minutes(601));
        clock.used(602);
        assertEquals(0, clock.minutes(700));
    }
}
