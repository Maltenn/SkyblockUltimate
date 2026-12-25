package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.track.*;
import io.github.maltenn.skyblockultimate.api.ui.*;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.time.InstantSource;
import java.util.*;

/**
 * Zorro's Cape gives a chance for an extra medal, decided when a contest reward is claimed. Says so in Your Contests
 * while a medal waits and the cape is not worn, but only to a player who has the cape, and only when what is on the
 * cloak slot is known. The first click on a claim asks, the second goes through and answers for the whole visit.
 */
@RegisterFeature(id = "garden.contest_cape")
public final class ContestCape implements Feature, ItemGuard.Guard {
    private static final String PREFIX = "garden.contest_cape.";
    public static final Setting<Boolean> STOP = Setting.toggle(PREFIX + "stop", true);

    static final String CAPE = "ZORROS_CAPE";
    private static final String NAME = "Zorro's Cape";
    /** What items.equipment last saw on the cloak slot, from the menu or from chat. Absent while it is not known. */
    private static final ValueKey<String> CLOAK = ValueKey.of("items.equipment_cloak", String.class);
    private static final int AMBER = 0xFFB547;
    /** Not seen for this many days: it may be sold. */
    private static final int FORGET = 90;

    private FeatureContext ctx;
    private Values values;
    private Settings settings;
    private Tracker tracker;
    private InstantSource clock;
    private boolean owned, carried, answered;
    private String profile;
    private Menu open;
    private Set<Integer> waiting = Set.of();
    private Subscription guard, marks;

    @Override public void activate(FeatureContext context) {
        ctx = context;
        values = ctx.service(Values.class);
        settings = ctx.service(Settings.class);
        tracker = ctx.service(Trackers.class).tracker(ctx.featureId());
        clock = ctx.service(InstantSource.class);
        open = null;
        waiting = Set.of();
        guard = null;
        owned = carried = answered = false;
        profile = null;
        marks = null;
        ctx.own(() -> {
            guard(false);
            marks(false);
        });
        Element card = Ui.card(Ui.header("Wear Zorro's Cape first"), List.of(Ui.hint("It can add a medal to each claim")));
        ctx.own(ctx.service(MenuPanels.class).add(ctx.featureId(), contents -> missing()
                && contents.menu().filter(m -> m.title().equals(open.title())).isPresent() ? card : Element.EMPTY));
        settings.get(STOP);
        ctx.own(settings.onChange(STOP, ignored -> update()));
        ctx.own(values.observe(SkyblockValues.PROFILE_ID, ignored -> load()));
        ctx.own(values.observe(CLOAK, ignored -> {
            if (worn()) own();
            update();
        }));
        ctx.own(values.observe(StorageStock.STOCK, ignored -> {
            if (stored()) own();
            update();
        }));
        ctx.on(InventorySnapshot.class, next -> {
            carried = next.slots().values().stream().anyMatch(i -> i.id().equals(CAPE));
            if (carried) own();
            update();
        });
        ctx.on(MenuChanged.class, event -> menu(event.menu().orElse(null)));
        load();
        menu(ctx.service(SkyblockState.class).menu().orElse(null));
    }

    private void load() {
        owned = values.get(SkyblockValues.PROFILE_ID).isPresent() && tracker.label("seen").map(ContestCape::day)
                .filter(day -> today() - day <= FORGET).isPresent();
        // What was last seen belongs to the profile before, until it is read again.
        String next = values.get(SkyblockValues.PROFILE_ID).orElse(null);
        boolean switched = profile != null && next != null && !next.equals(profile);
        if (next != null) profile = next;
        if (switched) carried = false;
        else if (worn() || carried || stored()) own();
        update();
    }

    private boolean stored() {
        return values.get(StorageStock.STOCK).filter(stock -> stock.pages().stream()
                .filter(p -> clock.millis() - p.readMillis() < FORGET * 86_400_000L).flatMap(p -> p.entries().stream())
                .anyMatch(e -> e.priceKey().equals(CAPE))).isPresent();
    }

    private void own() {
        owned = true;
        if (values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        String day = Long.toString(today());
        if (tracker.label("seen").filter(day::equals).isEmpty()) tracker.setLabel("seen", day);
    }

    private long today() { return Math.floorDiv(clock.instant().getEpochSecond(), 86400); }

    private static Long day(String label) {
        try {
            return Long.valueOf(label);
        } catch (NumberFormatException damaged) {
            return Long.MIN_VALUE / 2;
        }
    }

    private boolean worn() {
        return values.get(CLOAK).filter(name -> name.contains(NAME)).isPresent();
    }

    /** True while a medal waits on this page and the cape is known to be somewhere else. */
    private boolean missing() {
        return open != null && !waiting.isEmpty() && owned && !worn() && (carried || values.get(CLOAK).isPresent());
    }

    private void menu(Menu menu) {
        if (menu == null || ContestRead.page(menu.title()).isEmpty()) {
            open = null;
            answered = false;
            waiting = Set.of();
            update();
            return;
        }
        if (menu.equals(open)) return;
        open = menu;
        var slots = new HashSet<Integer>();
        int bulk = -1;
        for (var item : menu.items()) {
            if (ContestRewardPatterns.BULK.compiled().matcher(item.name()).matches()) bulk = item.slot();
            // Without a bracket there is no medal to add to.
            else if (ContestRead.read(item).filter(e -> e.claimable() && e.bracket().isPresent()).isPresent()) slots.add(item.slot());
        }
        if (bulk >= 0 && !slots.isEmpty()) slots.add(bulk);
        waiting = Set.copyOf(slots);
        update();
    }

    private void update() {
        boolean missing = missing();
        guard(missing && settings.get(STOP));
        marks(missing);
    }

    /** Marks are asked for once per page, so they come and go with the cape. */
    private void marks(boolean wanted) {
        if (wanted && marks == null) {
            marks = ctx.service(SlotOverlays.class).addMenuSlots(ctx.featureId(), (item, menu) -> open != null
                    && waiting.contains(item.slot()) && menu.title().equals(open.title())
                    ? Optional.of(SlotDecoration.corner("!", AMBER)) : Optional.empty());
        }
        if (!wanted && marks != null) {
            marks.close();
            marks = null;
        }
    }

    // Adding a guard again would forget the click that waits for its confirmation.
    private void guard(boolean wanted) {
        if (wanted && guard == null) guard = ctx.service(ItemGuard.class).add(ctx.featureId(), this);
        if (!wanted && guard != null) {
            guard.close();
            guard = null;
        }
    }

    @Override public Optional<String> reason(SkyblockItem item, ItemGuard.Action action) {
        if (action != ItemGuard.Action.MENU || answered || !missing()) return Optional.empty();
        // The guard is not told the slot of a menu button, so find it by what it says.
        return open.items().stream().anyMatch(i -> waiting.contains(i.slot()) && i.name().equals(item.name()))
                ? Optional.of("Zorro's Cape is not on. Click again to claim without it") : Optional.empty();
    }

    @Override public Runnable blocked(List<SkyblockItem> items, ItemGuard.Action action) {
        return () -> answered = true;
    }
}
