package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.*;
import io.github.maltenn.skyblockultimate.api.item.ItemGuard;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import java.io.*;
import java.time.Duration;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateRead.*;
import static io.github.maltenn.skyblockultimate.features.items.ChocolateWallet.Estimate;

record ChocolateRates(Prices prices, ShopPricer market) {
    record Product(String name, String key, int count, long cost, double coins, List<Material> materials,
                   boolean readable) {
        static Product from(Entry entry, Prices prices) {
            String key = ItemGuard.MENU_ICON_ID.equals(entry.item().id())
                    ? prices.idForName(entry.name()).orElse(ItemGuard.MENU_ICON_ID) : prices.priceKey(entry.item());
            return new Product(entry.name(), key, entry.count(), entry.chocolate().orElse(0),
                    entry.coins(), entry.materials(), entry.readable());
        }
    }

    record Row(Product product, OptionalDouble value, OptionalDouble net, String missing) {
        OptionalDouble rate() {
            return net.isEmpty() ? OptionalDouble.empty()
                    : OptionalDouble.of(net.getAsDouble() / product.cost() * 1_000_000);
        }

        long buys(Estimate wallet) {
            return wallet.balance() / product.cost();
        }

        String affordability(Estimate wallet) {
            if (buys(wallet) > 0) return "buys " + Format.shortNumber(buys(wallet));
            long shortfall = product.cost() - wallet.balance();
            double rate = wallet.rate().orElse(0);
            return rate > 0 ? "in " + SkyblockCalendar.countdown(Duration.ofSeconds((long) Math.ceil(shortfall / rate)))
                    : Format.shortNumber(shortfall) + " short";
        }
    }

    record Ranking(List<Row> rows) {
        Optional<Row> best() {
            return rows.stream().findFirst().filter(r -> r.rate().orElse(0) > 0);
        }

        Optional<Double> worth(Optional<Estimate> wallet) {
            return best().flatMap(b -> wallet.map(w -> w.balance() * b.rate().orElseThrow() / 1_000_000));
        }

        long affordable(Estimate wallet) {
            return rows.stream().filter(r -> r.rate().orElse(0) > 0 && r.buys(wallet) > 0).count();
        }
    }

    Ranking rank(List<Product> products) {
        return new Ranking(products.stream().map(this::quote)
                .sorted(Comparator.comparingDouble((Row r) -> r.rate().orElse(Double.NEGATIVE_INFINITY))
                        .reversed().thenComparing(r -> r.product().name())).toList());
    }

    private OptionalDouble unit(String key) {
        return prices.valuation() == Valuation.NPC ? prices.worthOf(key) : market.unitNet(key);
    }

    Row quote(Product product) {
        var unknown = OptionalDouble.empty();
        if (!product.readable() || product.cost() <= 0) return new Row(product, unknown, unknown, "");
        var price = product.key().equals(ItemGuard.MENU_ICON_ID)
                ? prices.idForName(product.name()).map(this::unit).orElse(unknown) : unit(product.key());
        if (price.isEmpty()) return new Row(product, unknown, unknown, "");
        var value = OptionalDouble.of(price.getAsDouble() * product.count());
        double extras = product.coins();
        for (var material : product.materials()) {
            var id = material.id().or(() -> prices.idForName(material.name()));
            var cost = id.map(this::unit).orElse(unknown);
            if (cost.isEmpty()) return new Row(product, value, unknown, material.name());
            extras += cost.getAsDouble() * material.amount();
        }
        return new Row(product, value, OptionalDouble.of(value.getAsDouble() - extras), "");
    }

    // Store only price inputs. Never persist stack metadata, lore or a market quote.
    static String encode(List<Product> page) {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeInt(Math.min(page.size(), 60));
            for (var p : page.stream().limit(60).toList()) {
                out.writeUTF(p.name());
                out.writeUTF(p.key());
                out.writeInt(p.count());
                out.writeLong(p.cost());
                out.writeDouble(p.coins());
                out.writeBoolean(p.readable());
                out.writeInt(p.materials().size());
                for (var m : p.materials()) {
                    out.writeUTF(m.name());
                    out.writeUTF(m.id().orElse(""));
                    out.writeLong(m.amount());
                }
            }
        } catch (IOException invalid) {
            return "";
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    static List<Product> decode(String data) {
        try (var in = new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(data)))) {
            var page = new ArrayList<Product>();
            int size = in.readInt();
            if (size < 0 || size > 60) return List.of();
            for (int i = 0; i < size; i++) {
                String name = in.readUTF();
                String key = in.readUTF();
                int count = in.readInt();
                long cost = in.readLong();
                double coins = in.readDouble();
                boolean readable = in.readBoolean();
                int length = in.readInt();
                if (length < 0 || count < 1 || cost < 0 || coins < 0 || !Double.isFinite(coins)) return List.of();
                var materials = new ArrayList<Material>();
                for (int j = 0; j < length; j++) {
                    var m = new Material(in.readUTF(), Optional.of(in.readUTF()).filter(s -> !s.isEmpty()), in.readLong());
                    if (m.amount() <= 0) return List.of();
                    materials.add(m);
                }
                page.add(new Product(name, key, count, cost, coins, List.copyOf(materials), readable));
            }
            return List.copyOf(page);
        } catch (IOException | IllegalArgumentException malformed) {
            return List.of();
        }
    }
}
