package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.command.WarpScreen;
import io.github.maltenn.skyblockultimate.api.module.ModuleDescriptor;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.ui.Rect;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.FixedWidthMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.Themes;
import io.github.maltenn.skyblockultimate.core.ui.anim.AnimationClock;
import io.github.maltenn.skyblockultimate.core.ui.input.Clipboard;
import io.github.maltenn.skyblockultimate.core.ui.page.WarpPage;
import io.github.maltenn.skyblockultimate.core.ui.widget.Component;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiContext;
import io.github.maltenn.skyblockultimate.core.ui.widget.UiRoot;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import io.github.maltenn.skyblockultimate.domain.fact.GameText;
import io.github.maltenn.skyblockultimate.domain.fact.SlotItem;
import io.github.maltenn.skyblockultimate.testkit.ReplayHarness;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WarpPictureTest {
    @TempDir Path folder;
    private ReplayHarness game;
    private final List<WarpScreen.Model> opened = new ArrayList<>();

    @BeforeEach
    void start() {
        game = ReplayHarness.withServices(folder, Instant::now, new GeneratedModule().modules().toArray(ModuleDescriptor[]::new));
        game.services().installWarpScreen(model -> opened.add(model));
        game.accept(new Facts.Location("mini1", "SKYBLOCK", null, "hub", null));
        profile(1);
    }

    @AfterEach
    void healthy() {
        assertTrue(game.errors().isEmpty(), game.errors().toString());
    }

    private void profile(int id) {
        game.accept(new Facts.Chat(GameText.of("You are playing on profile: Apple"), false));
        game.accept(new Facts.Chat(GameText.of("Profile ID: 00000000-0000-0000-0000-00000000000" + id), false));
    }

    private WarpScreen.Model open(String words) {
        opened.clear();
        assertEquals("", game.services().modCommands().run(("warps " + words).strip()).text());
        assertEquals(1, opened.size());
        return opened.getFirst();
    }

    private static WarpScreen.Warp warp(WarpScreen.Model model, String word) {
        return model.islands().stream().flatMap(i -> i.warps().stream()).filter(w -> w.words().contains(word)).findFirst().orElse(null);
    }

    private void travel() {
        game.accept(new Facts.MenuOpened(1, GameText.of("Fast Travel"), 54));
        game.accept(new Facts.MenuContents(1, List.of(slot(10, "/warp hub", "Click to warp!"),
                slot(11, "/warp crypts", "Warp not unlocked!"), slot(12, "/warp spider", "Warp not unlocked!"),
                slot(13, "/warp wasteland", "Click to warp!"), slot(14, "/warp castle", "Click to warp!"))));
        game.ticks(2);
    }

    private static SlotItem slot(int index, String warp, String state) {
        return new SlotItem(index, "minecraft:player_head", null, 1, GameText.of("Place"),
                List.of(GameText.of(warp), GameText.of(state)));
    }

    @Test
    void theCommandAndTheKeyOpenIt() {
        assertEquals("castle", open("castle").search());
        opened.clear();
        game.kernel().events().post(new FeatureKeyPressed(Id.of("world.guides")));
        assertEquals(List.of(), opened);
        game.kernel().events().post(new FeatureKeyPressed(Id.of("everyday.warp_screen")));
        assertEquals(1, opened.size());
        assertEquals("", opened.getFirst().search());
        assertTrue(game.services().modCommands().suggest("warps cry").stream().anyMatch(s -> s.contains("crypt")));
    }

    @Test
    void knowsWhatIsLockedOnlyFromFastTravel() {
        var before = open("");
        assertFalse(before.accessKnown());
        assertEquals(Optional.empty(), warp(before, "crypt").unlocked());
        assertEquals("", warp(before, "crypt").note(), "nobody said it is locked");
        assertNull(warp(before, "wasteland"), "a Bingo warp");
        travel();
        var after = open("");
        assertTrue(after.accessKnown());
        assertTrue(warp(after, "crypt").locked(), "the menu may write another of its names");
        assertEquals("recipe at Zombie Slayer 4 · MVP+", warp(after, "crypt").note());
        assertEquals("recipe at Gravel 8 · or a portal at Gravel 3", warp(after, "spider").note());
        assertFalse(warp(after, "castle").locked());
        assertEquals("", warp(after, "castle").note());
        assertEquals(Optional.empty(), warp(after, "forge").unlocked());
        assertNotNull(warp(after, "wasteland"), "open here, so it is a Bingo profile");
    }

    @Test
    void remembersWhatWasUsedAcrossAWarp() {
        var used = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(WarpPicture.USED, used::add);
        var model = open("");
        for (String word : List.of("hub", "crypt", "forge", "hub", "end", "desert")) model.sent(word);
        assertEquals(List.of("desert", "end", "hub", "forge"), model.recent());
        assertEquals(Map.of("warp", "desert"), used.getLast());
        game.warp("mini2", "hub", "Apple", "00000000-0000-0000-0000-000000000001");
        assertEquals(List.of("desert", "end", "hub", "forge"), open("").recent());
        profile(2);
        assertEquals(List.of(), open("").recent(), "another profile");
    }

    @Test
    void favoritesAreKeptAsWords() {
        var model = open("");
        model.favorite("crypt", true);
        model.favorite("hub", true);
        assertEquals("crypt hub", game.kernel().settings().get(WarpPicture.FAVORITES));
        game.kernel().settings().set(WarpPicture.FAVORITES, " crypts, hub ");
        assertEquals(List.of("crypts", "hub"), model.favorites());
        model.favorite("crypt", false);
        assertEquals(List.of("hub"), model.favorites(), "typed by another of its names");
    }

    @Test
    void theButtonBesideFastTravelIsOff() {
        var registry = game.services().menuButtons();
        var menu = Optional.of(new Menu("fast_travel", "Fast Travel", Optional.empty(), 54, List.of()));
        assertTrue(registry.buttons(menu).stream().noneMatch(b -> b.command().equals("sbu warps")));
        game.kernel().settings().set(WarpPicture.MENU_BUTTON, true);
        assertEquals(1, registry.buttons(menu).stream().filter(b -> b.command().equals("sbu warps")).count());
        var other = Optional.of(new Menu("skyblock_menu", "SkyBlock Menu", Optional.empty(), 54, List.of()));
        assertTrue(registry.buttons(other).stream().noneMatch(b -> b.command().equals("sbu warps")));
        assertTrue(registry.buttons(Optional.empty()).stream().noneMatch(b -> b.command().equals("sbu warps")));
    }

    /** All the real islands, at every size and in every look: each button whole on the screen and none over another. */
    @Test
    void everythingFitsAtEverySize() {
        game.kernel().settings().set(WarpPicture.FAVORITES, "hub garden crypt end forge");
        travel();
        var model = open("");
        for (var theme : List.of(Themes.blocky(Themes.MODERN), Themes.blocky(Themes.VANILLA), Themes.blocky(Themes.LITE))) {
            for (float letter : new float[] {4.6f, 5, 6}) {
                for (int[] size : new int[][] {{320, 240}, {427, 240}, {480, 270}, {640, 360}, {960, 540}, {1920, 1080}}) {
                    var clock = new AnimationClock();
                    clock.setReducedMotion(true);
                    var page = new WarpPage(model, (_, _) -> true);
                    var root = new UiRoot(page, new UiContext(new FixedWidthMeasurer(letter, 9), theme, clock, new Clipboard.Memory()));
                    root.resize(new Rect(0, 0, size[0], size[1]));
                    root.render(new DrawList());
                    fits(page.children(), size, " with letters of " + letter + " at " + size[0] + "x" + size[1]);
                }
            }
        }
    }

    private static void fits(List<Component> all, int[] size, String at) {
        for (int i = 0; i < all.size(); i++) {
            Rect a = all.get(i).bounds();
            String name = all.get(i).label();
            assertTrue(a.x() >= 8 && a.y() >= 6 && a.right() <= size[0] - 8 && a.bottom() <= size[1] - 6, name + " " + a + at);
            for (int j = i + 1; j < all.size(); j++) {
                Rect b = all.get(j).bounds();
                assertFalse(a.x() < b.right() && b.x() < a.right() && a.y() < b.bottom() && b.y() < a.bottom(),
                        name + " " + a + " over " + all.get(j).label() + " " + b + at);
            }
        }
    }
}
