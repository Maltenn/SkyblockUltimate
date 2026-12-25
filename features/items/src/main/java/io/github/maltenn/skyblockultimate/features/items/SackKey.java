package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.ItemKeyPressed;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.item.Tooltips;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuChanged;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockState;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.SupercraftReading.Reading;
import java.time.InstantSource;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * How much of an item the sack key asks for. This only answers: the platform sends the one command, for one
 * press of the key by the player, and then calls {@link #sent}.
 */
@RegisterFeature(id = "items.sack_key")
public final class SackKey implements Feature, Tooltips.ShiftProvider {
    public static final Id ID = Id.of("items.sack_key");
    public static final Setting<Long> AMOUNT = Setting.wholeNumber("items.sack_key.amount", 64, 1, 2240).main();
    public static final Setting<Boolean> HINT = Setting.toggle("items.sack_key.hint", true);
    /** Present while the feature runs. */
    public static final ValueKey<SackKey> PRESS = ValueKey.of("items.sack_key_press", SackKey.class);

    /** Hypixel refuses the command when it follows the last one sooner (seen in SkyHanni's GetFromSackApi). */
    private static final long BETWEEN = 1_650;
    /** How long a request counts as on its way when neither the sack nor the inventory has moved. */
    private static final long ON_ITS_WAY = 5_000;
    private static final int SLOTS = 36;
    private static final String STAR = "SKYBLOCK_MENU";
    private static final Set<String> SMALL_STACKS = Set.of("ENDER_PEARL", "SNOW_BALL", "EGG");
    /** One id for many things, or a button: the id alone does not say what to ask for. */
    private static final Set<String> SHARED = Set.of("ENCHANTED_BOOK", "PET", "RUNE", "UNIQUE_RUNE", "POTION",
            "ATTRIBUTE_SHARD", STAR);
    private static final Pattern PLAIN = Pattern.compile("[A-Z0-9_]+(?::[0-9]+)?");

    public enum Kind {
        /** {@code text} is one command without its slash. */
        COMMAND,
        /** Nothing to take; {@code text} says why. */
        MESSAGE,
        /** Not an item. The key does nothing. */
        NONE
    }

    public record Take(Kind kind, String text, String key, long amount) {
        private static final Take NONE = new Take(Kind.NONE, "", "", 0);

        private static Take message(String text) { return new Take(Kind.MESSAGE, text, "", 0); }
    }

    private record Asked(String key, long amount, long stored, long held, long at) {}

    private Settings settings;
    private Prices prices;
    private Values values;
    private SkyblockState state;
    private InstantSource clock;
    /** Asked each time: snapshots pause while a menu is open, which is when the key is used most. */
    private InventoryQuery inventory;
    private Reading recipe;
    private Asked asked;

    @Override
    public void activate(FeatureContext context) {
        settings = context.service(Settings.class);
        prices = context.service(Prices.class);
        values = context.service(Values.class);
        state = context.service(SkyblockState.class);
        clock = context.service(InstantSource.class);
        inventory = context.service(InventoryQuery.class);
        asked = null;
        context.on(MenuChanged.class, ignored -> read());
        context.own(context.service(Tooltips.class).addWithShift(context.featureId(), this));
        context.own(values.publish(PRESS)).set(this);
        read();
    }

    private void read() {
        recipe = state.menu().filter(menu -> SupercraftReading.matches(menu, TextPattern::compiled))
                .flatMap(menu -> SupercraftReading.read(menu, prices::idForName, TextPattern::compiled)).orElse(null);
    }

    /** @param fill as much as fits, instead of one stack or what a recipe still needs */
    public Take take(ItemKeyPressed event, boolean fill) {
        String key = key(event);
        if (key.isEmpty()) return Take.NONE;
        if (Islands.id(values.get(SkyblockValues.ISLAND).orElse("")).equals("the_rift")) return Take.message("No sacks in the Rift");
        var entry = stored(key).orElse(null);
        if (entry == null) {
            // A sword or a talisman is in no sack at all. Only say something where a sack may hold it.
            return event.item().filter(SackKey::single).isPresent() ? Take.NONE
                    : Take.message("Not in a sack you have opened yet");
        }
        long now = clock.millis();
        if (asked != null && now - asked.at() >= 0 && now - asked.at() < BETWEEN) return Take.message("Wait a moment");
        long amount = amount(key, entry, fill, now);
        if (amount > 0) return new Take(Kind.COMMAND, "gfs " + key + " " + amount, key, amount);
        return Take.message(left(key, entry, now) <= 0 ? "None left in your sacks" : "Inventory full");
    }

    /** The command of this answer went out. */
    public void sent(Take take) {
        stored(take.key()).ifPresent(entry -> asked = new Asked(take.key(), take.amount(), entry.amount(),
                held(take.key()), clock.millis()));
    }

    /** One of a kind, so never kept in a sack. */
    private static boolean single(SkyblockItem item) {
        return item.uuid().isPresent();
    }

    private String key(ItemKeyPressed event) {
        String id = event.item().map(SkyblockItem::id).orElse("");
        if (SHARED.contains(id)) return "";
        String key = id.isEmpty() ? prices.idForName(event.name().strip()).orElse("") : id;
        key = key.toUpperCase(Locale.ROOT);
        return PLAIN.matcher(key).matches() ? key : "";
    }

    private Optional<SackStock.Entry> stored(String key) {
        return values.get(SackStock.STOCK).flatMap(sacks -> sacks.forItem(key)
                .or(() -> prices.nameForId(key).flatMap(sacks::forName).filter(e -> e.itemId().isEmpty())));
    }

    private long amount(String key, SackStock.Entry entry, boolean fill, long now) {
        long want = settings.get(AMOUNT);
        if (fill) {
            want = Long.MAX_VALUE;
        } else {
            long missing = missing(key, now);
            if (missing > 0) want = missing;
        }
        return Math.max(0, Math.min(Math.min(want, left(key, entry, now)), room(key) - onItsWay(key, now)));
    }

    private long left(String key, SackStock.Entry entry, long now) {
        return entry.amount() - onItsWay(key, now);
    }

    /** What the last press asked for, until the sack or the inventory shows it. */
    private long onItsWay(String key, long now) {
        return asked != null && asked.key().equals(key) && now >= asked.at() && now - asked.at() < ON_ITS_WAY
                && held(key) == asked.held() && stored(key).filter(e -> e.amount() == asked.stored()).isPresent()
                ? asked.amount() : 0;
    }

    /** What one craft of the open recipe, or else of the followed one, still needs in the inventory. */
    private long missing(String key, long now) {
        if (recipe != null) {
            for (var part : recipe.ingredients()) {
                if (part.id().filter(key::equalsIgnoreCase).isPresent()) return part.perCraft() - held(key) - onItsWay(key, now);
            }
        }
        if (!settings.get(CraftChoices.ENABLED)) return 0;
        var guide = CraftChoices.SESSION.of(values).peek(now);
        if (guide == null) return 0;
        long need = guide.inputs().stream().filter(i -> i.key().equalsIgnoreCase(key)).mapToLong(i -> i.count()).sum();
        return need == 0 ? 0 : need - held(key) - onItsWay(key, now);
    }

    private long held(String key) {
        long[] held = {0};
        inventory.contains(item -> {
            if (item.id().equalsIgnoreCase(key)) held[0] += item.count();
            return false; // visit every slot once
        });
        return held[0];
    }

    private long room(String key) {
        long stack = SMALL_STACKS.contains(key) ? 16 : 64;
        // The SkyBlock Menu's own slot never counts as free, also when the star is not there.
        long[] free = {SLOTS - 1};
        long[] room = {0};
        inventory.contains(item -> {
            if (!item.id().equals(STAR)) free[0]--;
            if (item.id().equalsIgnoreCase(key)) room[0] += Math.max(0, stack - item.count());
            return false; // visit every slot once
        });
        return Math.max(0, free[0]) * stack + room[0];
    }

    @Override
    public List<TooltipLine> lines(SkyblockItem item, boolean shift) {
        if (!settings.get(HINT)) return List.of();
        String key = key(new ItemKeyPressed("sack", Optional.of(item), item.name(), item.lore(), Optional.empty()));
        if (key.isEmpty()) return List.of();
        var entry = stored(key).orElse(null);
        if (entry == null) return List.of();
        long now = clock.millis();
        boolean needed = missing(key, now) > 0;
        if (!shift && !needed) return List.of();
        long one = amount(key, entry, false, now);
        if (one <= 0) return List.of();
        String text = "Sack key takes " + count(one);
        if (shift) text += " \u00b7 with Shift " + count(amount(key, entry, true, now));
        return List.of(new TooltipLine(text, needed ? TooltipLine.AQUA : TooltipLine.GRAY));
    }

    private static String count(long amount) {
        return String.format(Locale.ROOT, "%,d", amount);
    }
}
