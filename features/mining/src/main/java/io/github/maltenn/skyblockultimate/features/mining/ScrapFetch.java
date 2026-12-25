package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * One button beside the Fossil Excavator while no excavation runs and hardly any Suspicious Scrap is carried: take some
 * from the sacks, or open its Bazaar page when they are empty. The platform sends the command, on the player's click.
 */
@RegisterFeature(id = "mining.scrap_fetch", islands = {MiningTab.DWARVEN_MINES})
public final class ScrapFetch implements Feature {
    private static final String ID = "mining.scrap_fetch";
    static final String SCRAP = "SUSPICIOUS_SCRAP", FETCH = "scrap_fetch", BUY = "scrap_buy";
    /** The inventory needs a moment to show what a click brought. A second click then would take it twice. */
    private static final long WAIT = 5_000;

    public static final Setting<Long> AMOUNT = Setting.wholeNumber(ID + ".amount", 64, 1, 2048);
    public static final Setting<Long> BELOW = Setting.wholeNumber(ID + ".below", 3, 1, 2048);

    private Settings settings;
    private Values values;
    private InstantSource clock;
    private InventoryQuery inventory;
    private long waitUntil, before;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        clock = context.service(InstantSource.class);
        settings.get(AMOUNT);
        settings.get(BELOW);
        inventory = context.service(InventoryQuery.class);
        var buttons = context.service(MenuButtons.class);
        context.own(values.observe(SackStock.STOCK, ignored -> buttons.invalidate()));
        context.own(buttons.onUsed(context.featureId(), button -> {
            if (!button.id().equals(FETCH)) return;
            waitUntil = clock.millis() + WAIT;
            before = carried().orElse(0);
            buttons.invalidate();
        }));
        context.own(buttons.add(context.featureId(), new MenuButtons.Provider() {
            @Override public List<MenuButton> buttons(Optional<Menu> menu) {
                return menu.filter(ScrapFetch::ready).flatMap(ignored -> button()).stream().toList();
            }
            @Override public String layout() { return "side"; }
        }));
    }

    /** The excavator before a dig: only then does it take a scrap. */
    private static boolean ready(Menu menu) {
        if (!new LineMatcher(FossilPatterns.MENU).matches(menu.title().strip())) return false;
        var start = new LineMatcher(FossilPatterns.START);
        return menu.items().stream().anyMatch(item -> start.matches(item.name().strip()));
    }

    /** Asked while the menu is open: inventory events rest until it closes. Empty while the inventory is not there yet. */
    private OptionalLong carried() {
        long[] count = {0};
        boolean[] seen = {false};
        inventory.contains(item -> {
            seen[0] = true;
            if (item.id().equals(SCRAP)) count[0] += item.count();
            return false;
        });
        return seen[0] ? OptionalLong.of(count[0]) : OptionalLong.empty();
    }

    private Optional<MenuButton> button() {
        long amount = settings.get(AMOUNT);
        var held = carried();
        if (held.isEmpty()) return Optional.empty();
        long carried = held.getAsLong();
        if (carried > before) waitUntil = 0;
        if (carried >= Math.min(amount, settings.get(BELOW)) || clock.millis() < waitUntil) return Optional.empty();
        var stock = values.get(SackStock.STOCK).flatMap(sacks -> sacks.forItem(SCRAP));
        // Sacks nobody has looked into yet are not empty.
        if (stock.isEmpty()) return Optional.empty();
        long stored = stock.get().amount();
        if (stored > 0) {
            long take = Math.min(stored, amount - carried);
            return Optional.of(new MenuButton(FETCH, "Get " + take + " of " + MiningTab.compact(stored), SCRAP,
                    "gfs " + SCRAP + " " + take, MenuButtons.State.NORMAL, false));
        }
        // Ironman, Stranded and Bingo cannot trade.
        if (!stock.get().exact() || values.get(SkyblockValues.PROFILE_MODE).isPresent()) return Optional.empty();
        return Optional.of(new MenuButton(BUY, "Buy scrap", SCRAP, "bz Suspicious Scrap",
                MenuButtons.State.NORMAL, false));
    }
}
