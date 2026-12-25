package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.ui.Element;
import io.github.maltenn.skyblockultimate.api.ui.Ui;
import java.util.*;

record CityProjectPanel(Element card, Long count, long expires, Element button, String before, String after) {
    static CityProjectPanel build(CityProjectReading project, Map<Integer, SkyblockItem> inventory,
                                  Set<String> spent, SackStock sacks, Prices prices, Settings settings, long now, boolean identified) {
        var rows = new ArrayList<Element>();
        var targets = new LinkedHashMap<String, Long>();
        long missing = 0;
        int ready = 0;
        boolean uncertain = project.incomplete();
        boolean unknownPrice = false;
        boolean unread = false;
        double total = 0;
        long expires = Long.MAX_VALUE;
        long age = settings.get(SackContents.STALE_HOURS) * 3600000;
        String source = settings.get(CityProject.PRICE);
        for (var entry : project.costs().entrySet()) {
            String name = entry.getKey();
            var resolved = prices.idForName(name);
            var sack = sacks == null ? null : resolved.flatMap(sacks::forItem)
                    .or(() -> sacks.forName(name)).orElse(null);
            String id = resolved.orElseGet(() -> sack == null ? null : sack.itemId().orElse(null));
            long need = entry.getValue();
            boolean stale = spent.contains(name);
            if (inventory != null && !stale) {
                for (var item : inventory.values()) {
                    if (id == null ? name.equalsIgnoreCase(item.name()) : id.equals(item.id())) need -= item.count();
                }
            }
            boolean exact = !stale && sack != null && sack.exact() && sack.amount() >= 0 && sack.readMillis() >= 0
                    && sack.readMillis() <= now && now - sack.readMillis() < age;
            if (exact) {
                expires = Math.min(expires, sack.readMillis() + age);
                need -= sack.amount();
            }
            if (need <= 0) {
                ready++;
                continue;
            }
            addName(rows, name);
            if (!exact || inventory == null) {
                uncertain = true;
                unread = true;
                rows.add(Ui.line("Up to ×" + need));
                continue;
            }
            missing += need;
            double unit = id == null ? 0 : switch (source) {
                case "order" -> prices.bazaarSell(id).orElse(0);
                case "bin" -> prices.lowestBin(id).orElse(0);
                default -> prices.bazaarBuy(id).orElse(0);
            };
            double cost = unit * need;
            if (cost > 0 && Double.isFinite(cost)) {
                total += cost;
                String sum = Format.shortNumber(cost);
                if (Long.toString(need).length() + sum.length() <= 13) rows.add(Ui.row("×" + need, sum));
                else {
                    rows.add(Ui.line("×" + need));
                    rows.add(Ui.row("Cost", sum));
                }
            } else {
                unknownPrice = true;
                rows.add(Ui.line("×" + need));
            }
            // ShoppingList subtracts inventory and sacks itself.
            if (id != null) targets.put(id, entry.getValue());
        }
        if (ready > 0) rows.add(Ui.hint(ready + " ready"));
        // One hint says why the total is only a minimum.
        if (!rows.isEmpty() && uncertain) rows.add(Ui.hint(unread ? "Sacks not read" : "List incomplete"));
        if (total > 0) rows.add(Ui.row("Total", Format.shortNumber(total) + (uncertain || unknownPrice ? "+" : "")));
        else if (unknownPrice) rows.add(Ui.hint("No prices"));
        String before = settings.get(ShoppingList.ITEMS);
        String after = identified && settings.get(Setting.toggle("items.shopping_list.enabled", true))
                ? append(before, targets, prices) : before;
        Element button = null;
        if (!before.equals(after)) {
            button = Ui.header("+ Shopping list");
            rows.add(button);
        }
        String title = missing == 0 ? "City Project" : switch (source) {
            case "order" -> "Buy order";
            case "bin" -> "Lowest BIN";
            default -> "Instant buy";
        };
        return new CityProjectPanel(rows.isEmpty() ? Element.EMPTY : Ui.card(Ui.header(title), rows),
                uncertain || rows.isEmpty() ? null : missing, expires, button, before, after);
    }

    private static void addName(List<Element> rows, String name) {
        while (name.length() > 15) {
            int end = name.lastIndexOf(' ', 15);
            if (end <= 0) end = 15;
            rows.add(Ui.line(name.substring(0, end)));
            name = name.substring(end).stripLeading();
        }
        rows.add(Ui.line(name));
    }

    private static String append(String text, Map<String, Long> targets, Prices prices) {
        if (targets.isEmpty()) return text;
        var pins = PinList.parse(text).pins();
        for (var pin : pins) {
            targets.remove(prices.idForName(pin.query()).orElseGet(() -> ShoppingListBook.keyOf(pin.query())));
        }
        if (pins.size() + targets.size() > 12) return text;
        var out = new StringJoiner("; ");
        if (!text.isBlank()) out.add(text);
        targets.forEach((id, goal) -> out.add(ShoppingListBook.targetKey(id) + ":" + goal));
        return out.toString();
    }
}
