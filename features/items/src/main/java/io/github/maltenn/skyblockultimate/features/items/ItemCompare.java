package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.Kept;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.ItemUpgrades;
import io.github.maltenn.skyblockultimate.api.item.LoreLine;
import io.github.maltenn.skyblockultimate.api.item.LoreSpan;
import io.github.maltenn.skyblockultimate.api.item.MenuContents;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.item.WornSnapshot;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * While the compare key is held over a piece of gear, its tooltip says what it changes against the piece it would
 * replace: the worn armor or equipment, or the weapon or tool in the hotbar. With Shift the key pins a piece, and the
 * others of its kind are compared with that one.
 */
@RegisterFeature(id = "items.compare")
public final class ItemCompare implements Feature {
    public static final Setting<Boolean> PRICE = Setting.toggle("items.compare.price", true);
    /** The action of {@link ItemKeyPressed} for the key together with Shift. */
    static final String PIN = "compare_pin";
    private static final long PIN_REST_MS = 10 * 60_000;

    private static final class Pin {
        private SkyblockItem item;
        private long used;
    }

    private static final Kept<Pin> PINS = new Kept<>(Pin::new);

    /**
     * What a piece is compared with.
     *
     * @param item empty when the place holds nothing, or nobody knows what it holds
     * @param note said instead when there is nothing to compare with
     */
    private record Other(Optional<SkyblockItem> item, String note, boolean enchants, boolean pinned) {
        static Other says(String note) {
            return new Other(Optional.empty(), note, false, false);
        }
    }

    private static final String EMPTY = "Nothing worn there yet";

    private Settings settings;
    private Values values;
    private Prices prices;
    private ItemUpgrades upgrades;
    private InstantSource clock;
    private Pin pin;
    private StatReading stats;
    private long read;
    private Map<Integer, SkyblockItem> worn;
    private Map<Integer, SkyblockItem> inventory = Map.of();
    /** The last comparison: the game asks again every frame of a hover. */
    private SkyblockItem last;
    private WornSlot lastSlot;
    private Valuation valuation;
    private List<LoreLine> lines = List.of();

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        values = context.service(Values.class);
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        clock = context.service(InstantSource.class);
        pin = PINS.open(context);
        EquipmentReading.READING.join(context);
        stats = StatReading.join(context);
        context.on(WornSnapshot.class, event -> {
            worn = event.slots();
            last = null;
        });
        context.on(InventorySnapshot.class, event -> {
            inventory = event.slots();
            last = null;
        });
        context.on(PricesUpdated.class, event -> last = null);
        context.own(values.observe(SkyblockValues.HELD_ITEM, held -> last = null));
        context.own(values.observe(SkyblockValues.ISLAND, island -> last = null));
        context.own(values.observe(SkyblockValues.PROFILE_ID, id -> {
            pin = PINS.of(values);
            last = null;
        }));
        context.own(settings.onChange(PRICE, on -> last = null));
        context.on(ItemKeyPressed.class, event -> {
            if (event.action().equals(PIN)) event.item().ifPresent(this::pin);
        });
        context.own(context.service(MenuPanels.class).add(context.featureId(), this::read));
        context.own(context.service(Tooltips.class).compare(context.featureId(), this::cached));
    }

    /** Only the Equipment menu's own stacks carry enchantments. No panel of its own. */
    private Element read(MenuContents contents) {
        if (contents.menu().isPresent()) {
            EquipmentReading.READING.running(values).ifPresent(reading -> reading.note(contents));
        }
        return Element.EMPTY;
    }

    private void pin(SkyblockItem item) {
        if (GearFacts.kind(item).isEmpty()) return;
        boolean off = pinned() && GearFacts.same(pin.item, item);
        pin.item = off ? null : item;
        pin.used = clock.millis();
        last = null;
    }

    /** A pin nobody used for ten minutes is forgotten. */
    private boolean pinned() {
        if (pin.item != null && clock.millis() - pin.used > PIN_REST_MS) pin.item = null;
        return pin.item != null;
    }

    private List<LoreLine> cached(SkyblockItem item) {
        var slot = equipment(item);
        boolean had = pin.item != null;
        boolean changed = had != pinned();
        long version = stats.version();
        if (changed || item != last || slot != lastSlot || valuation != prices.valuation() || read != version) {
            read = version;
            last = item;
            lastSlot = slot;
            valuation = prices.valuation();
            lines = compare(item, slot);
        }
        if (pin.item != null) pin.used = clock.millis();
        return lines;
    }

    /** What is worn in the equipment place of this piece, {@code null} when it has none. */
    private WornSlot equipment(SkyblockItem item) {
        var kind = WornKind.ofType(item.type());
        if (kind.isEmpty()) return null;
        return EquipmentReading.READING.running(values).map(reading -> reading.book().slot(reading.active(), kind.get()))
                .orElse(WornSlot.UNKNOWN);
    }

    private List<LoreLine> compare(SkyblockItem item, WornSlot slot) {
        String kind = GearFacts.kind(item);
        if (kind.isEmpty()) return List.of();
        if (pin.item != null && GearFacts.same(pin.item, item)) {
            return List.of(LoreLine.of(GearDiff.span("Pinned to compare with", TooltipLine.AQUA)),
                    hint("Shift: unpin"));
        }
        var other = other(item, kind, slot);
        if (other == null) return List.of();
        boolean dungeon = values.get(SkyblockValues.ISLAND).orElse("").equals("dungeon");
        var out = new ArrayList<LoreLine>();
        if (other.item().isEmpty()) {
            out.add(LoreLine.of(GearDiff.span(other.note(), TooltipLine.GRAY)));
            if (!other.note().equals(EMPTY)) return List.copyOf(out);
            out.addAll(GearDiff.filled(item, dungeon));
        } else {
            var old = other.item().get();
            out.add(GearDiff.row("Compared with", GearDiff.span(old.name() + (other.pinned() ? " (pinned)" : ""),
                    GearFacts.color(old))));
            var caps = dungeon || !other.enchants() || other.pinned() && !equipped(old, kind, slot)
                    ? StatCaps.NONE : StatReading.applicable(stats.caps(old), item);
            out.addAll(GearDiff.lines(item, old, new GearDiff.Setting(other.enchants(), dungeon, sets(old, kind), caps)));
        }
        if (other.item().isPresent() && settings.get(PRICE) && prices.valuation() != Valuation.NPC) {
            var cost = price(item, true);
            var own = price(other.item().get(), other.pinned());
            if (cost.isPresent() && own.isPresent()) out.add(GearDiff.price(cost.getAsDouble(), own.getAsDouble()));
        }
        out.add(hint("Shift: pin this one"));
        return List.copyOf(out);
    }

    /** A pin can be a different copy of the same item, even another weapon in the hotbar. */
    private boolean equipped(SkyblockItem pin, String kind, WornSlot slot) {
        if (slot != null) return GearFacts.worn(slot).filter(piece -> GearFacts.same(piece, pin)).isPresent();
        var armor = GearFacts.armorSlot(kind);
        var piece = armor.isEmpty() ? values.get(SkyblockValues.HELD_ITEM).orElse(null)
                : worn == null ? null : worn.get(armor.getAsInt());
        return piece != null && GearFacts.same(piece, pin);
    }

    private static LoreLine hint(String text) {
        return LoreLine.of(new LoreSpan(text, 0x707070, false));
    }

    /** {@code null} leaves the tooltip as it is: it is the worn piece itself, or nothing is replaced by this kind. */
    private Other other(SkyblockItem item, String kind, WornSlot slot) {
        if (pin.item != null && GearFacts.kind(pin.item).equals(kind)) {
            return new Other(Optional.of(pin.item), "", true, true);
        }
        if (slot != null) {
            if (slot.state() == WornSlot.State.EMPTY) return Other.says(EMPTY);
            var piece = GearFacts.worn(slot);
            if (piece.isEmpty()) return Other.says("Open the Equipment menu once to compare");
            return GearFacts.same(piece.get(), item) ? null
                    : new Other(piece, "", !slot.facts().isEmpty(), false);
        }
        var armor = GearFacts.armorSlot(kind);
        if (armor.isPresent()) {
            if (worn == null) return Other.says("Worn armor not seen yet");
            var piece = worn.get(armor.getAsInt());
            if (piece == null) return Other.says(EMPTY);
            return GearFacts.same(piece, item) ? null : new Other(Optional.of(piece), "", true, false);
        }
        if (kind.equals("pet") || kind.equals("accessory")) return null;
        var tool = tool(item, kind);
        if (tool.isPresent()) return new Other(tool, "", true, false);
        // The one weapon or tool of its kind has nothing beside it.
        for (int i = 0; i < 9; i++) if (inventory.get(i) != null && GearFacts.same(inventory.get(i), item)) return null;
        return Other.says("Nothing like it in the hotbar");
    }

    /** The one for the same job first, then the one in the hand, then the rarest. */
    private Optional<SkyblockItem> tool(SkyblockItem item, String kind) {
        var held = values.get(SkyblockValues.HELD_ITEM).orElse(null);
        String job = ReforgeJobs.job(item);
        SkyblockItem best = null;
        int most = -1;
        for (int i = -1; i < 9; i++) {
            var tool = i < 0 ? held : inventory.get(i);
            if (tool == null || !GearFacts.kind(tool).equals(kind) || GearFacts.same(tool, item)) continue;
            String other = ReforgeJobs.job(tool);
            boolean differs = !job.isEmpty() && !other.isEmpty() && !job.equals(other);
            // A Hyperion may replace the only sword. An axe for logs never replaces one for fights.
            if (differs && !kind.equals("sword")) continue;
            int score = (job.equals(other) ? 1000 : 0) + (i < 0 ? 500 : 0) + tool.rarity().map(Rarity::ordinal).orElse(0);
            if (score > most) {
                best = tool;
                most = score;
            }
        }
        return Optional.ofNullable(best);
    }

    /** How many worn pieces carry each set bonus. {@code null} unless the old piece is worn armor. */
    private Map<String, Integer> sets(SkyblockItem old, String kind) {
        var slot = GearFacts.armorSlot(kind);
        if (slot.isEmpty() || worn == null || worn.get(slot.getAsInt()) != old) return null;
        var sets = new HashMap<String, Integer>();
        for (int i = 36; i < 40; i++) {
            if (worn.get(i) == null) continue;
            for (String name : GearFacts.of(worn.get(i)).bonuses().keySet()) sets.merge(name, 1, Integer::sum);
        }
        return sets;
    }

    /** What the auction asks for it, else what copies like it cost. */
    private OptionalDouble price(SkyblockItem item, boolean listed) {
        if (listed) {
            var auction = AuctionListing.read(-1, item).filter(found -> found.kind() == AuctionListing.Kind.BIN);
            if (auction.isPresent()) return OptionalDouble.of(auction.get().price());
        }
        return ListingPrice.of(item, prices, upgrades).ask();
    }
}
