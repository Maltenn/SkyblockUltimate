package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.features.items.AccessoryPatterns.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.*;

final class AccessoryBag {
    /** @param plain takes an enrichment (Legendary and Mythic do) and has none */
    record Owned(int slot, String id, Optional<Rarity> rarity, boolean recomb, int mp, boolean estimated, String hint,
                 boolean plain) {
        Owned(int slot, String id, Optional<Rarity> rarity, boolean recomb, int mp, boolean estimated, String hint) {
            this(slot, id, rarity, recomb, mp, estimated, hint, false);
        }
    }
    record Missing(int slot, String name, String id, String stage, String howTo) {}
    record Slots(int used, int total) {
        int free() { return Math.max(0, total - used); }
    }
    record Page(List<Owned> owned, List<Missing> missing, Optional<Slots> slots, int page, int pages, String sort) {}

    private AccessoryBag() {}

    static Page read(Menu menu, MenuContents contents, Prices prices) {
        var byId = new HashMap<String, Queue<SkyblockItem>>();
        for (var item : contents.items()) byId.computeIfAbsent(item.id(), k -> new ArrayDeque<>()).add(item);
        var owned = new ArrayList<Owned>();
        var missing = new ArrayList<Missing>();
        Optional<Slots> slots = Optional.empty();
        String sort = "";
        for (var slot : menu.items()) {
            var queue = byId.get(slot.skyblockId().orElse(""));
            var stack = queue == null ? null : queue.poll();
            if (slot.slot() >= 9 && slot.slot() <= 44) {
                if (stack != null) owned.add(owned(slot.slot(), stack));
                else if (missing(slot)) {
                    String stage = "";
                    var how = new StringJoiner(" ");
                    for (String line : slot.lore()) {
                        var match = STAGE.compiled().matcher(clean(line));
                        if (match.matches()) stage = match.group("stage");
                        else how.add(line);
                    }
                    missing.add(new Missing(slot.slot(), slot.name(), prices.idForName(slot.name()).orElse(""),
                            stage, clean(how.toString())));
                }
            } else if (ROOM_BUTTON.compiled().matcher(clean(slot.name())).matches()) {
                for (String line : slot.lore()) {
                    var match = SLOTS.compiled().matcher(clean(line));
                    if (match.matches()) slots = Optional.of(new Slots(number(match.group("used")), number(match.group("total"))));
                }
            } else if (SORT_BUTTON.compiled().matcher(clean(slot.name())).matches()) {
                for (String line : slot.lore()) {
                    var match = SORT.compiled().matcher(clean(line));
                    if (match.matches()) sort = match.group("sort");
                }
            }
        }
        int page = 1;
        int pages = 1;
        var detail = PAGE.compiled().matcher(menu.titleDetail().orElse("").strip());
        if (detail.matches()) {
            page = number(detail.group("page"));
            pages = Math.max(page, number(detail.group("pages")));
        }
        return new Page(List.copyOf(owned), List.copyOf(missing), slots, page, pages, sort);
    }

    /** Source: Skyblocker AccessoriesHelper.java (grey dye in the bag is a missing accessory); OBSERVED */
    private static boolean missing(MenuItem slot) {
        return slot.itemId().equals("minecraft:gray_dye") && slot.skyblockId().isEmpty() && !slot.name().isBlank();
    }

    private static int number(String s) { return Integer.parseInt(s.replace(",", "")); }

    private static Owned owned(int slot, SkyblockItem item) {
        int mp = -1;
        boolean inside = false;
        // Its own line says so since patch 0.27.3; the old attribute alone would miss an enrichment made after it.
        boolean enriched = !item.attribute("talisman_enrichment").isEmpty();
        var hint = new StringJoiner(" ");
        // MenuItem cleaning strips trailing spaces, including the entire separator.
        for (String raw : item.lore()) {
            if (SPACER.compiled().matcher(raw).matches()) {
                inside = true;
                continue;
            }
            String line = clean(raw);
            if (CLICK.compiled().matcher(line).matches()) break;
            if (inside) hint.add(line);
            enriched |= ENRICHED.compiled().matcher(line).matches();
            var power = POWER.compiled().matcher(line);
            if (power.matches()) mp = number(power.group("mp"));
        }
        int value = mp >= 0 ? mp : item.rarity().map(r -> AccessoryPower.of(r, item.id()).orElse(0)).orElse(0);
        return new Owned(slot, item.id(), item.rarity(), item.recombobulated(), value, mp < 0, clean(hint.toString()),
                item.rarity().filter(r -> r == Rarity.LEGENDARY || r == Rarity.MYTHIC).isPresent()
                        && !item.id().equals("RIFT_PRISM") && !enriched);
    }

    static String clean(String text) {
        var out = new StringBuilder();
        boolean space = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (Character.getType(ch) == Character.PRIVATE_USE) continue;
            if (Character.isWhitespace(ch)) space = !out.isEmpty();
            else {
                if (space) out.append(' ');
                out.append(ch);
                space = false;
            }
        }
        return out.toString();
    }
}
