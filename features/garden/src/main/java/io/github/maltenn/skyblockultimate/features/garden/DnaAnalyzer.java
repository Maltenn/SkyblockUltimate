package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.*;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.setting.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.value.*;
import java.util.*;

@RegisterFeature(id = "garden.dna_analyzer")
public final class DnaAnalyzer implements Feature, ItemGuard.Guard {
    public static final Setting<Boolean> MARKS = Setting.toggle("garden.dna_analyzer.marks", true);
    public static final Setting<Boolean> NUMBERS = Setting.toggle("garden.dna_analyzer.numbers", true);
    public static final Setting<Boolean> PANEL = Setting.toggle("garden.dna_analyzer.panel", true);
    public static final Setting<Boolean> GUARD_CLOSE = Setting.toggle("garden.dna_analyzer.guard_close", true);
    public static final Setting<Boolean> HIDE_TOOLTIPS = Setting.toggle("garden.dna_analyzer.hide_tooltips", true);
    public static final Setting<String> ENDS = Setting.choice("garden.dna_analyzer.ends", "auto", "auto", "fixed", "free");
    public static final ValueKey<Long> LEFT = ValueKey.of("garden.dna_swaps_left", Long.class);
    public static final Id SOLVED = Id.of("garden.dna_solved");

    private final List<Subscription> active = new ArrayList<>();
    private DnaSolver solver;
    private FeatureContext context;
    private Settings settings;
    private ValuePublisher<Long> left;
    private Menu current;
    private Subscription guard;
    private int initial;
    private boolean fired;

    @Override
    public void activate(FeatureContext ctx) {
        context = ctx;
        settings = ctx.service(Settings.class);
        left = ctx.own(ctx.service(Values.class).publish(LEFT));
        ctx.own((Subscription) this::reset);
        settings.get(HIDE_TOOLTIPS);
        // The strands only say "DNA", right over the ones to compare.
        ctx.own(ctx.service(Tooltips.class).hideMenu(ctx.featureId(), (menu, slot, item) ->
                solver != null && menu.equals(current) && slot >= 9 && slot < 45 && settings.get(HIDE_TOOLTIPS)));
        for (var option : List.of(MARKS, NUMBERS, PANEL, GUARD_CLOSE)) {
            ctx.own(settings.onChange(option, ignored -> refresh(current, false)));
        }
        ctx.own(settings.onChange(ENDS, ignored -> refresh(current, false)));
        ctx.on(MenuChanged.class, event -> refresh(event.menu().orElse(null), event.opened()));
        refresh(ctx.service(SkyblockState.class).menu().orElse(null), true);
    }

    private void guard(boolean enabled) {
        // Re-registering clears the registry's pending confirmation, even on identical updates.
        if (enabled && guard == null) guard = context.service(ItemGuard.class).add(context.featureId(), this);
        if (!enabled && guard != null) {
            guard.close();
            guard = null;
        }
    }

    private void reset() {
        guard(false);
        active.forEach(Subscription::close);
        active.clear();
        left.clear();
        current = null;
        solver = null;
        fired = false;
        initial = -1;
    }

    private void refresh(Menu menu, boolean opened) {
        if (opened || menu == null) {
            if (solver != null) reset();
            if (menu == null) return;
        }
        var board = DnaRead.read(menu);
        if (solver == null && board.isEmpty()) return;
        if (solver == null) {
            solver = new DnaSolver();
            initial = -1;
        }
        active.forEach(Subscription::close);
        active.clear();
        current = menu;
        var plan = board.flatMap(b -> solver.solve(b, settings.get(ENDS))).orElse(null);
        if (plan == null) {
            guard(false);
            left.clear();
            return;
        }
        int count = plan.swapsLeft();
        if (initial < 0) initial = count;
        left.set((long) count);
        guard(count > 0 && settings.get(GUARD_CLOSE));
        var owner = context.featureId();
        if (settings.get(PANEL)) {
            var card = DnaCard.panel(count);
            active.add(context.service(MenuPanels.class).add(owner, ignored -> card));
        }
        if (count == 0) {
            if (initial > 0 && !fired) {
                fired = true;
                context.service(Triggers.class).fire(SOLVED, Map.of("swaps", (long) initial));
            }
            return;
        }
        if (settings.get(MARKS)) {
            var marks = DnaMarks.marks(plan, settings.get(NUMBERS));
            active.add(context.service(SlotOverlays.class).addMenuSlots(owner, (item, source) ->
                    source == menu ? Optional.ofNullable(marks.get(item.slot())) : Optional.empty()));
        }
    }

    @Override
    public Optional<String> reason(SkyblockItem item, ItemGuard.Action action) {
        return reason(item, action, ItemGuard.NO_SLOT);
    }

    @Override
    public Optional<String> reason(SkyblockItem item, ItemGuard.Action action, int slot) {
        if (slot != 49 && slot != ItemGuard.NO_SLOT) return Optional.empty();
        if (action != ItemGuard.Action.MENU || !ItemGuard.MENU_ICON_ID.equals(item.id())
                || !item.name().equals("Close")) return Optional.empty();
        // ItemGuardHook currently passes NO_SLOT for menu buttons. Only infer a unique icon.
        if (slot == ItemGuard.NO_SLOT) {
            boolean found = false;
            for (var icon : current.items()) {
                if (icon.skyblockId().isPresent() || !icon.name().equals("Close")) continue;
                if (icon.slot() != 49) return Optional.empty();
                found = true;
            }
            if (!found) return Optional.empty();
        }
        return Optional.of("Close the DNA Analyzer? Click again to close");
    }
}
