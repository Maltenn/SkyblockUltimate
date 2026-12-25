package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons;
import io.github.maltenn.skyblockultimate.api.item.MenuButtons.MenuButton;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.trigger.Triggers;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.garden.BaitGuide.Bait;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Display only. Finds bait by SkyBlock id and uses SprayAdvice with garden.sprays.aim.
 * SprayTable matches the recorded Pest Handbook; Moondew draws the Lunar Moth into traps only.
 */
@RegisterFeature(id = "garden.pest_bait", islands = {"garden"}, ownOnly = true)
public final class PestBait implements Feature {
    private static final String PREFIX = "garden.pest_bait.";
    public static final Setting<Boolean> PANEL = Setting.toggle(PREFIX + "panel", true);
    public static final Setting<Boolean> SLOT_TINT = Setting.toggle(PREFIX + "slot_tint", true);
    public static final Setting<Boolean> TOOLTIP = Setting.toggle(PREFIX + "tooltip", true);
    public static final Setting<Boolean> PRICES = Setting.toggle(PREFIX + "prices", true);

    public static final Setting<Boolean> FETCH = Setting.toggle(PREFIX + "fetch", true);

    public static final ValueKey<String> MENU = ValueKey.of("garden.trap_menu", String.class);
    public static final ValueKey<String> BAIT = ValueKey.of("garden.trap_bait", String.class);
    public static final ValueKey<String> PESTS = ValueKey.of("garden.trap_bait_pests", String.class);
    public static final ValueKey<String> MATCH = ValueKey.of("garden.trap_bait_match", String.class);
    public static final ValueKey<String> ADVICE = ValueKey.of("garden.trap_bait_advice", String.class);

    // Same tints as Greenhouse. Only the target gets a slot mark, warnings use Tone.WARNING.
    private static final int GREEN = 0x8056DF94;
    private static final int AMBER = 0x80FFAC42;
    private static final TitleMatch TRAP_MENU = new TitleMatch(PestBaitPatterns.TRAP_MENU);
    private static final Optional<SlotDecoration> MARK = Optional.of(SlotDecoration.highlight(GREEN));

    private Settings settings;
    private Prices prices;
    private Values values;
    private Triggers triggers;
    private ValuePublisher<String> title;
    private ValuePublisher<String> bait;
    private ValuePublisher<String> pests;
    private ValuePublisher<String> match;
    private ValuePublisher<String> advice;
    private Optional<Menu> trap = Optional.empty();
    private List<Bait> loaded = List.of();
    private String targetId = "";
    private boolean fired;
    private boolean tooltip;
    private Element panel = Element.EMPTY;
    private Subscription marks;
    private MenuButtons buttons;

    @Override
    public void activate(FeatureContext context) {
        GardenReadings.CONTEST.join(context);
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        values = context.service(Values.class);
        triggers = context.service(Triggers.class);
        title = context.own(values.publish(MENU));
        bait = context.own(values.publish(BAIT));
        pests = context.own(values.publish(PESTS));
        match = context.own(values.publish(MATCH));
        advice = context.own(values.publish(ADVICE));

        tooltip = settings.get(TOOLTIP);
        context.own(settings.onChange(TOOLTIP, enabled -> tooltip = enabled));
        context.own(context.service(Tooltips.class).add(context.featureId(), this::lines));
        context.own(context.service(MenuPanels.class).add(context.featureId(),
                contents -> trap.equals(contents.menu()) ? panel : Element.EMPTY));
        context.own((Subscription) this::clearMarks);
        buttons = context.service(MenuButtons.class);
        context.own(buttons.add(context.featureId(), this::fetch));
        context.own(settings.onChange(FETCH, ignored -> buttons.invalidate()));
        context.own(values.observe(SackStock.STOCK, ignored -> buttons.invalidate()));
        context.own(values.observe(FarmingRate.CROP, ignored -> refresh(context)));
        context.own(values.observe(ContestWatch.CROPS, ignored -> refresh(context)));
        context.own(settings.onChange(Sprays.AIM, ignored -> refresh(context)));
        for (var setting : List.of(PANEL, PRICES, SLOT_TINT)) {
            context.own(settings.onChange(setting, ignored -> refresh(context)));
        }
        context.on(PricesUpdated.class, ignored -> refresh(context));
        context.on(MenuChanged.class, event -> update(context, event.menu(), event.opened()));
        update(context, context.service(SkyblockState.class).menu(), true);
    }

    private void update(FeatureContext context, Optional<Menu> menu, boolean opened) {
        if (opened || menu.isEmpty()) fired = false;
        trap = menu.filter(m -> TRAP_MENU.test(m.title()));
        if (trap.isEmpty()) {
            clearMarks();
            loaded = List.of();
            panel = Element.EMPTY;
            title.clear();
            bait.clear();
            pests.clear();
            match.clear();
            advice.clear();
            return;
        }
        Menu current = trap.orElseThrow();
        title.set(current.title());
        loaded = BaitGuide.inTrap(current.items());
        if (loaded.isEmpty()) {
            bait.clear();
            pests.clear();
        } else {
            bait.set(materials());
            pests.set(loaded.stream().flatMap(b -> b.pests().stream()).collect(Collectors.joining(", ")));
        }
        refresh(context);
    }

    private String materials() {
        return loaded.stream().map(Bait::material).collect(Collectors.joining(", "));
    }

    private void refresh(FeatureContext context) {
        if (trap.isEmpty()) return;
        var target = SprayAdvice.advise(settings.get(Sprays.AIM), values.get(FarmingRate.CROP).orElse(""),
                values.get(ContestWatch.CROPS).orElse(""), prices);
        String state = BaitGuide.match(loaded, target);
        target.map(SprayAdvice::material).ifPresentOrElse(advice::set, advice::clear);
        match.set(state);
        String id = target.flatMap(a -> SprayTable.target(a.pest(), false)).map(SprayTable.Target::id).orElse("");
        boolean tint = !id.isEmpty() && settings.get(SLOT_TINT);
        if (!id.equals(targetId) || tint != (marks != null)) {
            clearMarks();
            targetId = id;
            if (tint) registerMarks(context);
        }
        buttons.invalidate();
        panel = settings.get(PANEL) ? panel(target) : Element.EMPTY;
        if (!fired && state.equals("wrong")) {
            fired = true;
            var aim = target.orElseThrow();
            triggers.fire(Id.of("garden.trap_bait_wrong"), Map.of("bait", materials(),
                    "target_pest", aim.pest(), "advice", aim.material()));
        }
    }

    /** Only while the trap lacks the right bait and the sacks hold it. One click asks the game for it once. */
    private List<MenuButton> fetch(Optional<Menu> shown) {
        if (trap.isEmpty() || !trap.equals(shown) || targetId.isEmpty() || !settings.get(FETCH)
                || loaded.stream().anyMatch(b -> b.id().equals(targetId))) return List.of();
        long stock = values.get(SackStock.STOCK).flatMap(s -> s.forItem(targetId)).map(SackStock.Entry::amount).orElse(0L);
        if (stock <= 0) return List.of();
        long amount = Math.min(64, stock);
        String name = BaitGuide.forId(targetId).orElseThrow().material();
        return List.of(new MenuButton("trap_bait", "Get " + amount + " " + name, targetId,
                "gfs " + targetId + " " + amount, MenuButtons.State.NORMAL, false));
    }

    private void clearMarks() {
        if (marks != null) marks.close();
        marks = null;
    }

    // Re-register on target changes to invalidate cached menu slot answers.
    private void registerMarks(FeatureContext context) {
        var slots = context.service(SlotOverlays.class);
        var menuMarks = slots.addMenuSlots(context.featureId(), (item, menu) ->
                trap.filter(menu::equals).isPresent() && item.skyblockId().orElse("").equals(targetId)
                        ? MARK : Optional.empty());
        var inventoryMarks = slots.addPlayerSlots(context.featureId(), (slot, item, surface) ->
                surface == SlotSurface.INVENTORY && trap.isPresent() && item.isPresent()
                        && item.get().id().equals(targetId) ? MARK : Optional.empty());
        marks = () -> {
            menuMarks.close();
            inventoryMarks.close();
        };
    }

    private List<TooltipLine> lines(SkyblockItem item) {
        if (trap.isEmpty() || !tooltip) return List.of();
        return BaitGuide.forId(item.id()).map(b -> {
            boolean selected = b.id().equals(targetId);
            String text = BaitGuide.attracts(b) + (selected ? " · your target" : "")
                    + (b.confirmed() ? "" : " (unconfirmed)");
            return List.of(new TooltipLine(text, selected ? TooltipLine.GREEN : TooltipLine.GRAY));
        }).orElse(List.of());
    }

    private Element panel(Optional<SprayAdvice> target) {
        Element trailing = target.map(a -> Ui.value(a.pest(), Tone.ACCENT)).orElse(Element.EMPTY);
        var rows = new ArrayList<Element>();
        for (Bait b : BaitGuide.all()) {
            if (!b.confirmed()) continue;
            String text = String.join(", ", b.pests());
            if (settings.get(PRICES)) {
                var price = prices.bazaarBuy(b.id());
                if (price.isPresent()) text += " · " + GardenHud.compact(Math.round(price.getAsDouble()));
            }
            Tone tone = b.id().equals(targetId) ? Tone.ACCENT : Tone.NEUTRAL;
            rows.add(withChip(b, Ui.itemRow(b.id(), b.material(), Span.of(text, tone.text()))));
        }
        if (loaded.isEmpty()) rows.add(Ui.hint("No bait in this trap"));
        rows.add(Ui.hint("Field Mouse: any bait"));
        Bait moon = BaitGuide.all().getLast();
        String note = moon.material() + ": " + String.join(", ", moon.pests()) + " (unconfirmed)";
        rows.add(withChip(moon, moon.id().equals(targetId) ? Ui.value(note, Tone.ACCENT) : Ui.hint(note)));
        return Ui.card(Ui.header("DUNG", "Bait", trailing), rows);
    }

    private Element withChip(Bait b, Element row) {
        if (!loaded.contains(b)) {
            return b.id().equals(targetId) ? Element.row(Ui.ROW_GAP, row, Ui.chip("Your target", Tone.ACCENT)) : row;
        }
        Tone tone = targetId.isEmpty() || b.id().equals(targetId) ? Tone.SUCCESS : Tone.WARNING;
        return Element.row(Ui.ROW_GAP, row, Ui.chip("In trap", tone));
    }
}
