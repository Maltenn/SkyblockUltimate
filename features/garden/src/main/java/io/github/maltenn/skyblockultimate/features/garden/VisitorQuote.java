package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.price.AuctionFees;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Tone;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import io.github.maltenn.skyblockultimate.api.value.ValueReader;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalLong;

record VisitorQuote(List<Line> requests, List<Line> rewards, OptionalDouble cost, OptionalDouble rewardValue,
        OptionalDouble profit, boolean npc) {
    VisitorQuote(List<Line> requests, List<Line> rewards, OptionalDouble cost, OptionalDouble rewardValue,
                 OptionalDouble profit) {
        this(requests, rewards, cost, rewardValue, profit, false);
    }

    record Line(VisitorOffer.Item item, OptionalDouble value) {
        boolean rare(long minimum) {
            return value.isPresent() && value.getAsDouble() >= minimum;
        }
    }

    private record Purchase(String name, String key, int cost) {
    }

    record Exchange(String item, double rate) {
    }

    private static final List<Purchase> SHOP = loadShop();

    private static List<Purchase> loadShop() {
        try (var reader = new BufferedReader(new InputStreamReader(
                VisitorQuote.class.getResourceAsStream("/data/garden/skymart.csv"), StandardCharsets.UTF_8))) {
            return reader.lines().map(line -> {
                String[] fields = line.split(",");
                int cost = Integer.parseInt(fields[2]);
                if (cost <= 0) {
                    throw new IllegalArgumentException(line);
                }
                return new Purchase(fields[0], fields[1], cost);
            }).toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * What the Bazaar and the Auction House keep of a sale.
     *
     * @param gardenLevel the player's Garden level, 0 if nobody read it yet
     */
    record Fees(long tax, double claim, long gardenLevel) {
        /** Jeff's quest Gearing Up opens the Garden Chips in SkyMart at Garden IV: docs/game/guides/garden.md. */
        static final long CHIPS_FROM = 4;

        Fees(long tax, double claim) {
            this(tax, claim, 0);
        }

        static Fees of(ValueReader values) {
            return new Fees(BazaarTax.points(values), AuctionFees.claimRate(values), values.get(GardenLevel.LEVEL).orElse(0L));
        }

        /** For a tracker: what was earned counts at its price, as in every other tracker. Only a choice counts after fees. */
        static Fees atPrice(ValueReader values) {
            return new Fees(-1, 0, values.get(GardenLevel.LEVEL).orElse(0L));
        }

        /** Whether SkyMart sells this yet. An unknown level changes nothing. */
        boolean sold(String key) {
            return gardenLevel <= 0 || gardenLevel >= CHIPS_FROM || !key.endsWith("_GARDEN_CHIP");
        }

        OptionalDouble sale(Prices prices, String key, long count) {
            if (tax < 0) {
                var worth = prices.worthOf(key);
                return worth.isPresent() ? OptionalDouble.of(worth.getAsDouble() * Math.max(1, count)) : worth;
            }
            return ShopRates.resale(key, Math.clamp(count, 1, Integer.MAX_VALUE), prices, false, false, tax, claim);
        }
    }

    /** The SkyMart purchase that sells for the most per Brass, after the fees of selling it. */
    static Optional<Exchange> best(Prices prices, Fees fees) {
        Exchange best = null;
        for (Purchase purchase : SHOP) {
            if (!fees.sold(purchase.key())) continue;
            var value = fees.sale(prices, purchase.key(), 1);
            if (value.isEmpty()) {
                var id = prices.idForName(purchase.name());
                if (id.isEmpty()) {
                    continue;
                }
                value = fees.sale(prices, id.get(), 1);
            }
            double rate = value.orElse(0) / purchase.cost();
            if (rate > 0 && (best == null || rate > best.rate())) {
                best = new Exchange(purchase.name(), rate);
            }
        }
        return Optional.ofNullable(best);
    }

    static VisitorQuote price(VisitorOffer offer, Prices prices, boolean order, Optional<Exchange> exchange, Fees fees) {
        var requests = offer.requests().stream().map(item -> line(item, prices, true, order, fees)).toList();
        var rewards = new ArrayList<Line>();
        for (var item : offer.rewards()) {
            rewards.add(line(item, prices, false, order, fees));
        }
        if (offer.brass() > 0) {
            var value = exchange.isEmpty() ? OptionalDouble.empty()
                    : OptionalDouble.of(offer.brass() * exchange.get().rate());
            rewards.add(new Line(new VisitorOffer.Item("Brass", offer.brass(), false), value));
        }
        var cost = sum(requests);
        var income = sum(rewards);
        var net = income.isPresent() && cost.isPresent()
                ? OptionalDouble.of(income.getAsDouble() - cost.getAsDouble()) : OptionalDouble.empty();
        return new VisitorQuote(requests, List.copyOf(rewards), cost, income, net, prices.valuation() == Valuation.NPC);
    }

    private static Line line(VisitorOffer.Item item, Prices prices, boolean request, boolean order, Fees fees) {
        var id = prices.idForName(item.name());
        if (id.isEmpty()) return new Line(item, OptionalDouble.empty());
        String key = id.get();
        if (!request) return new Line(item, positive(fees.sale(prices, key, item.count())));
        // Without a Bazaar the player hands over an own harvest: it costs what an NPC would have paid for it.
        var price = prices.valuation() == Valuation.NPC ? prices.npcSell(key)
                : order ? prices.bazaarSell(key) : prices.bazaarBuy(key);
        return new Line(item, positive(OptionalDouble.of(price.orElse(0) * item.count())));
    }

    private static OptionalDouble positive(OptionalDouble coins) {
        return coins.orElse(0) > 0 ? coins : OptionalDouble.empty();
    }

    private static OptionalDouble sum(List<Line> lines) {
        double total = 0;
        for (Line line : lines) {
            if (line.value().isEmpty()) {
                return OptionalDouble.empty();
            }
            total += line.value().getAsDouble();
        }
        return OptionalDouble.of(total);
    }

    Element panel(VisitorOffer offer, Optional<Exchange> exchange, boolean order, long minimum) {
        return panel(offer, exchange, order, minimum, OptionalLong.empty());
    }

    /** @param farm seconds to farm the whole request yourself, empty when that is not known */
    Element panel(VisitorOffer offer, Optional<Exchange> exchange, boolean order, long minimum, OptionalLong farm) {
        List<Element> rows = new ArrayList<>();
        String price = order ? "Cost by order" : "Cost";
        if (requests.size() == 1 && !requests.getFirst().item().missing()) {
            rows.add(Ui.row(price, coins(cost)));
        } else {
            if (cost.isPresent() && requests.size() > 1) rows.add(Ui.row(price, coins(cost)));
            for (Line line : requests) {
                rows.add(row(line, false));
            }
        }
        // One priced reward is its own total.
        if (rewardValue.isPresent() && rewards.size() > 1) {
            rows.add(Ui.row(npc ? "Rewards at NPC prices" : "Rewards", coins(rewardValue)));
        }
        farm.ifPresent(seconds -> rows.add(Ui.row("Farm it yourself",
                "~" + SkyblockCalendar.countdown(Duration.ofSeconds(seconds)))));
        for (Line line : rewards) {
            rows.add(row(line, line.rare(minimum)));
        }
        if (offer.brass() > 0) {
            exchange.ifPresent(best -> rows.add(Ui.row("Brass for " + best.item(),
                    each(best.rate()))));
            cost.ifPresent(paid -> rows.add(Ui.row("Brass from this visitor",
                    each(paid / offer.brass()))));
        }
        profit.ifPresent(net -> rows.add(Ui.row(npc ? "Profit at NPC prices" : "Profit",
                (net < 0 ? "−" : "+") + GardenHud.compact(Math.round(Math.abs(net))),
                net < 0 ? Tone.DANGER : Tone.SUCCESS)));
        return Ui.card(Ui.header(offer.name()), rows);
    }

    private static Element row(Line line, boolean rare) {
        var item = line.item();
        String label = item.name() + (item.count() > 1 ? String.format(Locale.US, " ×%,d", item.count()) : "");
        String marker = item.missing() ? "Missing · " : "";
        return Ui.row(marker + label, coins(line.value()), rare || item.missing() ? Tone.WARNING : Tone.NEUTRAL);
    }

    /** Fractions of a coin only where they count. */
    static String each(double coins) {
        return (coins < 100 ? String.format(Locale.US, "%.2f", coins) : GardenHud.compact(Math.round(coins))) + " coins each";
    }

    private static String coins(OptionalDouble value) {
        return value.isEmpty() ? "No price" : GardenHud.compact(Math.round(value.getAsDouble()));
    }
}
