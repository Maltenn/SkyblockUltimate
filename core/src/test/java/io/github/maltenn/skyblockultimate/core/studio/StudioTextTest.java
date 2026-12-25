package io.github.maltenn.skyblockultimate.core.studio;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.core.studio.Names.Kind;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StudioTextTest {
    private static final Names NAMES = new Names(StudioPageTest.LISTED,
            id -> id.equals("combat.kuudra_build") ? "Kuudra build" : id.equals("everyday.cookie") ? "Booster Cookie" : "");

    @Test
    void aTextComesBackAsItWas() {
        for (String text : List.of("", "plain", "{a.b}", "{a.b:short} and {c:comma}{d}", "a {{} b", "}", "Purse: {skyblock.purse:short} §a", "{ a.b }")) {
            var values = new TemplateText();
            assertEquals(text, values.source(values.read(text)));
        }
    }

    @Test
    void onlyValuesInPastedTextBecomeValues() {
        var values = new TemplateText();
        String read = values.paste("x {skyblock.purse:short} {not a value} {");
        assertEquals("x {skyblock.purse:short} {{}not a value} {{}", values.source(read));
    }

    @Test
    void severalComparisonsAreRead() {
        var read = Conditions.read("skyblock.purse > 5 and area == \"a and b or \\\" c\" and ready == true", id -> Kind.NUMBER).orElseThrow();
        assertEquals(3, read.parts().size());
        assertEquals("a and b or \" c", read.parts().get(1).to());
        assertEquals("skyblock.purse > 5 and area == \"a and b or \\\" c\" and ready == true", read.source());
        assertEquals("skyblock.purse > 5 or ready == true", read.without(1).any(true).source());
        assertTrue(Conditions.read("a.or == 1 or b.and == 2", id -> Kind.NUMBER).orElseThrow().any());
        assertEquals("Pick a value to compare", read.add().problem());
        for (String more : List.of("a == 1 and b == 2 or c == 3", "not a and b == 1", "a == 1 and", "(a == 1 or b == 2)",
                "a == 1 or b == 2 or c == 3 or d == 4 or e == 5")) {
            assertEquals(Optional.empty(), Conditions.read(more, id -> Kind.NUMBER), more);
        }
    }

    @Test
    void oneComparisonIsRead() {
        var read = Condition.read("skyblock.purse >= 1_000", id -> Kind.NUMBER).orElseThrow();
        assertEquals(new Condition("skyblock.purse", Kind.NUMBER, ">=", "1_000"), read);
        assertEquals("skyblock.purse >= 1000", read.source());
        assertEquals("a \"b\" \\", Condition.read("x == " + new Condition("x", Kind.TEXT, "==", "a \"b\" \\").source().substring(5), id -> Kind.TEXT)
                .orElseThrow().to());
        for (String more : List.of("a == 1 and b == 2", "not a", "a", "a == b", "(a == 1)", "a > \"x\"")) {
            assertEquals(Optional.empty(), Condition.read(more, id -> Kind.NUMBER), more);
        }
    }

    @Test
    void amountsAreWrittenAsPlayersWriteThem() {
        assertEquals("1500000", Condition.amount("1.5m").orElseThrow());
        assertEquals("1500", Condition.amount("1,500").orElseThrow());
        assertEquals("-2.5", Condition.amount(" -2.50 ").orElseThrow());
        assertTrue(Condition.amount("many").isEmpty());
    }

    @Test
    void aTimeIsWrittenAsItIsShown() {
        assertEquals("300", Condition.seconds("5m").orElseThrow());
        assertEquals("5400", Condition.seconds("1h 30m").orElseThrow());
        assertEquals("90", Condition.seconds("90").orElseThrow());
        assertEquals("187200", Condition.seconds("2d 4h").orElseThrow());
        assertEquals("1.5", Condition.seconds("1.5s").orElseThrow());
        for (String wrong : List.of("", "m", "5m x", "5x")) assertTrue(Condition.seconds(wrong).isEmpty(), wrong);
    }

    @Test
    void aDateIsNotComparedAsText() {
        var names = new Names(List.of("v\tskyblock.date\tSkyblockDate\t", "v\tclock.date\tString\t"), id -> "");
        assertFalse(names.comparable(names.value("skyblock.date").orElseThrow()));
        assertTrue(names.comparable(names.value("clock.date").orElseThrow()));
    }

    @Test
    void idsBecomeWords() {
        assertEquals("Purse", NAMES.name("skyblock.purse"));
        assertEquals("Piles left to build", NAMES.value("combat.kuudra_build_piles_left").orElseThrow().name());
        assertEquals("Kuudra build", NAMES.value("combat.kuudra_build_piles_left").orElseThrow().group());
        assertEquals("Cookie is active (Booster Cookie)", NAMES.name("cookie.active"));
        assertEquals(Kind.TIME, NAMES.value("cookie.seconds_left").orElseThrow().kind());
        assertTrue(NAMES.value("hud.card").isEmpty(), "a card cannot stand in a line");
        assertEquals("Time to Dark Auction", Names.derived("event.dark_auction.seconds", "", "", Kind.TIME));
        assertEquals(List.of("item", "coins"), NAMES.event("auction.sold").orElseThrow().fields());
    }

    @Test
    void aNewValueGetsAPlainNameWithoutHelp() {
        var names = new Names(List.of("v\tfishing.shoal_seconds_left\tLong\tfishing.shoal", "v\tfishing.shoal_nearest_distance\tLong\tfishing.shoal",
                "v\tfishing.shoal_catches_session\tLong\tfishing.shoal", "v\tfishing.shoal_xp_per_hour\tLong\tfishing.shoal",
                "v\tfishing.shoal_left\tLong\tfishing.shoal", "v\tfishing.shoal_card_shown\tBoolean\tfishing.shoal",
                "v\tmayor.perk.slayer_xp_buff.active\tBoolean\t", "e\tfishing.shoal_found\tfishing.shoal\t"),
                id -> id.isEmpty() ? "" : "Fish shoals");
        assertEquals("Time left", names.value("fishing.shoal_seconds_left").orElseThrow().name());
        assertEquals("Distance to the nearest shoal in blocks", names.value("fishing.shoal_nearest_distance").orElseThrow().name());
        assertEquals("Catches this session", names.value("fishing.shoal_catches_session").orElseThrow().name());
        assertEquals("XP per hour", names.value("fishing.shoal_xp_per_hour").orElseThrow().name());
        assertEquals("Shoal left", names.value("fishing.shoal_left").orElseThrow().name());
        assertTrue(names.value("fishing.shoal_card_shown").orElseThrow().inner(), "how the mod shows it is not listed");
        assertEquals("Slayer XP Buff is active", names.value("mayor.perk.slayer_xp_buff.active").orElseThrow().name());
        assertEquals("Shoal is found", names.event("fishing.shoal_found").orElseThrow().name());
        assertEquals("Fishing \u00b7 Fish shoals", names.value("fishing.shoal_left").orElseThrow().heading());
    }

    @Test
    void anyWordOfTheNameTheGroupOrTheIdFinds() {
        var piles = NAMES.value("combat.kuudra_build_piles_left").orElseThrow();
        assertEquals(0, Names.match(piles, "pil"));
        assertEquals(1, Names.match(piles, "left piles"));
        assertEquals(2, Names.match(piles, "kuudra piles"));
        assertEquals(3, Names.match(piles, "combat.kuudra"));
        assertEquals(-1, Names.match(piles, "garden"));
    }

    @Test
    void unitsCoordinatesAndCountsReadAsWords() {
        String feature = "fishing.shoal";
        for (String[] pair : new String[][]{{"progress_percent", "Progress in %"}, {"spot_x", "X coordinate of spot"}, {"y", "Y coordinate"},
                {"creature_count", "Number of creatures"}, {"catches_total", "Catches in total"}, {"delay_ms", "Delay in milliseconds"},
                {"spot_distance", "Distance to spot in blocks"}}) {
            assertEquals(pair[1], Names.derived("fishing.shoal_" + pair[0], feature, "Fish shoals", Kind.NUMBER), pair[0]);
        }
        for (String[] pair : new String[][]{{"boss_time_left_seconds", "Boss time left"}, {"time_left_seconds", "Time left"},
                {"since_seconds", "Time since the last one"}, {"last_catch_ago_seconds", "Time since last catch"},
                {"next_seconds", "Time to the next one"}, {"rod_ready_seconds", "Time until rod is ready"},
                {"boss_spawn_seconds", "Time to boss spawn"}, {"seconds", "Time"}}) {
            assertEquals(pair[1], Names.derived("fishing.shoal_" + pair[0], feature, "Fish shoals", Kind.TIME), pair[0]);
        }
        assertEquals("Fish shoals levels up", NameWords.event("fishing.shoal_level_up", feature, "Fish shoals"));
    }
}
