package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.command.ClipboardText;
import io.github.maltenn.skyblockultimate.api.command.ModCommands;
import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.RankedPages;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Function;

/** Says in the tooltip what is unusual about the color of a piece of armor; {@code /sbu colors} lists all the player has. */
@RegisterFeature(id = "items.armor_color")
public final class ArmorColors implements Feature {
    public static final Setting<Boolean> UNUSUAL = Setting.toggle("items.armor_color.unusual", true);
    public static final Setting<String> HEX = Setting.choice("items.armor_color.hex", "shift", "shift", "always", "off");

    private Settings settings;
    private InstantSource clock;
    private Function<String, OptionalInt> lookup;
    private SkyblockItem last;
    private int lastRgb;
    private boolean lastShift;
    private Optional<LoreEdit> cached;
    private Prices prices;
    private ItemUpgrades upgrades;
    private ColorStock stock;
    private NamedColors named;
    private Object namedFrom;

    @Override
    public void activate(FeatureContext context) {
        last = null;
        settings = context.service(Settings.class);
        clock = context.service(InstantSource.class);
        prices = context.service(Prices.class);
        upgrades = ItemValue.upgrades(context);
        named = null;
        StorageReading.READING.join(context);
        stock = new ColorStock(context, upgrades);
        var clipboard = context.service(ClipboardText.class);
        var pages = context.service(RankedPages.class);
        context.own(context.service(ModCommands.class).add(context.featureId(), "colors", input -> {
            if (!input.isBlank()) throw new IllegalArgumentException("Type /sbu colors");
            return pages.open(new ColorsPage(stock, this::named, clock, () -> StorageBrowser.stale(settings), clipboard::write)) ? ""
                    : "Can't open it right now";
        }));
        lookup = upgrades == null ? ignored -> OptionalInt.empty() : upgrades::defaultColor;
        context.own(settings.onChange(UNUSUAL, ignored -> last = null));
        context.own(settings.onChange(HEX, ignored -> last = null));
        context.own(context.service(Tooltips.class).rewriteColored(context.featureId(), this::edit));
    }

    /** Made when a player first looks something up, and again when a new item list came. */
    private NamedColors named() {
        Object from = upgrades == null ? null : upgrades.defaultColors();
        if (named == null || namedFrom != from) {
            namedFrom = from;
            named = new NamedColors(upgrades, id -> ShoppingListBook.name(prices, id));
        }
        return named;
    }

    private Optional<LoreEdit> edit(SkyblockItem item, int rgb, boolean shift) {
        if (last == item && lastRgb == rgb && lastShift == shift) return cached;
        var original = lookup.apply(item.id());
        var result = analyze(item, rgb, shift, original);
        last = original.isPresent() ? item : null;
        lastRgb = rgb;
        lastShift = shift;
        cached = last == null ? Optional.empty() : result;
        return result;
    }

    private Optional<LoreEdit> analyze(SkyblockItem item, int rgb, boolean shift, OptionalInt original) {
        boolean dyed = PieceColor.dyed(item);
        Optional<LocalDate> obtained = Optional.empty();
        if (rgb == 0 && item.id().contains("WITHER_")) {
            var today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
            obtained = ObtainedDate.read(item, today, ZoneOffset.UTC).map(ObtainedDate::date);
        }
        var verdict = ColorVerdict.classify(item.id(), rgb, dyed, original, obtained, lookup);
        if (verdict.unusual() && !settings.get(UNUSUAL)) verdict = ColorVerdict.ORIGINAL;
        if (!verdict.unusual()) {
            String mode = settings.get(HEX);
            if (mode.equals("off") || (!shift && mode.equals("shift"))) return Optional.empty();
        }
        String text = " #" + hex(rgb);
        if (shift && original.isPresent() && (verdict.unusual() || dyed)) {
            text += " · original #" + hex(original.getAsInt());
        }
        text += more(item, rgb, dyed, verdict);
        var line = LoreLine.of(new LoreSpan("■", rgb, false),
                new LoreSpan(" " + verdict.label, verdict.unusual() ? TooltipLine.GOLD : TooltipLine.GRAY, false),
                new LoreSpan(text, TooltipLine.GRAY, false));
        var lore = item.lore();
        int at = lore.size();
        for (int i = at - 1; i >= 0; i--) {
            if (MenuItemPatterns.RARITY_LINE.compiled().matcher(lore.get(i).strip()).matches()) {
                at = i;
                break;
            }
        }
        return Optional.of(new LoreEdit(at, at, List.of(line)));
    }

    /** What a collector asks next: which color Seymour's piece comes close to, and whether this one is new to them. */
    private String more(SkyblockItem item, int rgb, boolean dyed, ColorVerdict verdict) {
        if (!dyed && ColorVerdict.SEYMOUR.contains(item.id())) {
            var closest = named().closest(rgb).getFirst();
            return closest.distance() >= ColorDistance.NEAR ? "" : " · " + ColorsPage.near(closest)
                    + (closest.distance() == 0 ? "" : " (" + ColorsPage.number(closest.distance()) + ")");
        }
        if (!verdict.collectible()) return "";
        stock.look();
        return stock.whole() && !stock.owned(verdict).contains(rgb) ? " · you have none" : "";
    }

    private static String hex(int rgb) {
        return HexFormat.of().withUpperCase().toHexDigits(rgb, 6);
    }
}
