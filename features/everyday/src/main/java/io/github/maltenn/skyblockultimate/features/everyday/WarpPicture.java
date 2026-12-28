package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.command.FeatureKeyPressed;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.command.WarpScreen;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.skyblock.WarpAccess;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * SAFE under architecture 10.2. The islands as a picture with their warps as buttons. Only a deliberate press
 * sends one logged {@code /warp}; the platform does that. Shows no other player;
 * the player's own dot is on the island they are on.
 */
@RegisterFeature(id = "everyday.warp_screen")
public final class WarpPicture implements Feature, ModCommands.Command, MenuButtons.Provider {
    private static final String ROOT = "everyday.warp_screen.";
    public static final Setting<Boolean> MENU_BUTTON = Setting.toggle(ROOT + "menu_button", false);
    /** The first word of each warp the player keeps, with spaces between them. */
    public static final Setting<String> FAVORITES = Setting.text(ROOT + "favorites", "");
    static final Id USED = Id.of("everyday.warp_screen_used");
    private static final int RECENT = 4;
    private static final Kept<List<String>> LAST = new Kept<>(ArrayList::new);
    private static final MenuButtons.MenuButton BUTTON = new MenuButtons.MenuButton("warp_screen", "Warps",
            "minecraft:filled_map", "sbu warps", MenuButtons.State.NORMAL, false);

    private Settings settings;
    private Values values;
    private WarpScreen screen;
    private PlayerPosition position;
    private Triggers triggers;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        screen = context.service(WarpScreen.class);
        position = context.service(PlayerPosition.class);
        triggers = context.service(Triggers.class);
        settings.get(MENU_BUTTON);
        settings.get(FAVORITES);
        LAST.open(context);
        context.own(context.service(ModCommands.class).add(context.featureId(), "warps", this));
        context.on(FeatureKeyPressed.class, key -> {
            if (key.feature().equals(context.featureId())) open("");
        });
        var buttons = context.service(MenuButtons.class);
        context.own(buttons.add(context.featureId(), this));
        context.own(settings.onChange(MENU_BUTTON, _ -> buttons.invalidate()));
    }

    @Override
    public String run(String input) {
        open(input);
        return "";
    }

    @Override
    public List<String> suggest(String typed) {
        return islands().stream().flatMap(island -> island.warps().stream()).map(warp -> warp.words().getFirst()).toList();
    }

    private void open(String search) {
        screen.open(new Picture(islands(), search));
    }

    @Override
    public List<MenuButtons.MenuButton> buttons(Optional<Menu> menu) {
        return settings.get(MENU_BUTTON) && menu.map(Menu::title).filter("Fast Travel"::equals).isPresent()
                ? List.of(BUTTON) : List.of();
    }

    private Optional<WarpAccess> access() {
        return values.get(SkyblockValues.WARP_ACCESS).filter(access -> !access.warps().isEmpty());
    }

    private List<WarpScreen.Island> islands() {
        var access = access();
        var result = new ArrayList<WarpScreen.Island>();
        for (var island : WarpBook.islands()) {
            var warps = new ArrayList<WarpScreen.Warp>();
            for (var warp : island.warps()) {
                var open = warp.words().stream().flatMap(word -> access.flatMap(a -> a.unlocked(word)).stream()).findFirst();
                // These exist on Bingo profiles alone: elsewhere they would only be in the way.
                if (warp.bingo() && !open.orElse(false)) continue;
                warps.add(new WarpScreen.Warp(warp.words().getFirst(), warp.words(), warp.label(), warp.name(), warp.icon(),
                        open, note(warp, open)));
            }
            result.add(new WarpScreen.Island(island.id(), island.row(), island.name(), island.brief(), warps));
        }
        return List.copyOf(result);
    }

    /** What opens a locked warp; for one nobody saw yet only what holds for every player. */
    private static String note(WarpBook.Warp warp, Optional<Boolean> open) {
        if (open.orElse(false)) return "";
        var scroll = WarpScrolls.rows().get(warp.words().getFirst());
        if (open.isEmpty() || scroll == null) return warp.note();
        var parts = new ArrayList<String>();
        parts.add(scroll.source());
        if (!scroll.needs().isEmpty()) parts.add(scroll.needs());
        if (!scroll.portal().isEmpty()) parts.add("or a portal at " + scroll.portal());
        return String.join(" · ", parts);
    }

    private List<String> favorites() {
        return List.of(settings.get(FAVORITES).strip().split("[\\s,]+")).stream().filter(word -> !word.isEmpty()).toList();
    }

    private final class Picture implements WarpScreen.Model {
        private final List<WarpScreen.Island> islands;
        private final String search;
        private final String here = values.get(SkyblockValues.ISLAND).map(Islands::id).orElse("");
        private final double facing = position.look().map(look -> (double) Math.floorMod(Math.round(look.yaw() + 180), 360)).orElse(-1.0);

        Picture(List<WarpScreen.Island> islands, String search) {
            this.islands = islands;
            this.search = search;
        }

        @Override
        public List<WarpScreen.Island> islands() {
            return islands;
        }

        @Override
        public boolean accessKnown() {
            return access().isPresent();
        }

        @Override
        public List<String> favorites() {
            return WarpPicture.this.favorites();
        }

        @Override
        public void favorite(String word, boolean on) {
            var words = new LinkedHashSet<>(WarpPicture.this.favorites());
            if (on) {
                words.add(word);
            } else {
                // The player may have typed another name of the same place into the setting.
                words.removeAll(WarpBook.words(word));
            }
            settings.set(FAVORITES, String.join(" ", words));
        }

        @Override
        public List<String> recent() {
            return List.copyOf(LAST.of(values));
        }

        @Override
        public String here() {
            // Another player's island or Garden is not the one this warp goes to.
            return values.get(SkyblockValues.GUEST).orElse(false) ? "" : here;
        }

        @Override
        public double facing() {
            return facing;
        }

        @Override
        public String search() {
            return search;
        }

        @Override
        public void sent(String word) {
            var last = LAST.of(values);
            last.remove(word);
            last.addFirst(word);
            if (last.size() > RECENT) last.removeLast();
            triggers.fire(USED, Map.of("warp", word));
        }
    }
}
