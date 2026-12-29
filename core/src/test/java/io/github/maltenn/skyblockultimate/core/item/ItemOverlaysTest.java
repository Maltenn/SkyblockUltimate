package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.ItemBar;
import io.github.maltenn.skyblockultimate.api.item.PriceCard;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotBackground;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class ItemOverlaysTest {
    private final List<String> errors = new ArrayList<>();
    private final ClientThread thread = new ClientThread();

    ItemOverlaysTest() {
        thread.bindToCurrentThread();
    }

    @Test void menuFiltersFailOpenAndRespectSlotBoundsAndRemoval() {
        var tips = new TooltipRegistry(thread, (owner, during, e) -> errors.add(during));
        var menu = new io.github.maltenn.skyblockultimate.api.skyblock.Menu(
                "test", "Test", Optional.empty(), 54, List.of());
        tips.hideMenu(Id.of("bad"), (m, slot, path) -> { throw new AssertionError(); });
        var filter = tips.hideMenu(Id.of("good"), (m, slot, path) -> true);
        assertFalse(tips.hideMenuTooltip(menu, 54, "paper"));
        assertTrue(errors.isEmpty());
        assertTrue(tips.hideMenuTooltip(menu, 53, "paper"));
        filter.close();
        assertFalse(tips.hideMenuTooltip(menu, 53, "paper"));
        assertEquals(List.of("menu tooltip filter"), errors);
    }

    private static SkyblockItem item(String id) {
        return new SkyblockItem(id, Optional.empty(), id, List.of(), 1, Optional.empty(), "", false,
                Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(), Optional.empty(), Map.of());
    }

    @Test
    void playerTintsSkipFailuresAndFollowRegistrationOrderUntilClosed() {
        var overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner.toString()));
        var menu = new Menu("test", "Test", Optional.empty(), 54, List.of());
        var stack = item("X");
        var broken = overlays.addPlayerSlotTints(Id.of("broken"), (slot, i, m) -> { throw new AssertionError(); });
        var first = overlays.addPlayerSlotTints(Id.of("first"), (slot, i, m) ->
                slot == 35 && i == stack && m == menu ? OptionalInt.of(1) : OptionalInt.empty());
        var last = overlays.addPlayerSlotTints(Id.of("last"), (slot, i, m) -> OptionalInt.of(2));
        assertTrue(overlays.hasPlayerSlotTints() && !overlays.isEmpty());
        assertEquals(1, overlays.playerSlotTint(35, stack, menu).orElseThrow());
        assertEquals(List.of("broken"), errors);
        broken.close();
        assertEquals(2, overlays.playerSlotTint(0, stack, menu).orElseThrow());
        first.close();
        assertEquals(2, overlays.playerSlotTint(35, stack, menu).orElseThrow());
        last.close();
        assertTrue(overlays.playerSlotTint(35, stack, menu).isEmpty());
        assertTrue(!overlays.hasPlayerSlotTints() && overlays.isEmpty());
    }

    @Test
    void menuSlotsCacheBySlotAndGlintUntilMenuChanges() {
        var overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner.toString()));
        overlays.addMenuSlots(Id.of("broken"), (item, menu) -> { throw new AssertionError(); });
        var green = Optional.of(SlotDecoration.highlight(0x403adf86));
        var dim = Optional.of(SlotDecoration.highlight(0x90000000));
        var first = overlays.addMenuSlots(Id.of("first"), (item, menu) ->
                item.slot() == 10 && !item.glint() ? green : Optional.empty());
        overlays.addMenuSlots(Id.of("last"), (item, menu) -> dim);
        var apple = new MenuItem(10, "minecraft:apple", Optional.empty(), 1, "Apple", List.of());
        var other = new MenuItem(11, "minecraft:apple", Optional.empty(), 1, "Apple", List.of());
        var done = new MenuItem(10, "minecraft:apple", Optional.empty(), 1, "Apple", List.of(), true);
        var menu = new Menu("test", "Test", Optional.empty(), 45, List.of(apple, other));
        assertTrue(overlays.hasMenuSlotProviders() && !overlays.isEmpty());
        assertEquals(green, overlays.menuSlotDecoration(apple, menu));
        assertEquals(green, overlays.menuSlotDecoration(apple, menu));
        assertEquals(List.of("broken"), errors);
        assertEquals(dim, overlays.menuSlotDecoration(other, menu));
        assertEquals(dim, overlays.menuSlotDecoration(done, menu));
        var next = new Menu("test", "Next", Optional.empty(), 45, List.of(apple));
        assertEquals(green, overlays.menuSlotDecoration(apple, next));
        assertEquals(4, errors.size());
        first.close();
        assertEquals(dim, overlays.menuSlotDecoration(apple, next));
    }

    @Test
    void tooltipsInOrderAndAFailingProviderIsSkipped() {
        TooltipRegistry tooltips = new TooltipRegistry(thread, (owner, during, e) -> errors.add(owner + " " + during));
        tooltips.add(Id.of("a"), item -> List.of(new TooltipLine("one", 0)));
        tooltips.add(Id.of("b"), item -> {
            throw new IllegalStateException("boom");
        });
        Subscription c = tooltips.add(Id.of("c"), item -> IntStream.range(0, 50)
                .mapToObj(i -> new TooltipLine("line " + i, 0)).toList());
        List<TooltipLine> lines = tooltips.lines(item("X"));
        assertEquals("one", lines.get(0).text());
        assertEquals(1 + TooltipRegistry.MAX_LINES_PER_PROVIDER, lines.size());
        assertEquals(List.of("b tooltip for X"), errors);
        c.close();
        assertEquals(1, tooltips.lines(item("X")).size());
    }

    @Test
    void slotDecorationsAreCachedAndTheFirstProviderWins() {
        SlotOverlayRegistry overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(during));
        int[] calls = {0};
        overlays.add(Id.of("a"), (item, menu) -> {
            calls[0]++;
            return item.id().equals("A") ? Optional.of(SlotDecoration.text("5", 0xFFAA00)) : Optional.empty();
        });
        overlays.add(Id.of("b"), (item, menu) -> Optional.of(SlotDecoration.highlight(0x80FF0000)));
        assertEquals("5", overlays.decoration(item("A"), Optional.empty()).orElseThrow().text().orElseThrow());
        assertTrue(overlays.decoration(item("B"), Optional.empty()).orElseThrow().highlight().isPresent());
        for (int i = 0; i < 10; i++) {
            overlays.decoration(item("A"), Optional.empty());
        }
        assertEquals(2, calls[0]);
        for (int i = 0; i < SlotOverlayRegistry.CLEAR_EVERY_TICKS; i++) {
            overlays.tick();
        }
        overlays.decoration(item("A"), Optional.empty());
        assertEquals(3, calls[0]);
        assertTrue(errors.isEmpty());
    }

    @Test
    void backgroundsCacheByIdentityAndSurfaceAndRecoverFromFailure() {
        var overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner.toString()));
        var stack = item("A");
        var bad = overlays.addBackground(Id.of("bad"), (item, surface) -> {
            throw new IllegalStateException();
        });
        assertTrue(overlays.background(stack, SlotSurface.MENU).isEmpty());
        assertTrue(overlays.background(stack, SlotSurface.MENU).isEmpty());
        assertEquals(List.of("bad"), errors);
        var first = new SlotBackground(ColorRef.rgb(1), 100, SlotBackground.Shape.CIRCLE, false);
        var good = overlays.addBackground(Id.of("good"), (item, surface) -> Optional.of(first));
        var last = overlays.addBackground(Id.of("last"), (item, surface) -> {
            throw new AssertionError("first answer wins");
        });
        assertEquals(first, overlays.background(stack, SlotSurface.MENU).orElseThrow());
        assertEquals(first, overlays.background(stack, SlotSurface.MENU).orElseThrow());
        assertEquals(2, errors.size());
        overlays.background(stack, SlotSurface.HOTBAR);
        overlays.background(item("A"), SlotSurface.MENU);
        assertEquals(4, errors.size());
        for (int i = 0; i < 19; i++) {
            overlays.tick();
        }
        overlays.background(stack, SlotSurface.MENU);
        assertEquals(4, errors.size());
        overlays.tick();
        overlays.background(stack, SlotSurface.MENU);
        assertEquals(5, errors.size());
        last.close();
        bad.close();
        assertEquals(first, overlays.background(stack, SlotSurface.MENU).orElseThrow());
        good.close();
        assertTrue(overlays.background(stack, SlotSurface.MENU).isEmpty());
        assertTrue(!overlays.hasBackgroundProviders());
    }

    @Test
    void barsCachePerSnapshotAndRecoverFromFailureAndRemoval() {
        SlotOverlayRegistry overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner.toString()));
        SkyblockItem stack = item("A");
        assertTrue(overlays.bar(stack).isEmpty());
        Subscription bad = overlays.addBar(Id.of("bad"), ignored -> {
            throw new IllegalStateException();
        });
        assertTrue(overlays.bar(stack).isEmpty());
        assertTrue(overlays.bar(stack).isEmpty());
        assertEquals(List.of("bad"), errors);
        ItemBar first = new ItemBar(0.5f, 0xFFAA00);
        ItemBar second = new ItemBar(1, 0x00FF00);
        Subscription a = overlays.addBar(Id.of("a"), ignored -> Optional.of(first));
        Subscription b = overlays.addBar(Id.of("b"), ignored -> Optional.of(second));
        assertEquals(first, overlays.bar(stack).orElseThrow());
        assertEquals(first, overlays.bar(stack).orElseThrow());
        assertEquals(2, errors.size());
        a.close();
        assertEquals(second, overlays.bar(stack).orElseThrow());
        bad.close();
        b.close();
        assertTrue(!overlays.hasBarProviders());
        assertTrue(overlays.bar(stack).isEmpty());
    }

    @Test
    void movingBarIsAskedEveryFrameBeforeCachedBarsAndSurvivesFailure() {
        SlotOverlayRegistry overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner.toString()));
        SkyblockItem stack = item("A");
        ItemBar still = new ItemBar(1, 0x00FF00);
        overlays.addBar(Id.of("still"), ignored -> Optional.of(still));
        assertTrue(!overlays.hasMovingBars());
        assertTrue(overlays.movingBar(stack).isEmpty());
        Subscription bad = overlays.addMovingBar(Id.of("bad"), ignored -> {
            throw new IllegalStateException();
        });
        float[] fill = {0};
        Subscription moving = overlays.addMovingBar(Id.of("moving"), asked ->
                asked == stack ? Optional.of(new ItemBar(fill[0] += 0.25f, 0xFFAA00)) : Optional.empty());
        assertEquals(0.25f, overlays.bar(stack).orElseThrow().fill());
        assertEquals(0.5f, overlays.bar(stack).orElseThrow().fill());
        assertEquals(List.of("bad", "bad"), errors);
        assertEquals(still, overlays.bar(item("B")).orElseThrow());
        bad.close();
        moving.close();
        assertTrue(!overlays.hasMovingBars());
        assertEquals(still, overlays.bar(stack).orElseThrow());
    }

    @Test
    void theFirstCornerStaysWhenALaterMarkHasOneToo() {
        SlotOverlayRegistry overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(during));
        overlays.add(Id.of("first"), (item, menu) -> Optional.of(SlotDecoration.corner("A", 1)));
        overlays.add(Id.of("second"), (item, menu) -> Optional.of(SlotDecoration.corner("B", 2)));
        assertEquals(Optional.of(SlotDecoration.corner("A", 1)), overlays.decoration(item("X"), Optional.empty()));
        overlays.add(Id.of("third"), (item, menu) -> Optional.of(SlotDecoration.text("7", 3).withCorner("C", 4)));
        assertEquals(Optional.of(SlotDecoration.text("7", 3).withCorner("A", 1)),
                overlays.decoration(item("X"), Optional.empty()));
    }

    @Test
    void refreshingMarksAsksDecorationsAgain() {
        SlotOverlayRegistry overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(during));
        SkyblockItem stack = item("A");
        int[] asked = {0};
        overlays.add(Id.of("count"), (item, menu) -> Optional.of(SlotDecoration.text("" + ++asked[0], 0xFFFFFF)));
        overlays.decoration(stack, Optional.empty());
        assertEquals("1", overlays.decoration(stack, Optional.empty()).orElseThrow().text().orElseThrow());
        overlays.refreshMarks();
        assertEquals("2", overlays.decoration(stack, Optional.empty()).orElseThrow().text().orElseThrow());
    }

    @Test
    void brokenGuardCannotTrapASale() {
        ItemGuardRegistry guard = new ItemGuardRegistry(thread, (owner, during, e) -> errors.add(during),
                java.time.InstantSource.system());
        guard.add(Id.of("broken"), (item, action) -> {
            throw new IllegalStateException("broken");
        });
        var sell = io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action.SELL;
        assertTrue(guard.check(item("GEM"), sell).isEmpty());
        assertTrue(guard.checkAll(List.of(item("GEM"), item("DIRT")), sell).isEmpty());
        assertEquals(3, errors.size());
    }

    @Test
    void guardStopsOnceThenLetsTheSameActionThrough() {
        java.time.Instant[] now = {java.time.Instant.parse("2026-12-14T00:00:00Z")};
        ItemGuardRegistry guard = new ItemGuardRegistry(thread, (owner, during, e) -> errors.add(during), () -> now[0]);
        guard.add(Id.of("bad"), (item, action) -> {
            throw new IllegalStateException("boom");
        });
        guard.add(Id.of("a"), (item, action) -> item.id().equals("HYPERION") ? Optional.of("valuable") : Optional.empty());
        var action = io.github.maltenn.skyblockultimate.api.item.ItemGuard.Action.DROP;
        assertEquals(Optional.of("valuable"), guard.check(item("HYPERION"), action));
        now[0] = now[0].plusSeconds(1);
        assertEquals(Optional.empty(), guard.check(item("HYPERION"), action));
        assertEquals(Optional.empty(), guard.check(item("HYPERION"), action), "SkyBlock's own second press");
        now[0] = now[0].plusSeconds(10);
        assertEquals(Optional.of("valuable"), guard.check(item("HYPERION"), action));
        assertEquals(Optional.empty(), guard.check(item("DIRT"), action));
        assertTrue(errors.stream().allMatch(e -> e.startsWith("item guard")));
    }

    @Test
    void aCornerMarkJoinsAnotherFeaturesAnswerInEitherOrder() {
        var apple = new MenuItem(10, "minecraft:apple", Optional.empty(), 1, "Apple", List.of());
        var menu = new Menu("test", "Test", Optional.empty(), 45, List.of(apple));
        var label = Optional.of(SlotDecoration.text("5", 0xFFFFFF));
        var mark = Optional.of(SlotDecoration.corner("x", 0x55FF55));
        for (boolean markFirst : new boolean[] {true, false}) {
            var overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner.toString()));
            overlays.addMenuSlots(Id.of("a"), (item, m) -> markFirst ? mark : label);
            overlays.addMenuSlots(Id.of("b"), (item, m) -> markFirst ? label : mark);
            var both = overlays.menuSlotDecoration(apple, menu).orElseThrow();
            assertEquals(label.get().text(), both.text());
            assertEquals(mark.get().corner(), both.corner());
        }
    }

    @Test
    void providersMayComeAndGoWhileASlotIsAsked() {
        var overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner + ": " + e));
        var menu = Optional.of(new Menu("test", "Test", Optional.empty(), 45, List.of()));
        var later = new ArrayList<Subscription>();
        var first = new ArrayList<Subscription>();
        first.add(overlays.addIcons(Id.of("first"), (name, lore, m) -> {
            if (later.isEmpty()) later.add(overlays.addIcons(Id.of("later"), (n, l, open) ->
                    Optional.of(SlotDecoration.text("2", 0xFFFFFF))));
            first.getFirst().close();
            return Optional.empty();
        }));
        overlays.addIcons(Id.of("second"), (name, lore, m) -> name.equals("A")
                ? Optional.of(SlotDecoration.text("1", 0xFFFFFF)) : Optional.empty());
        assertEquals("1", overlays.iconDecoration("A", List.of(), menu).orElseThrow().text().orElseThrow());
        assertEquals("2", overlays.iconDecoration("B", List.of(), menu).orElseThrow().text().orElseThrow());
        later.getFirst().close();
        assertTrue(overlays.iconDecoration("B", List.of(), menu).isEmpty());
        assertEquals(List.of(), errors);
    }

    private static final Menu MENU = new Menu("test", "Test", Optional.empty(), 54, List.of());

    @Test
    void guidesSkipFailuresAndTheFirstFeatureHasTheSlot() {
        var overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner + " " + during));
        var first = Optional.of(new SlotOverlays.Guide("STICK", SlotDecoration.highlight(1)));
        var second = Optional.of(new SlotOverlays.Guide("COAL", SlotDecoration.highlight(2)));
        overlays.addGuides(Id.of("broken"), (slot, menu) -> { throw new AssertionError(); });
        var a = overlays.addGuides(Id.of("a"), (slot, menu) -> slot == 10 ? first : Optional.empty());
        var b = overlays.addGuides(Id.of("b"), (slot, menu) -> second);
        assertEquals(first, overlays.guide(10, MENU));
        assertEquals(second, overlays.guide(11, MENU));
        assertEquals(List.of("broken guide for slot 10", "broken guide for slot 11"), errors);
        a.close();
        a.close();
        assertEquals(second, overlays.guide(10, MENU));
        b.close();
        assertTrue(overlays.guide(10, MENU).isEmpty());
    }

    @Test
    void menuPicturesSkipFailuresAndTheFirstFeatureHasTheSlot() {
        var overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner + " " + during));
        var shown = new MenuItem(10, "minecraft:apple", Optional.empty(), 1, "Apple", List.of());
        var one = new MenuItem(10, "minecraft:coal", Optional.empty(), 1, "Coal", List.of());
        var two = new MenuItem(10, "minecraft:stick", Optional.empty(), 1, "Stick", List.of());
        assertFalse(overlays.hasMenuPictures());
        overlays.addMenuPictures(Id.of("nothing"), (item, menu) -> null);
        overlays.addMenuPictures(Id.of("broken"), (item, menu) -> { throw new IllegalStateException(); });
        var a = overlays.addMenuPictures(Id.of("a"), (item, menu) -> Optional.of(one));
        overlays.addMenuPictures(Id.of("b"), (item, menu) -> Optional.of(two));
        assertEquals(Optional.of(one), overlays.menuPicture(shown, MENU));
        assertEquals(List.of("broken menu picture for slot 10"), errors);
        a.close();
        a.close();
        assertEquals(Optional.of(two), overlays.menuPicture(shown, MENU));
    }

    @Test
    void iconsAreAskedOncePerMenuAndAgainWhenAFeatureLeaves() {
        var overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(owner + " " + during));
        var mark = Optional.of(SlotDecoration.highlight(1));
        var other = Optional.of(SlotDecoration.highlight(2));
        int[] calls = {0};
        overlays.addIcons(Id.of("broken"), (name, lore, menu) -> { throw new AssertionError(); });
        var a = overlays.addIcons(Id.of("a"), (name, lore, menu) -> {
            calls[0]++;
            return lore.isEmpty() ? Optional.empty() : mark;
        });
        overlays.addIcons(Id.of("b"), (name, lore, menu) -> other);
        var here = Optional.of(MENU);
        assertTrue(overlays.iconDecoration("Apple", List.of("x"), Optional.empty()).isEmpty(), "no menu is open");
        assertTrue(overlays.iconDecoration("", List.of("x"), here).isEmpty());
        for (int i = 0; i < 3; i++) assertEquals(mark, overlays.iconDecoration("Apple", List.of("x"), here));
        assertEquals(other, overlays.iconDecoration("Apple", List.of(), here), "the lore belongs to the question");
        assertEquals(2, calls[0]);
        assertEquals(2, errors.size());
        overlays.iconDecoration("Apple", List.of("x"),
                Optional.of(new Menu("next", "Next", Optional.empty(), 54, List.of())));
        assertEquals(3, calls[0]);
        a.close();
        assertEquals(other, overlays.iconDecoration("Apple", List.of("x"), here));
    }

    @Test
    void rememberedSlotsStayFewAndRight() {
        var overlays = new SlotOverlayRegistry(thread, (owner, during, e) -> errors.add(during));
        int[] calls = {0};
        overlays.addFirst(Id.of("a"), (item, menu) -> {
            calls[0]++;
            return Optional.of(SlotDecoration.text(item.id().substring(1), 1));
        });
        int many = SlotOverlayRegistry.CACHE_SIZE + 10;
        for (int round = 0; round < 2; round++) {
            for (int i = 0; i < many; i++) {
                assertEquals("" + i, overlays.decoration(item("I" + i), Optional.empty()).orElseThrow().text().orElseThrow());
            }
        }
        assertEquals(2 * many, calls[0], "the oldest are forgotten, so a full round asks again");
    }

    @Test
    void anEstimateIsThePriceCardAndABrokenOneIsSkipped() {
        var tips = new TooltipRegistry(thread, (owner, during, e) -> errors.add(owner + " " + during));
        var plain = new PriceCard("Price", 5, "", false, List.of(), List.of(), List.of());
        var estimate = new PriceCard("Value", 9, "", true, List.of(), List.of(), List.of());
        assertTrue(tips.priceCard(item("X")).isEmpty());
        tips.addPrice(Id.of("broken"), item -> { throw new IllegalStateException(); });
        tips.addPrice(Id.of("plain"), item -> Optional.of(plain));
        tips.addPrice(Id.of("later"), item -> Optional.of(new PriceCard("Other", 1, "", false, List.of(), List.of(), List.of())));
        assertEquals(Optional.of(plain), tips.priceCard(item("X")));
        var best = tips.addPrice(Id.of("estimate"), item -> Optional.of(estimate));
        assertEquals(Optional.of(estimate), tips.priceCard(item("X")));
        best.close();
        assertEquals(Optional.of(plain), tips.priceCard(item("X")));
        assertEquals(List.of("broken price for X", "broken price for X", "broken price for X"), errors);
    }

    @Test
    void hiddenEnchantmentsAddUpAndTheAnswerIsAskedAgainAfterAChange() {
        var tips = new TooltipRegistry(thread, (owner, during, e) -> errors.add(owner + " " + during));
        var sharpness = new Tooltips.VanillaEnchant("Sharpness", 5, false);
        var smite = new Tooltips.VanillaEnchant("Smite", 5, false);
        assertEquals(0, tips.enchantRevision());
        var a = tips.filterEnchantments(Id.of("a"), (lore, vanilla) -> Set.of(sharpness));
        tips.filterEnchantments(Id.of("broken"), (lore, vanilla) -> { throw new AssertionError(); });
        tips.filterEnchantments(Id.of("b"), (lore, vanilla) -> Set.of(smite));
        long before = tips.enchantRevision();
        assertEquals(Set.of(sharpness, smite), tips.hiddenEnchantments(List.of(), List.of(sharpness, smite)));
        a.close();
        long after = tips.enchantRevision();
        assertNotEquals(before, after);
        a.close();
        assertEquals(after, tips.enchantRevision(), "nothing changed");
        assertEquals(Set.of(smite), tips.hiddenEnchantments(List.of(), List.of(sharpness, smite)));
        assertEquals(List.of("broken vanilla enchantments"), errors, "told once, not every frame");
    }
}
