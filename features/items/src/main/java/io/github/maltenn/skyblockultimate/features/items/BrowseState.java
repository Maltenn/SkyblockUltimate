package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.item.SlotDecoration;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.AuctionBrowserPatterns.*;

record BrowseState(Key key, int page, int pages, Map<String, Integer> controls) {
    record Key(String category, String sort, String tier, String bin, String search) {
        boolean filtered() {
            return !sort.equals("Highest Price") || !tier.equals("No filter")
                    || !bin.equals("Show All") || !search.isEmpty();
        }
    }

    static BrowseState read(Menu menu) {
        var controls = new HashMap<String, Integer>();
        var choices = new HashMap<String, String>();
        int page = 1, pages = 1;
        var title = AuctionComparePatterns.SEARCH_TITLE.compiled().matcher(menu.title());
        String search = title.matches() ? title.group("term") : "";
        String category = "";
        for (var item : menu.items()) {
            if (item.skyblockId().isPresent()) continue;
            String name = item.name().strip();
            var lore = item.lore();
            if (CONTROL.compiled().matcher(name).matches()) {
                controls.put(name, item.slot());
                for (String raw : lore) {
                    String line = raw.strip();
                    var selected = SELECTED.compiled().matcher(line);
                    if (selected.matches()) choices.put(name, selected.group("option"));
                    if (MORE.compiled().matcher(line).matches()) choices.putIfAbsent(name, "?");
                    var term = FILTERED.compiled().matcher(line);
                    if (name.equals("Search") && term.matches() && !term.group("term").isBlank()) {
                        search = term.group("term").strip();
                    }
                }
            } else if (!lore.isEmpty() && ItemPatterns.NAVIGATION.compiled().matcher(name).matches()) {
                var arrow = PAGE.compiled().matcher(lore.getFirst().strip());
                if (arrow.matches()) {
                    try {
                        int current = Integer.parseInt(arrow.group("page").replace(",", ""));
                        int total = Integer.parseInt(arrow.group("pages").replace(",", ""));
                        if (current > 0 && current <= total) {
                            page = current;
                            pages = total;
                        }
                    } catch (NumberFormatException ignored) { /* malformed arrow */ }
                }
            } else if (!lore.isEmpty()) {
                var tab = CATEGORY.compiled().matcher(lore.getLast().strip());
                if (tab.matches() && tab.group("active") != null) category = name;
            }
        }
        return new BrowseState(new Key(category, choices.getOrDefault("Sort", "Highest Price"),
                choices.getOrDefault("Item Tier", controls.containsKey("Item Tier") ? "?" : "No filter"),
                choices.getOrDefault("BIN Filter", "Show All"), search), page, pages, Map.copyOf(controls));
    }

    Map<Integer, SlotDecoration> labels(boolean labels, boolean suggest) {
        Map<Integer, SlotDecoration> result = new HashMap<>();
        controls.forEach((name, slot) -> {
            String text = !labels ? "" : switch (name) {
                case "Sort" -> switch (key.sort) {
                    case "Highest Price" -> "High";
                    case "Lowest Price" -> "Low";
                    case "Ending soon" -> "Soon";
                    case "Random" -> "Rand";
                    default -> "";
                };
                case "Item Tier" -> switch (key.tier) {
                    case "No filter" -> "All";
                    case "Mythic" -> "Myth";
                    case "Rare" -> "Rare";
                    default -> key.tier.substring(0, Math.min(3, key.tier.length()));
                };
                case "BIN Filter" -> switch (key.bin) {
                    case "BIN Only" -> "BIN";
                    case "Auctions Only" -> "Auc";
                    default -> "All";
                };
                default -> "";
            };
            boolean tint = labels && name.equals("Reset Settings") && key.filtered()
                    || suggest && name.equals("Sort") && key.sort.equals("Highest Price");
            if (tint || !text.isEmpty()) result.put(slot, new SlotDecoration(
                    text.isEmpty() ? Optional.empty() : Optional.of(text), 0xFFFFFF,
                    tint ? OptionalInt.of(0x405491FF) : OptionalInt.empty()));
        });
        return result;
    }
}
