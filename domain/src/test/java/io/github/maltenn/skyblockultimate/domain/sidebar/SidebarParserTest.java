package io.github.maltenn.skyblockultimate.domain.sidebar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockDate;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SidebarParserTest {
    private final SidebarParser parser;

    SidebarParserTest() {
        PatternCatalog catalog = new PatternCatalog();
        SidebarPatterns.register(catalog);
        parser = new SidebarParser(catalog);
    }

    @Test
    void liveCurrenciesAndIronmanTitle() {
        ParsedSidebar read = parser.parse(new Facts.Scoreboard(GameText.of("SKYBLOCK ♲"),
                List.of(GameText.of("Brass: 260"), GameText.of("Motes: 2,868,062.5 (+10)"))));
        assertEquals(Optional.of("Ironman"), read.profileMode());
        assertEquals(Optional.of(260L), read.copper());
        assertEquals(Optional.of(2_868_062.5), read.motes());
        assertEquals(Optional.of(2_868_052.5), parse("Motes: 2,868,052.5").motes());
        assertTrue(parse("Motes: 2,8.5").motes().isEmpty());
        assertTrue(parse("Village ♲").profileMode().isEmpty());
        assertEquals(Optional.of("Stranded"), parser.parse(new Facts.Scoreboard(GameText.of("SKYBLOCK ☀"),
                List.of(GameText.of("Motes: 5")))).profileMode());
    }

    @Test
    void bingoTitle() {
        assertEquals(Optional.of("Bingo"), parser.parse(new Facts.Scoreboard(GameText.of("SKYBLOCK Ⓑ"), List.of())).profileMode());
        assertEquals(Optional.of("Bingo"), parse(" Ⓑ Bingo").profileMode());
    }

    private ParsedSidebar parse(String... lines) {
        return parser.parse(new Facts.Scoreboard(GameText.of("§e§lSKYBLOCK"),
                Arrays.stream(lines).map(GameText::of).toList()));
    }

    @Test
    void readsAFullHubSidebar() {
        // The layout of a hub sidebar, with the emoji fillers and leftover colour codes Hypixel
        // puts in the team prefixes and suffixes.
        ParsedSidebar read = parse(
                "§712/14/26 §8m1A🎂",
                "👾",
                " Late Winter 14th🎉",
                " §710:40pm §b☽",
                " §7⏣ §bVillage",
                " §7♲ §7Ironman",
                "🌠",
                "Purse: §6423,085,776 §e(+5)",
                "Bits: §b140,965",
                "",
                "Objective",
                "§eTalk to the Banker",
                "",
                "§ewww.hypixel.net");

        assertEquals("SKYBLOCK", read.sidebar().title());
        assertEquals(Optional.of(423_085_776L), read.purse());
        assertEquals(Optional.of(140_965L), read.bits());
        assertEquals(Optional.of("Village"), read.area());
        assertEquals(Optional.of("m1A"), read.server());
        assertEquals(Optional.of(new SkyblockDate(SkyblockDate.Season.LATE_WINTER, 14)), read.date());
        assertEquals(Optional.of("10:40pm"), read.time());
        assertEquals(Optional.of("Ironman"), read.profileMode());
        assertEquals(Optional.of("Talk to the Banker"), read.objective());
        assertTrue(read.sidebar().unparsed().isEmpty(), read.sidebar().unparsed().toString());
        assertEquals(List.of(
                List.of("12/14/26 m1A"),
                List.of("Late Winter 14th", "10:40pm ☽", "⏣ Village", "♲ Ironman"),
                List.of("Purse: 423,085,776 (+5)", "Bits: 140,965"),
                List.of("Objective", "Talk to the Banker"),
                List.of("www.hypixel.net")), read.sidebar().sections());
    }

    /** Every arrow, an unknown weather sign, a dungeon room after the server and a gain the game cut off. */
    @Test
    void linesWithAnyTailAreStillRead() {
        for (String arrow : List.of("⬆", "⬇", "⬅", "➡", "⬈", "⬉", "⬊", "⬋")) {
            assertEquals(Optional.of("Talk to the Banker"), parse("Objective " + arrow, "Talk to the Banker").objective());
        }
        ParsedSidebar read = parse("11/15/24 m4F 830,-420", " 8:50am ❄", " Village", "Purse: 1,234,567 (+12,3",
                "Bits: 500 (+2");
        assertEquals(Optional.of("m4F"), read.server());
        assertEquals(Optional.of("8:50am"), read.time());
        assertEquals(Optional.of("Village"), read.area());
        assertEquals(Optional.of(1_234_567L), read.purse());
        assertEquals(Optional.of(500L), read.bits());
        assertTrue(read.sidebar().unparsed().isEmpty());
    }

    @Test
    void readsIslandCurrenciesAndReportsUnknownLines() {
        ParsedSidebar read = parse(
                "ф Wizard Tower", "Motes: 137,242", "Copper: 3,416", "Sowdust: 116,235,794", "North Stars: 1,539",
                "Slayer Quest", "Revenant Horror IV", " (12/1,500) Combat XP");
        assertEquals(Optional.of("Wizard Tower"), read.area());
        assertEquals(Optional.of(137_242.0), read.motes());
        assertEquals(Optional.of(3_416L), read.copper());
        assertEquals(Optional.of(116_235_794L), read.sowdust());
        assertEquals(Optional.of(1_539L), read.northStars());
        ParsedSidebar rising = parse("Sowdust: 30.1M (+798)");
        assertTrue(rising.sowdust().isEmpty(), "a shortened number is no balance");
        assertEquals(List.of(), rising.sidebar().unparsed());
        assertTrue(read.purse().isEmpty());
        assertEquals(List.of("Slayer Quest", "Revenant Horror IV", "(12/1,500) Combat XP"), read.sidebar().unparsed());
    }

    @Test
    void readsTheAreaAfterTheTimeWhenItsIconIsNotText() {
        // Live 2026-12-14: the area icon is a private-use font glyph, removed by cleaning.
        ParsedSidebar read = parse(
                "12/14/26 m70CE", "  ", " Winter 18th", " 12:10pm ☽", " \ue067 The Garden \ue07f x8",
                "   Plot - 12", "       ", "Purse: 23,056,953", "Bits: 16,278", "www.hypixel.net");
        assertEquals(Optional.of("The Garden"), read.area());
        assertEquals(Optional.of(23_056_953L), read.purse());
        assertEquals(List.of("Plot - 12"), read.sidebar().unparsed());

        ParsedSidebar island = parse("12/14/26 m115BD", " Winter 17th", " 7:10pm", "  Your Island", "Purse: 5");
        assertEquals(Optional.of("Your Island"), island.area());
    }

    @Test
    void weatherAndSignedChangesDoNotDisplaceAreaOrObjective() {
        ParsedSidebar read = parse("Summer 12", "§e8:50am☔", "Village", "Piggy: 1,234.5 (-12.5)",
                "Quest", "Talk to the Banker");
        assertEquals(Optional.of("8:50am"), read.time());
        assertEquals(Optional.of("Village"), read.area());
        assertEquals(Optional.of(1234L), read.purse());
        assertEquals(Optional.of("Talk to the Banker"), read.objective());
        assertTrue(read.sidebar().unparsed().isEmpty());
    }

    @Test
    void coloursOfARowOfSymbolsAreReadOneByOne() {
        var lines = List.of(GameText.of("Effigies: §c⧯§c⧯§7⧯§c⧯§c⧯§7⧯"), GameText.of("Effigies: ⧯⧯⧯⧯⧯⧯"),
                GameText.of("Hearts §c❤❤"), new GameText("Effigies: ⧯⧯⧯", "Effigies: §c⧯⧯§r⧯"), GameText.of("⧯⧯⧯"));
        var sidebar = parser.parse(new Facts.Scoreboard(GameText.EMPTY, lines)).sidebar();
        assertEquals(java.util.Map.of(0, List.of(12, 12, 7, 12, 12, 7)), sidebar.symbolColors());
    }

    @Test
    void segmentColoursSurviveCleaningButUnknownOrMixedTextIsNotAReading() {
        String bar = "▎".repeat(25);
        var lines = List.of(GameText.of("§a§7" + bar),
                new GameText(bar, "§a" + "▎".repeat(5) + "§r§7§l" + "▎".repeat(20)),
                GameText.of("§e" + "▎".repeat(20) + "§7" + "▎".repeat(5)),
                GameText.of("§c" + bar), GameText.of(bar), GameText.of("§a" + bar + " extra"));
        var sidebar = parser.parse(new Facts.Scoreboard(GameText.EMPTY, lines)).sidebar();
        assertEquals(java.util.Map.of(0, 0, 1, 20, 2, 80, 3, 100), sidebar.barPercent());
        assertEquals(bar, sidebar.lines().get(0));
    }

    @Test
    void namesEachLineByWhatItIsNotByWhatItSays() {
        assertEquals(List.of("server", "", "date", "time", "area", "area_detail", "", "purse", "bits", "brass", "sowdust", "",
                        "objective", "objective", "", "slayer_quest", "slayer_quest", "slayer_quest", "", "jacobs_contest",
                        "jacobs_contest", "", "footer"),
                parse("12/14/26 m70CE", "  ", " Winter 18th", " 12:10pm ☽", " \ue067 The Garden \ue07f x8", "   Plot - 12",
                        " ", "Purse: 23,056,953", "Bits: 16,278", "Brass: 260", "Sowdust: 5", "", "Objective ⬈", "Talk: now", "",
                        "Slayer Quest", "Revenant Horror V", "(9,999/12k) Combat", "", "Jacob's Contest", "Wheat 12m 3s", "",
                        "www.hypixel.net").sidebar().kinds());
        assertEquals(parse("Cleared: 43% (98)").sidebar().kinds(), parse("Cleared: 100% (300)").sidebar().kinds());
        assertEquals(List.of("objective", "objective", "footer"),
                parse("Objective", "Break a log", "www.hypixel.net").sidebar().kinds());
        assertEquals(List.of("other"), parse("⬛⬛").sidebar().kinds());
    }

    @Test
    void anEmptyOrStrangeSidebarIsNotAnError() {
        ParsedSidebar read = parse();
        assertTrue(read.sidebar().lines().isEmpty());
        read = parse("Purse: lots", "Late Winter 40th", "⏣ ");
        assertTrue(read.purse().isEmpty());
        assertTrue(read.date().isEmpty());
        assertTrue(read.area().isEmpty());
    }
}
