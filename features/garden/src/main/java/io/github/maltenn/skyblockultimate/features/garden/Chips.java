package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.ValuePublisher;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.garden.ChipSheet.Chip;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Beside Manage Chips: what the next level of each Garden Chip costs, in Sowdust or in copies of the chip. */
@RegisterFeature(id = "garden.chips", islands = {"garden"}, ownOnly = true)
public final class Chips implements Feature {
    public static final Setting<Boolean> PANEL = Setting.toggle("garden.chips.panel", true);
    public static final Setting<Boolean> HOVER = Setting.toggle("garden.chips.hover", true);

    public static final ValueKey<String> NEXT = ValueKey.of("garden.chip_next", String.class);
    public static final ValueKey<Long> NEXT_COST = ValueKey.of("garden.chip_next_cost", Long.class);

    private static final TitleMatch MENU = new TitleMatch(ChipPatterns.MENU);

    private Settings settings;
    private Prices prices;
    private Values values;
    private ValuePublisher<String> next;
    private ValuePublisher<Long> nextCost;
    private Optional<Menu> open = Optional.empty();
    private List<Chip> chips = List.of();
    private Element panel = Element.EMPTY;
    private Map<Integer, Element> cards = Map.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        values = context.service(Values.class);
        next = context.own(values.publish(NEXT));
        nextCost = context.own(values.publish(NEXT_COST));
        var panels = context.service(MenuPanels.class);
        context.own(panels.add(context.featureId(),
                contents -> open.isPresent() && open.equals(contents.menu()) ? panel : Element.EMPTY));
        context.own(panels.addHover(context.featureId(), (menu, item, shift) ->
                open.filter(menu::equals).isPresent() ? cards.getOrDefault(item.slot(), Element.EMPTY) : Element.EMPTY));
        context.own((Subscription) () -> menu(Optional.empty()));
        for (var setting : List.of(PANEL, HOVER)) context.own(settings.onChange(setting, ignored -> refresh()));
        context.own(values.observe(SkyblockValues.SOWDUST, ignored -> refresh()));
        context.on(PricesUpdated.class, ignored -> refresh());
        context.on(MenuChanged.class, event -> menu(event.menu()));
        menu(context.service(SkyblockState.class).menu());
    }

    private void menu(Optional<Menu> menu) {
        var chipMenu = menu.filter(m -> MENU.test(m.title()));
        if (chipMenu.isEmpty() && open.isEmpty()) return;
        open = chipMenu;
        chips = open.map(m -> ChipSheet.read(m).chips()).orElse(List.of());
        refresh();
    }

    private void refresh() {
        // Most of the time the menu is closed and nothing is on screen.
        if (chips.isEmpty()) {
            next.clear();
            nextCost.clear();
            panel = Element.EMPTY;
            cards = Map.of();
            return;
        }
        var cheapest = chips.stream().filter(c -> c.price().isPresent())
                .min(Comparator.comparingLong(c -> c.price().getAsLong()));
        cheapest.ifPresentOrElse(c -> {
            next.set(c.name());
            nextCost.set(c.price().getAsLong());
        }, () -> {
            next.clear();
            nextCost.clear();
        });
        panel = settings.get(PANEL) ? panel() : Element.EMPTY;
        var made = new HashMap<Integer, Element>();
        if (settings.get(HOVER)) {
            for (Chip chip : chips) if (!chip.done()) made.put(chip.slot(), card(chip));
        }
        cards = made;
    }

    private Element panel() {
        var rows = new ArrayList<Element>();
        chips.stream().filter(c -> c.price().isPresent()).sorted(Comparator.comparingLong(c -> c.price().getAsLong()))
                .forEach(c -> rows.add(Ui.row(c.name() + " " + (c.level() + 1), GardenHud.compact(c.price().getAsLong()),
                        affordable(c) ? Tone.SUCCESS : Tone.NEUTRAL)));
        // At its cap a chip needs copies of itself, not Sowdust.
        chips.stream().filter(Chip::capped).forEach(c -> rows.add(Ui.row(c.name() + " " + c.nextRarity(),
                copies(c) + coins(c).map(n -> " · " + n).orElse(""), Tone.INFO)));
        if (rows.isEmpty()) return Element.EMPTY;
        var balance = values.get(SkyblockValues.SOWDUST);
        return Ui.card(balance.map(n -> Ui.header("Chips", Ui.chip(GardenHud.compact(n), Tone.ACCENT)))
                .orElseGet(() -> Ui.header("Chips")), rows);
    }

    private Element card(Chip chip) {
        var rows = new ArrayList<Element>();
        if (chip.price().isPresent()) {
            long price = chip.price().getAsLong();
            rows.add(Ui.row("Level " + (chip.level() + 1), GardenHud.compact(price) + " Sowdust",
                    affordable(chip) ? Tone.SUCCESS : Tone.ACCENT));
            var balance = values.get(SkyblockValues.SOWDUST);
            long missing = balance.map(n -> price - n).orElse(0L);
            if (missing > 0) {
                var pace = values.get(Sowdust.PER_HOUR).filter(n -> n > 0);
                rows.add(Ui.row("Missing", GardenHud.compact(missing) + pace.map(n -> " · "
                        + SkyblockCalendar.countdown(Duration.ofSeconds((long) Math.ceil(missing * 3600.0 / n)))).orElse("")));
            }
        }
        if (chip.copies() > 0) {
            rows.add(Ui.row(chip.nextRarity(), copies(chip), chip.capped() ? Tone.ACCENT : Tone.NEUTRAL));
            coins(chip).ifPresent(n -> rows.add(Ui.row("Bazaar", most(chip) + n)));
            String shop = chip.shop(chip.copies());
            if (!shop.isEmpty()) rows.add(Ui.row(shop.endsWith("Brass") ? "SkyMart" : "Anita", most(chip) + shop));
            if (chip.capped()) rows.add(Ui.row("Then to level " + (chip.cap() + 5),
                    GardenHud.compact(chip.sowdustAfterCap()) + " Sowdust"));
        }
        return rows.isEmpty() ? Element.EMPTY : Ui.card(chip.name(), rows.toArray(Element[]::new));
    }

    private boolean affordable(Chip chip) {
        return values.get(SkyblockValues.SOWDUST).orElse(-1L) >= chip.price().orElse(Long.MAX_VALUE);
    }

    private static String most(Chip chip) {
        return chip.atMost() ? "up to " : "";
    }

    private static String copies(Chip chip) {
        return most(chip) + chip.copies() + (chip.copies() == 1 ? " chip" : " chips");
    }

    /** Buying the copies now. Nothing on Ironman, where the Bazaar is closed. */
    private Optional<String> coins(Chip chip) {
        if (prices.valuation() == Valuation.NPC) return Optional.empty();
        var one = prices.bazaarBuy(chip.itemId());
        return one.isEmpty() ? Optional.empty()
                : Optional.of(GardenHud.compact(Math.round(one.getAsDouble() * chip.copies())));
    }
}
