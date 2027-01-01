package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.RegisterFeature;
import io.github.maltenn.skyblockultimate.api.item.MenuPanels;
import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.item.ProductNames;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.MeterRanking;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.PricesUpdated;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.RngMeterText;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.regex.Matcher;

@RegisterFeature(id = "items.meter_choice")
public final class MeterChoice implements Feature {
    /** Source: SkyHanni TestCopyRngMeterValues.kt rngscore; OBSERVED. Dungeon Score uses the existing key. */
    static final TextPattern XP = TextPattern.of("menu.items.meter_xp",
            "(?<kind>Experimental|Nucleus|Frozen Corpse) XP: (?<score>" + RngMeterText.NUMBER
                    + ")\\s*/\\s*(?<goal>" + RngMeterText.NUMBER + ")",
            "Frozen Corpse XP: 20,625/60,000", "Experimental XP: 20,105/150,000", "Nucleus XP: 202,105/320,000",
            "Nucleus XP: 1.5k/2M");

    private enum Meter {
        DUNGEON(300, "S+ runs", "Per run"),
        NUCLEUS(1000, "Runs", "Per run"),
        CORPSE(2500, "Corpses", "Per corpse"),
        TABLE(10000, "XP left", "Per 10k XP");

        final long gain;
        final String left;
        final String rate;

        Meter(long gain, String left, String rate) {
            this.gain = gain;
            this.left = left;
            this.rate = rate;
        }

        long remaining(long stored, long goal) {
            long missing = Math.max(0, goal - stored);
            if (this == TABLE) return missing;
            long runs = missing == 0 ? 0 : 1 + (missing - 1) / gain;
            // The next corpse after filling pays out (glacite-tunnels.md).
            return this == CORPSE ? runs + 1 : Math.max(1, runs);
        }
    }

    private record Offer(MenuItem item, Meter meter, long stored, long goal, boolean chosen) {}

    private final TitleMatch title = new TitleMatch(RngMeterText.TITLE);
    private final TitleMatch table = new TitleMatch(ExperimentPatterns.RNG_METER);
    private final TitleMatch overview = new TitleMatch(RngMeterText.OVERVIEW);
    private Prices prices;
    private Values values;
    private MenuPanels panels;
    private Menu previous;
    private Valuation valuation;
    private Element card;

    @Override
    public void activate(FeatureContext context) {
        prices = context.service(Prices.class);
        values = context.service(Values.class);
        panels = context.service(MenuPanels.class);
        previous = null;
        context.on(PricesUpdated.class, ignored -> refresh());
        context.own(values.observe(BazaarTax.PERCENT, ignored -> refresh()));
        context.own(values.observe(AuctionFees.CLAIM_PERCENT, ignored -> refresh()));
        context.own(panels.add(context.featureId(),
                contents -> panel(contents.menu().orElse(null))));
    }

    private void refresh() {
        if (previous != null && card != Element.EMPTY) panels.refresh();
        previous = null;
    }

    private Element panel(Menu menu) {
        if (menu == null) {
            previous = null;
            return Element.EMPTY;
        }
        if (previous != menu || valuation != prices.valuation()) {
            previous = menu;
            valuation = prices.valuation();
            card = (title.test(menu.title()) || table.anchored(menu.title())) && !overview.test(menu.title())
                    ? compare(menu) : Element.EMPTY;
        }
        return card;
    }

    private Element compare(Menu menu) {
        Meter kind = null;
        var offers = new ArrayList<Offer>();
        for (var item : menu.items()) {
            var offer = read(item);
            if (offer == null) continue;
            if (offer.meter() != null) {
                if (kind != null && kind != offer.meter()) return Element.EMPTY;
                kind = offer.meter();
            }
            offers.add(offer);
        }
        // A padded pair alone could equally be the selected drop on a slayer page.
        if (kind == null) return Element.EMPTY;
        var ranking = new MeterRanking(prices, SaleFees.of(values));
        boolean master = kind == Meter.DUNGEON && master(menu.title());
        for (var offer : offers) {
            var item = offer.item();
            String key = valuation == Valuation.NPC ? "" : priceKey(item);
            ranking.add(item.name(), key, offer.goal(), kind.remaining(offer.stored(), offer.goal()), offer.chosen(),
                    1, kind.gain, kind == Meter.DUNGEON ? chest(key, master) : OptionalDouble.of(0));
        }
        var hints = new ArrayList<Element>();
        if (kind == Meter.CORPSE) hints.add(Ui.hint("Tungsten or Umber"));
        if (AuctionBrowserPatterns.PAGE.compiled().matcher(menu.title()).find()) hints.add(Ui.hint("This page only"));
        return ranking.card(kind.left, kind.rate, "To a sure drop", Element.EMPTY, hints);
    }

    private static boolean master(String title) {
        var page = RngMeterText.TITLE.compiled().matcher(title.strip());
        if (!page.matches()) return false;
        var label = RngMeterText.FLOOR.compiled().matcher(page.group("prefix"));
        if (!label.matches()) return false;
        String floor = label.group("floor") == null ? label.group("wrapped") : label.group("floor");
        return floor != null && floor.startsWith("M");
    }

    private String priceKey(MenuItem item) {
        String id = item.skyblockId().orElse("");
        String name = ProductNames.withoutIcon(item.name().strip());
        String named = prices.idForName(name).orElse("");
        if (id.equals("DYE")) return named;
        if (id.equals("PET") || id.isEmpty()) {
            var reward = RewardLine.parse(name, Optional.empty());
            if (reward instanceof RewardLine.Pet pet) {
                return Rarity.ofColour(item.nameColor()).map(tier -> PetSkills.typeOf(pet.type()) + ";" + tier.ordinal())
                        .orElse("");
            }
            if (reward instanceof RewardLine.Bottle bottle) return bottle.id();
        }
        if (id.equals("RUNE") || id.equals("UNIQUE_RUNE")) {
            // Generic rune icons carry the level in Roman numerals, just like book names.
            if (named.contains("_RUNE;")) return named;
            if (RewardLine.parse(name, Optional.empty()) instanceof RewardLine.Book rune) {
                return rune.enchant().toUpperCase(Locale.ROOT).replace(' ', '_') + ";" + rune.level();
            }
        }
        return MeterRanking.priceKey(id, named);
    }

    private static Offer read(MenuItem item) {
        if (item.name().isBlank()) return null;
        boolean chosen = false;
        boolean selectable = false;
        Meter meter = null;
        Matcher pair = null;
        for (String raw : item.lore()) {
            String line = raw.strip();
            chosen |= RngMeterText.SELECTED.compiled().matcher(line).matches();
            selectable |= RngMeterText.SELECTABLE.compiled().matcher(line).matches();
            if (line.indexOf('/') < 0) continue;
            var score = RngMeterText.SCORE.compiled().matcher(line);
            if (score.matches()) {
                meter = Meter.DUNGEON;
                pair = score;
                continue;
            }
            var xp = XP.compiled().matcher(line);
            if (xp.matches()) {
                meter = switch (xp.group("kind")) {
                    case "Experimental" -> Meter.TABLE;
                    case "Nucleus" -> Meter.NUCLEUS;
                    default -> Meter.CORPSE;
                };
                pair = xp;
            } else if (pair == null) {
                var progress = RngMeterText.PROGRESS.compiled().matcher(line);
                if (progress.matches()) pair = progress;
            }
        }
        if (pair == null || !chosen && (!selectable || meter == null)) return null;
        long stored = RngMeterText.number(pair.group("score"));
        long goal = RngMeterText.number(pair.group("goal"));
        return stored < 0 || goal <= 0 ? null : new Offer(item, meter, stored, goal, chosen);
    }

    // docs/game/guides/master-mode.md. Chest totals for one reward, never add the base again.
    // Floor-dependent totals (e.g. Recombobulator) need more than a drop id.
    // Shadow Fury, Spirit Mask, Giant's Sword and Precursor Eye also drop on normal floors, where nobody has written down what they cost.
    private static OptionalDouble chest(String key, boolean master) {
        int millions = switch (key) {
            case "NECRON_HANDLE" -> 100;
            case "IMPLOSION_SCROLL", "SHADOW_WARP_SCROLL", "WITHER_SHIELD_SCROLL" -> 50;
            case "DARK_CLAYMORE" -> 150;
            case "FIRST_MASTER_STAR" -> 5;
            case "SECOND_MASTER_STAR" -> 6;
            case "THIRD_MASTER_STAR" -> 7;
            case "FOURTH_MASTER_STAR" -> 8;
            case "FIFTH_MASTER_STAR" -> 9;
            case "GIANTS_SWORD" -> master ? 25 : 0;
            case "PRECURSOR_EYE" -> master ? 30 : 0;
            case "SHADOW_FURY", "SPIRIT_MASK" -> master ? 15 : 0;
            case "ENCHANTMENT_GIANT_KILLER_7" -> 5;
            case "ENCHANTMENT_THUNDERLORD_7" -> 2;
            default -> 0;
        };
        return millions == 0 ? OptionalDouble.empty() : OptionalDouble.of(millions * 1_000_000d);
    }
}
