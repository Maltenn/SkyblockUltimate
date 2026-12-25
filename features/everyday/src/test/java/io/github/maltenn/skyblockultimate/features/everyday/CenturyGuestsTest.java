package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.CenturyPatterns;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.EntityUsed;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.PlayerTag;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Span;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.Facts.SeenEntity;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CenturyGuestsTest {
    private static final String PROFILE = "11111111-1111-4111-8111-111111111111";
    private static final String FULL = "This person has had too much cake today!";
    private static final int AQUA = 0x55FFFF, BLUE = 0x5555FF, GREEN = 0x55FF55, GOLD = 0xFFAA00;

    @TempDir Path folder;
    private ReplayHarness game;
    private Values values;
    private ValuePublisher<SkyblockItem> hand;
    private Instant now = Instant.parse("2027-06-12T18:00:00Z");

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, () -> now, new GeneratedModule().modules().stream()
                .map(m -> new ModuleDescriptor(m.id(), m.dependsOn(), m.features().stream()
                        .filter(f -> f.id().equals(Id.of("everyday.century_guests"))).toList()))
                .toArray(ModuleDescriptor[]::new));
        values = game.session().values();
        hand = values.publish(SkyblockValues.HELD_ITEM);
        game.warp("mini1", "hub", "Apple", PROFILE);
    }

    @AfterEach
    void healthy() {
        assertEquals(List.of(), game.errors());
    }

    private static SkyblockItem item(String id, String... lore) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(lore), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    private void invitation(String... colors) {
        var lore = new ArrayList<>(List.of("Consumable", "", "Level colors missing:"));
        lore.addAll(List.of(colors));
        lore.addAll(List.of("", "You may only gain the bonus once!", "", "RARE"));
        hand.set(item("CENTURY_PARTY_INVITATION", lore.toArray(String[]::new)));
    }

    private static String uuid(int id) {
        return new UUID(0x4000, Long.MIN_VALUE + id).toString();
    }

    /** Draws a player's name plate and says whether it got the mark. */
    private boolean drawn(int id, int level, Span... rest) {
        var spans = new ArrayList<>(List.of(new Span("[", 0x555555, false), new Span("" + level, GREEN, false),
                new Span("] ", 0x555555, false), new Span("Player" + id + " ", AQUA, false)));
        spans.addAll(List.of(rest));
        String plain = String.join("", spans.stream().map(Span::text).toList());
        return game.services().nameTagText().editPlayer(new PlayerTag(id, "Player" + id, uuid(id), plain, spans))
                .map(edit -> edit.spans().getLast().text().equals(" ◀")).orElse(false);
    }

    private static Span team(int rgb) {
        return new Span("⛃", rgb, false);
    }

    /** Players at x = their id. */
    private void see(int... ids) {
        var rows = new ArrayList<SeenEntity>();
        for (int id : ids) {
            rows.add(new SeenEntity(id, SeenEntity.BODY, "minecraft:player", id, 64, 0, 1, 2, "real", null));
            rows.add(new SeenEntity(id, SeenEntity.PLAYER_PROFILE, "Player" + id, id, 64, 0, 1, 2, uuid(id), null));
        }
        game.accept(new Facts.Entities("Me", 0, 64, 0, rows));
    }

    private CenturyGuests.Card card() {
        return values.get(CenturyGuests.CARD).orElseThrow();
    }

    private int outlines() {
        return game.services().worldShapes().shapes().size();
    }

    private void quiet() {
        assertTrue(values.get(CenturyGuests.CARD).isEmpty());
        assertTrue(values.get(CenturyGuests.LEFT).isEmpty() && values.get(CenturyGuests.NEARBY).isEmpty());
        assertEquals(Element.EMPTY, CenturyGuests.content(values));
        assertTrue(game.services().nameTagText().playersEmpty());
        assertFalse(game.session().mobs().wanted());
        assertEquals(0, outlines());
    }

    /** The whole lore of a new invitation, from Skysoft item_list/items.json. */
    @Test
    void readsEveryColourOfANewInvitation() {
        var lore = List.of("Consumable", "", "Click on a player while holding this", "item to add their SkyBlock Level",
                "color to this item.", "", "Find one of each SkyBlock Level", "color to permanently consume this",
                "item and permanently gain +1☯ Social", "Wisdom and 250,000 Coins.", "", "Level colors missing:",
                "[0] - [39] Gray", "[40] - [79] White", "[80] - [119] Yellow", "[120] - [159] Green",
                "[160] - [199] Dark Green", "[200] - [239] Aqua", "[240] - [279] Cyan", "[280] - [319] Blue",
                "[320] - [359] Pink", "[360] - [399] Purple", "[400] - [439] Gold", "[440] - [479] Red",
                "[480]+ Dark Red", "", "You may only gain the bonus once!", "", "RARE");
        var levels = ((CenturyGoal.Party) CenturyGoal.Party.read(lore).orElseThrow()).missing();
        assertEquals(13, levels.size());
        for (int i = 0; i < 13; i++) assertEquals(i * 40, levels.get(i).from());
        assertEquals(new CenturyGoal.Levels("Dark Red", 480, Integer.MAX_VALUE), levels.getLast());
    }

    @Test
    void examplesMatch() {
        for (var pattern : List.of(CenturyPatterns.MISSING, CenturyPatterns.COLOR, CenturyPatterns.PLAYER,
                CenturyPatterns.TEAM, CenturyPatterns.FULL)) {
            for (String line : pattern.examples()) assertTrue(pattern.compiled().matcher(line).matches(), line);
        }
    }

    @Test
    void invitationMarksOnlyMissingColours() {
        quiet();
        invitation("[80] - [119] Yellow", "[440] - [479] Red", "[480]+ Dark Red");
        assertEquals(3L, values.get(CenturyGuests.LEFT).orElseThrow());
        assertEquals(List.of("Yellow", "Red", "Dark Red"), card().missing());
        assertFalse(drawn(1, 79));
        assertTrue(drawn(9, 80));
        assertTrue(drawn(4, 119, team(BLUE)));
        assertFalse(drawn(5, 120));
        assertTrue(drawn(6, 512));
        see(1, 4, 5, 6, 9);
        // The nearest player per colour is enough for the card, everybody useful is outlined.
        assertEquals(List.of(new CenturyGuests.Guest("Yellow", "Player4", 4), new CenturyGuests.Guest("Dark Red", "Player6", 6)),
                card().guests());
        assertEquals(List.of("Red"), card().missing());
        assertEquals(3L, values.get(CenturyGuests.NEARBY).orElseThrow());
        assertEquals(3, outlines());
        game.kernel().settings().set(CenturyGuests.OUTLINE, false);
        assertEquals(0, outlines());
        game.kernel().settings().set(CenturyGuests.OUTLINE, true);

        // The clicked colour leaves the lore; plates are asked again.
        long version = game.services().nameTagText().version();
        invitation("[440] - [479] Red");
        assertTrue(game.services().nameTagText().version() > version);
        assertFalse(drawn(4, 119));
        see(1, 4, 5, 6, 9);
        assertEquals(0, outlines());
        assertNotEquals(Element.EMPTY, CenturyGuests.content(values));
        hand.set(item("HYPERION", "Level colors missing:", "[440] - [479] Red"));
        quiet();
        invitation();
        quiet();
        // A line between the heading and the colours does not hide them.
        hand.set(item("CENTURY_PARTY_INVITATION", "Level colors missing:", "", "[80] - [119] Yellow"));
        assertEquals(1L, values.get(CenturyGuests.LEFT).orElseThrow());
        assertEquals(List.of(), game.said());
    }

    @Test
    void cakeMarksItsTeamAndNotTheBankerEmblem() {
        hand.set(item("SLICE_OF_BLUEBERRY_CAKE"));
        assertTrue(drawn(1, 172, team(BLUE)));
        assertFalse(drawn(2, 72, team(GREEN)));
        assertFalse(drawn(3, 72, team(GOLD)));
        assertTrue(drawn(4, 72, team(GOLD), new Span(" ", GOLD, false), team(BLUE)));
        assertFalse(drawn(5, 72, new Span("♲", BLUE, false)));
        see(1, 2, 3, 4, 5);
        assertEquals("Blue", card().team());
        assertEquals(List.of("Player1", "Player4"), card().guests().stream().map(CenturyGuests.Guest::name).toList());
        assertEquals(2, outlines());
        assertTrue(values.get(CenturyGuests.LEFT).isEmpty());
        game.kernel().settings().set(CenturyGuests.CAKE, false);
        quiet();
    }

    private void feed(int id) {
        game.kernel().events().post(new EntityUsed(id, new Vec3(id, 64, 0), List.of(), now.toEpochMilli()));
    }

    private void full() {
        game.accept(new Facts.Chat(GameText.of(FULL), false));
    }

    @Test
    void fullPlayersStayUnmarkedForTheDayAcrossWarps() {
        hand.set(item("SLICE_OF_BLUEBERRY_CAKE"));
        assertTrue(drawn(1, 172, team(BLUE)) && drawn(2, 172, team(BLUE)));
        see(1, 2);
        // An answer long after the click belongs to nobody.
        feed(2);
        now = now.plusSeconds(5);
        full();
        assertTrue(drawn(2, 172, team(BLUE)));
        feed(1);
        full();
        assertFalse(drawn(1, 172, team(BLUE)));
        assertTrue(drawn(2, 172, team(BLUE)));
        see(1, 2);
        assertEquals(List.of("Player2"), card().guests().stream().map(CenturyGuests.Guest::name).toList());

        hand.clear();
        game.warp("mini2", "hub", "Apple", PROFILE);
        hand.set(item("SLICE_OF_BLUEBERRY_CAKE"));
        assertFalse(drawn(1, 172, team(BLUE)));
        hand.set(item("SLICE_OF_CHEESECAKE"));
        hand.set(item("SLICE_OF_BLUEBERRY_CAKE"));
        now = now.plus(Duration.ofDays(1));
        assertTrue(drawn(1, 172, team(BLUE)));
    }
}
