package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.EditList;
import io.github.maltenn.skyblockultimate.features.items.AlertList.Alert;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The price alerts for the editor ({@code /sbu alert edit}). */
final class AlertEditList implements EditList {
    private static final List<Option> SIDES = List.of(new Option("below", "Falls to"), new Option("above", "Rises to"));
    private final Settings settings;
    private final Prices prices;

    AlertEditList(Settings settings, Prices prices) {
        this.settings = settings;
        this.prices = prices;
    }

    @Override public String title() { return "Price alerts"; }
    @Override public String hint() { return "Name an item and the price to tell you at."; }

    private List<Alert> alerts() { return AlertList.parse(settings.get(PriceAlerts.LIST)); }

    private static String plain(double coins) {
        return AlertList.save(List.of(new Alert("X", true, coins))).substring(2);
    }

    @Override public List<Entry> entries() {
        var entries = new ArrayList<Entry>();
        for (Alert alert : alerts()) {
            var now = AlertList.price(alert.id(), alert.below(), prices);
            entries.add(new Entry(Integer.toString(entries.size()), AlertList.name(alert.id(), prices) + " " + alert.words(),
                    now.isPresent() ? "Now " + Format.coins(now.getAsDouble()) : "No price yet", "", true, 0, alert.id(), true,
                    List.of(new Field("side", "Tell me when it", Type.CHOICE, alert.below() ? "below" : "above", SIDES),
                            new Field("price", "Price, coins", Type.LINE, plain(alert.target()), "9m"))));
        }
        return entries;
    }

    @Override public void set(String id, String field, String value) {
        var alerts = new ArrayList<>(alerts());
        int index = index(id, alerts.size());
        if (index < 0) return;
        Alert old = alerts.get(index);
        Alert next = switch (field) {
            case "side" -> new Alert(old.id(), value.equals("below"), old.target());
            case "price" -> new Alert(old.id(), old.below(), AlertList.coins(value));
            default -> old;
        };
        if (!next.key().equals(old.key()) && alerts.stream().anyMatch(alert -> alert.key().equals(next.key()))) {
            throw new IllegalArgumentException("There is such an alert already");
        }
        alerts.set(index, next);
        settings.set(PriceAlerts.LIST, AlertList.save(alerts));
    }

    private static int index(String id, int size) {
        try {
            int index = Integer.parseInt(id);
            return index >= 0 && index < size ? index : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    @Override public void remove(String id) {
        var alerts = new ArrayList<>(alerts());
        int index = index(id, alerts.size());
        if (index < 0) return;
        alerts.remove(index);
        settings.set(PriceAlerts.LIST, AlertList.save(alerts));
    }

    @Override public List<Field> blank() {
        return List.of(new Field("item", "Item", Type.LINE, "", "Booster Cookie"),
                new Field("side", "Tell me when it", Type.CHOICE, "below", SIDES),
                new Field("price", "Price, coins", Type.LINE, "", "9m"));
    }

    @Override public String add(Map<String, String> values) {
        var added = new Alert(AlertList.item(values.getOrDefault("item", ""), prices),
                !"above".equals(values.get("side")), AlertList.coins(values.getOrDefault("price", "")));
        var next = AlertList.with(alerts(), added);
        settings.set(PriceAlerts.LIST, AlertList.save(next));
        return Integer.toString(next.size() - 1);
    }
}
