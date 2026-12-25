package io.github.maltenn.skyblockultimate.domain.tab;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.skyblock.TabList;
import io.github.maltenn.skyblockultimate.api.skyblock.TabWidget;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.text.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TabListParserTest {
    private final TabListParser parser;

    TabListParserTest() {
        PatternCatalog catalog = new PatternCatalog();
        TabPatterns.register(catalog);
        parser = new TabListParser(catalog);
    }

    @Test
    void riftWidgetFollowsPlayerColumn() {
        var tab = parser.parse(tabList(List.of(List.of("Players (1)", "Alex", "Good to know:",
                " Lifetime Motes: 593,922")), "")).tabList();
        var widget = tab.widget("Good to know").orElseThrow();
        assertTrue(widget.known());
        assertEquals(List.of("Lifetime Motes: 593,922"), widget.lines());
    }

    /** Four columns of twenty entries, padded with blanks, as the game sends them. */
    static Facts.TabList tabList(List<List<String>> columns, String footer) {
        List<GameText> entries = new ArrayList<>();
        for (List<String> column : columns) {
            for (int i = 0; i < 20; i++) {
                entries.add(GameText.of(i < column.size() ? column.get(i) : ""));
            }
        }
        return new Facts.TabList(GameText.of("You are playing on MC.HYPIXEL.NET"), GameText.of(footer), entries);
    }

    static Facts.TabList hub() {
        return tabList(List.of(
                List.of("§a§lPlayers §f(3)", "[302] PlayerOne ♲", "[150] PlayerTwo",
                        "[12] PlayerThree🎂"),
                List.of("     §3§lInfo", "Area: §bHub", "Server: §8mini12A", "Gems: §a1,005",
                        "Fairy Souls: §d11/267", "", "Profile: §eBanana ♲",
                        " SB Level: §8[§b302§8] §b45§3/§b100 XP", " Bank: §61.2B / 300M",
                        " Interest: §b23h (1M)", "", "§e§lSkills: §a55.3", " Farming 60: §cMAX",
                        " Mining 50: §a12.3%"),
                List.of("     §3§lInfo", "§9§lCommissions:", " Goblin Slayer: §c40%",
                        " Mithril Miner: §aDONE", "", "Strange New Widget:", " something new"),
                List.of("     §3§lInfo", "Pet:", " [Lvl 100] Golden Dragon")),
                "§a§lActive Effects\n§7No effects active.\n\n§d§lCookie Buff\n§7Not active!");
    }

    @Test
    void splitsPlayersAndWidgetsAndReadsTheInfoValues() {
        ParsedTabList read = parser.parse(hub());
        TabList tab = read.tabList();

        assertEquals(List.of("[302] PlayerOne ♲", "[150] PlayerTwo", "[12] PlayerThree"), tab.players());
        assertEquals(List.of("Area", "Server", "Gems", "Fairy Souls", "Profile", "Skills", "Commissions",
                "Strange New Widget", "Pet"), tab.widgets().stream().map(TabWidget::name).toList());

        TabWidget skills = tab.widget("skills").orElseThrow();
        assertEquals("55.3", skills.headerValue());
        assertEquals(List.of("Farming 60: MAX", "Mining 50: 12.3%"), skills.lines());
        assertEquals(Optional.of("40%"), tab.widget("Commissions").orElseThrow().value("Goblin Slayer"));
        assertFalse(tab.widget("Strange New Widget").orElseThrow().known());
        assertEquals(List.of("Strange New Widget:"), read.unknownWidgets());

        assertEquals(Optional.of("Hub"), read.area());
        assertEquals(Optional.of("Banana"), read.profile());
        assertEquals(Optional.of(302L), read.skyblockLevel());
        assertEquals(Optional.of(1_005L), read.gems());
        assertEquals(Optional.of(11L), read.fairySouls());
        assertEquals(Optional.of("1.2B"), read.bank());
        assertEquals(List.of("Active Effects", "No effects active.", "Cookie Buff", "Not active!"), tab.footer());
    }

    @Test
    void aCoopsBankHasTheOwnAccountBesideIt() {
        ParsedTabList read = parser.parse(tabList(List.of(List.of("Info", "Profile: Banana", " Bank: 25M / 3.4M")), ""));
        assertEquals(Optional.of("25M"), read.bank());
        assertEquals(Optional.of("3.4M"), read.personalBank());
        assertEquals(Optional.empty(), parser.parse(tabList(List.of(List.of("Info", "Profile: Banana", " Bank: 25M")), "")).personalBank());
    }

    @Test
    void aKnownWidgetEndsAPlayerListThatHasNoInfoHeader() {
        ParsedTabList read = parser.parse(tabList(List.of(
                List.of("Guests (1)", "[200] Visitor", "Minions: 20/25", " Cobblestone Minion XI")), ""));
        assertEquals(List.of("[200] Visitor"), read.tabList().players());
        assertEquals(List.of(" Cobblestone Minion XI".strip()), read.tabList().widget("Minions").orElseThrow().lines());
    }

    @Test
    void aListWithoutSkyblockHeadersIsPlayersOnly() {
        // Seen live while a server loads: plain names, no "Players (n)" or "Info" columns.
        ParsedTabList read = parser.parse(tabList(List.of(List.of("[223] Player1 ✴", "Player2", "Player3")), ""));
        assertEquals(List.of("[223] Player1 ✴", "Player2", "Player3"), read.tabList().players());
        assertTrue(read.tabList().widgets().isEmpty());
        assertTrue(read.unknownWidgets().isEmpty());
    }

    @Test
    void anEmptyTabListIsEmpty() {
        ParsedTabList read = parser.parse(new Facts.TabList(GameText.EMPTY, GameText.EMPTY, List.of()));
        assertTrue(read.tabList().widgets().isEmpty());
        assertTrue(read.tabList().players().isEmpty());
        assertTrue(read.tabList().footer().isEmpty());
    }
}
