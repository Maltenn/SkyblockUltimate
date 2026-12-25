package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.text.PatternOverride;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.core.ui.ElementLayout;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextCanvas;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** After every change a menu shows the same as in a game that sees it for the first time. */
class KeptMenusTest {
    private static final String APPLE = "00000000-0000-0000-0000-000000000001";
    private static final String PEAR = "00000000-0000-0000-0000-000000000002";
    @TempDir Path folder;
    private int games;
    private int clock;

    @AfterEach void undo() {
        TextPattern.applyRemote(Map.of(), ignored -> false);
    }

    /** A game with some features, on a page that is painted again and again. */
    private final class Game {
        private final Set<String> features;
        private final String title;
        private final Map<Setting<Object>, Object> settings = new HashMap<>();
        private final ElementLayout layout = new ElementLayout(new FixedWidthMeasurer());
        private final ReplayHarness game;
        private double price;
        private String profile;

        Game(String title, Set<String> features) {
            this.title = title;
            this.features = features;
            var module = new GeneratedModule().modules().getFirst();
            game = ReplayHarness.withServices(folder.resolve("game-" + games++), () -> Instant.EPOCH, new ModuleDescriptor(
                    module.id(), module.dependsOn(), module.features().stream()
                    .filter(f -> features.contains(f.id().value())).toList()));
            warp(APPLE);
            price(20);
        }

        void warp(String id) {
            profile = id;
            game.warp("mini" + games, "hub", id, id);
            game.accept(new Facts.MenuOpened(1, GameText.of(title), 54));
        }

        void price(double coins) {
            price = coins;
            for (String id : List.of("SHARD_CINDER_BAT", "SHARD_BIRRIES")) game.prices().bazaar(id, coins * 2, coins);
            game.kernel().events().post(new PricesUpdated(PricesUpdated.Source.BAZAAR));
        }

        @SuppressWarnings("unchecked")
        <T> void set(Setting<T> setting, T value) {
            settings.put((Setting<Object>) setting, value);
            game.kernel().settings().set(setting, value);
        }

        /** The panel, every slot mark and what the pointer shows on each slot. */
        String paint(SlotItem... icons) {
            var page = new ArrayList<>(List.of(icons));
            page.add(icon(49, "Close", "Ends in " + clock++ + "s"));
            game.accept(new Facts.MenuContents(1, page));
            var menu = game.kernel().services().get(SkyblockState.class).menu().orElseThrow();
            var panels = game.services().menuPanels();
            panels.update(new MenuContents(Optional.of(menu), List.of()), Themes.MODERN, layout);
            var canvas = new TextCanvas(160, 90);
            panels.drawList().replay(canvas);
            var out = new StringBuilder(canvas.toString());
            for (var item : menu.items()) {
                out.append('\n').append(item.slot()).append(game.services().slotOverlays().menuSlotDecoration(item, menu));
                panels.hover(menu, item, false, Themes.MODERN, layout);
                var card = new TextCanvas(160, 90);
                panels.hoverDrawList().replay(card);
                out.append('\n').append(card);
            }
            assertEquals(List.of(), game.errors());
            return out.toString();
        }

        /** {@link #paint}, compared with a new game in the same state. */
        String check(SlotItem... icons) {
            var fresh = new Game(title, features);
            settings.forEach(fresh::set);
            fresh.price(price);
            if (!profile.equals(APPLE)) fresh.warp(profile);
            String expected = fresh.paint(icons);
            String shown = paint(icons);
            assertEquals(expected, shown);
            return shown;
        }
    }

    private static SlotItem icon(int slot, String name, String... lore) {
        return new SlotItem(slot, "minecraft:player_head", null, 1, GameText.of(name),
                List.of(lore).stream().map(GameText::of).toList());
    }

    private static void correct(TextPattern pattern, String regex, String example) {
        var rejected = TextPattern.applyRemote(Map.of(pattern.key(), new PatternOverride(regex, List.of(example))), id -> false);
        assertTrue(rejected.isEmpty(), rejected.toString());
    }

    private static SlotItem heart(int whispers, int tokens) {
        return icon(1, "Heart of the Forest", "Tokens of the Forest: " + tokens, "Forest Whispers: " + whispers);
    }

    private static SlotItem sweep(int level, String... more) {
        var lore = new ArrayList<>(List.of("Level " + level + "/50"));
        lore.addAll(List.of(more));
        lore.add("ENABLED");
        return icon(2, "Sweep", lore.toArray(String[]::new));
    }

    @Test void forestTree() {
        var game = new Game("Heart of the Forest", Set.of("foraging.hotf"));
        var speed = icon(3, "Speed Boost", "Level 4/50", "ENABLED");
        var locked = icon(2, "Sweep", "LOCKED", "Cost: 1 Token of the Forest");
        var shown = new ArrayList<String>();
        shown.add(game.check(heart(5_000, 3), sweep(2), speed));
        shown.add(game.check(heart(5_000, 3), sweep(3), speed));
        shown.add(game.check(heart(100, 3), sweep(3), speed));
        game.set(Hotf.LEVELS, 3L);
        shown.add(game.check(heart(100, 3), sweep(3), speed));
        // A price that is not the documented one.
        shown.add(game.check(heart(100, 3), sweep(3, "Cost: 126 Forest Whispers"), speed));
        assertEquals(shown.size(), Set.copyOf(shown).size(), shown.toString());
        assertTrue(shown.getLast().contains("126"), shown.getLast());
        // The other profile knows nothing of that price. Then the same profile after a warp.
        game.warp(PEAR);
        String token = game.check(heart(100, 3), locked, speed);
        assertNotEquals(token, game.check(heart(100, 0), locked, speed));
        game.warp(PEAR);
        assertEquals(token, game.check(heart(100, 3), locked, speed));
    }

    @Test void aPriceLearnedFromTheLoreChangesTheWholeRow() {
        var game = new Game("Heart of the Forest", Set.of("foraging.hotf"));
        var unknown = icon(3, "Speed Boost", "Level 4/50", "ENABLED");
        assertFalse(game.check(heart(100, 3), unknown).contains("Next level"));
        assertTrue(game.check(heart(100, 3), icon(3, "Speed Boost", "Level 4/50", "Cost: 216 Forest Whispers", "ENABLED"))
                .contains("Estimate"));
        // The perk is what it was at first, but its price is known now.
        assertTrue(game.paint(heart(100, 3), unknown).contains("Next level"));
    }

    @Test void aCorrectedPatternReadsTheForestAgain() {
        var game = new Game("Heart of the Forest", Set.of("foraging.hotf"));
        var rank = icon(2, "Sweep", "Level 2/50", "Rank 7/50", "ENABLED");
        String before = game.check(heart(100, 3), rank);
        correct(HotfPerk.LEVEL, "Rank (?<level>\\d+)(?:/(?<max>\\d+))?", "Rank 7/50");
        assertNotEquals(before, game.check(heart(100, 3), rank));
    }

    private static SlotItem bat(int owned) {
        return icon(10, "Cinderbat Shard", "Agility IV (Combat)", "Owned: " + owned + " Shards",
                "Syphon 2 more shards to level up!", "R2");
    }

    private static final SlotItem BIRRIES = icon(11, "Birries", "Wisdom X [Foraging]", "Owned: 4 Shards", "C1");

    @Test void huntingBox() {
        var game = new Game("Hunting Box", Set.of("foraging.hunting_box", "foraging.fusion", "foraging.attributes"));
        var shown = new ArrayList<String>();
        shown.add(game.check(bat(1), BIRRIES));
        shown.add(game.check(bat(900), BIRRIES));
        shown.add(game.check(bat(901), BIRRIES));
        game.price(35);
        shown.add(game.check(bat(901), BIRRIES));
        game.set(HuntingBox.KEEP_EXTRA, 5L);
        shown.add(game.check(bat(901), BIRRIES));
        game.set(HuntingBox.KEEP_NAMES, " , birries");
        shown.add(game.check(bat(901), BIRRIES));
        game.set(HuntingBox.SLOT_TEXT, false);
        shown.add(game.check(bat(901), BIRRIES));
        correct(BoxPatterns.OWNED, "Owned: (?<count>\\d)\\d* Shards", "Owned: 4 Shards");
        shown.add(game.check(bat(901), BIRRIES));
        assertEquals(shown.size(), Set.copyOf(shown).size(), shown.toString());
        game.check(BIRRIES);
        game.warp(PEAR);
        game.check(bat(3));
    }

    /** The Attribute Menu counts with the shards of the box, which it takes over at every reading of the box. */
    @Test void attributesFollowTheBox() {
        var game = new Game("Hunting Box", Set.of("foraging.hunting_box", "foraging.attributes"));
        var harness = game.game;
        harness.accept(new Facts.MenuOpened(1, GameText.of("Attribute Menu"), 54));
        game.paint(icon(10, "Agility IV", "Combat", "", "Source: Cinderbat Shard (R2)", "", "Enabled: Yes",
                "Attribute Level: 4", "Syphon 2 shards to level up!"));
        for (int owned : new int[] {1, 2, 1, 700}) {
            harness.accept(new Facts.MenuOpened(1, GameText.of("Hunting Box"), 54));
            game.paint(bat(owned), BIRRIES);
            assertEquals(owned >= 2 ? 1L : 0L, harness.session().values().get(Attributes.READY).orElseThrow());
        }
    }

    @Test void theSavedBoxIsReadTheSameWithAndWithoutTheOneBefore() {
        var random = new Random(5);
        var book = new BoxBook();
        BoxBook before = null;
        for (int step = 0; step < 300; step++) {
            var shards = new ArrayList<BoxShard>();
            for (int i = 0; i < 30; i++) {
                if (random.nextInt(8) == 0) continue;
                String name = "Shard " + (char) ('A' + i % 26) + (i > 25 ? "a" : "");
                shards.add(new BoxShard(name, ShardIds.productId(name), random.nextInt(3), 4, OptionalInt.of(2),
                        Optional.of(ShardLevels.Rarity.RARE), false, false, 1, i));
            }
            book.merge(new BoxReading.Reading(1, 1 + random.nextInt(2), random.nextInt(6) == 0, shards, 0), step);
            String sent = "New " + step % 5;
            if (step % 3 == 0) book.sent(ShardIds.productId(sent), sent, 2, step);
            var labels = new HashMap<>(book.encode());
            if (step % 7 == 0) {
                labels.replaceAll((id, text) -> !id.equals("index") && random.nextInt(20) == 0 ? "damaged" : text);
            }
            if (step % 50 == 49) labels.replace("index", labels.get("index") + "1");
            var kept = BoxBook.decode(id -> Optional.ofNullable(labels.get(id)), before);
            var fresh = BoxBook.decode(id -> Optional.ofNullable(labels.get(id)));
            assertEquals(fresh.encode(), kept.encode());
            if (step % 7 != 0 && step % 50 != 49) assertEquals(labels, kept.encode());
            var amounts = new HashMap<String, Long>();
            fresh.totals(id -> OptionalDouble.empty(), new BoxBook.Rules(0, "", false, true, -1)).rows()
                    .forEach(row -> amounts.put(row.shard().id(), row.amount()));
            assertEquals(amounts, kept.amounts());
            before = kept;
        }
    }

    @Test void everyAttributeMarkIsItsOwn() {
        for (int level = -1; level <= 11; level++) {
            for (long owned : new long[] {-1, 5}) {
                var entry = new AttributeEntry("Agility", "Bat", "SHARD_BAT", Optional.empty(), 1, Optional.empty(),
                        level, 3, 9, Optional.empty(), true, 4);
                var expected = level < 0 ? Optional.<SlotDecoration>empty() : Optional.of(new SlotDecoration(
                        Optional.of("" + level), 0xFFFFFF, owned > 0 ? OptionalInt.of(0x6943CE92) : OptionalInt.empty()));
                assertEquals(expected, AttributeCard.mark(new AttributePlan.Row(entry, owned, 0, 1, 0)), "" + level);
            }
        }
    }
}
