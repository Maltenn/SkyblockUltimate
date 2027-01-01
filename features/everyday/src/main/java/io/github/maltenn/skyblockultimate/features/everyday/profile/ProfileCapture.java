package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.Page.*;

import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.item.PetSkills;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.*;
import java.util.*;

final class ProfileCapture {
    static final Map<String, String> HEADERS = Map.of(
            "skyblock.level", "SkyBlock level", "skyblock.purse", "Purse", "skyblock.bank", "Bank",
            "skyblock.bits", "Bits", "skyblock.gems", "Gems", "skyblock.fairy_souls", "Fairy souls",
            "skyblock.motes", "Motes");
    static final Map<String, String> WARDROBE_FIELDS = Map.of(
            "wardrobe.sets", "Sets", "wardrobe.value", "Equipped value", "wardrobe.worn_label", "Wearing",
            "accessory.magical_power", "Accessory power", "accessory.missing", "Missing", "accessory.free_slots", "Free slots");
    static final List<String> ARMOR = List.of("helmet", "chestplate", "leggings", "boots");
    static final List<String> EQUIPMENT = List.of("necklace", "cloak", "belt", "gloves");
    final Map<String, Row> rows;
    final Map<String, SkillReaders.Skill> skills;
    final Map<String, Object> facts = new HashMap<>();
    private final Prices prices;
    /** The carried items the rows show, by slot. Only an item that changed, or new prices, make a new row. */
    private final SkyblockItem[] carried = new SkyblockItem[36];
    private boolean carriedKnown;
    private long catalog;
    String mode;
    boolean dirty;

    ProfileCapture(ProfileSheet sheet, Prices prices) {
        this.prices = prices;
        rows = new HashMap<>(sheet.rows());
        skills = new HashMap<>(sheet.skills());
        mode = sheet.mode();
        sackTotal = sheet.sackTotal();
    }

    private void put(String id, Row row) {
        Row old = rows.get(id);
        if (row == null) {
            dirty |= rows.remove(id) != null;
            return;
        }
        if (old != null && old.name().equals(row.name()) && old.count() == row.count()
                && old.lore().equals(row.lore()) && old.icon().equals(row.icon())
                && old.source().equals(row.source()) && old.worth() == row.worth()) return;
        rows.put(id, row);
        dirty = true;
    }

    /** Replaces the pages other features saved. They change while those features run, so each opening reads them again. */
    void saved(Map<String, Row> pages) {
        dirty |= rows.entrySet().removeIf(e -> SavedPages.PAGES.contains(e.getValue().page()) && !pages.containsKey(e.getKey()));
        // A fresh look can confirm the very same counts. Keep the new observation time too.
        for (var entry : pages.entrySet()) {
            Row old = rows.put(entry.getKey(), entry.getValue());
            if (!entry.getValue().equals(old)) dirty = true;
        }
    }

    private static boolean known(Object value) {
        return value != null && !value.toString().isBlank() && !value.equals("Empty")
                && !value.toString().equals("0") && (!(value instanceof Number n) || n.doubleValue() > 0);
    }

    private String text(String key) {
        Object value = facts.get(key);
        return known(value) ? value.toString() : "";
    }

    void value(String id, Object value, long now) {
        String previous = id.equals("skill.last") ? text(id) : "";
        if (value == null) facts.remove(id);
        else facts.put(id, value);
        if (id.startsWith("pet.")) {
            pet(now);
            return;
        }
        if (id.startsWith("skill.")) {
            if (!previous.isEmpty() && !previous.equals(text("skill.last")) && skills.containsKey(previous)) {
                skill(skills.get(previous), rows.containsKey(previous) ? rows.get(previous).source() : "Action bar", now);
            }
            var active = skills.get(text("skill.last"));
            if (active != null) skill(active, rows.containsKey(active.name()) ? rows.get(active.name()).source() : "Action bar", now);
            return;
        }
        if (id.equals("skyblock.profile_mode")) {
            dirty |= !mode.equals(text(id));
            mode = text(id);
            return;
        }
        if (value == null) {
            if (id.startsWith("skyblock.armor_") || id.equals("skyblock.held_item")) put(id, null);
            return;
        }
        if (value instanceof SackStock stock) sacks(stock, now);
        else if (value instanceof SkyblockItem item) {
            String icon = id.startsWith("skyblock.armor_") ? id.substring(id.lastIndexOf('_') + 1) : item.type();
            put(id, stack(GEAR, item, icon, now, id.equals("skyblock.held_item") ? "Held item" : "Armor"));
        } else if (id.startsWith("items.equipment_")) {
            String type = id.substring("items.equipment_".length());
            String name = text(id);
            var known = prices.idForName(name);
            long worth = known.map(k -> Math.round(prices.worthOf(k).orElse(0))).orElse(0L);
            put(id, name.isEmpty() ? null : new Row(GEAR, name, ProfileIcons.of(known.orElse(""), type), 1, List.of(), worth, now, "Equipment"));
        } else if (id.startsWith("collection.")) {
            String filled = text("collection.filled"), size = text("collection.size");
            put("collection", filled.isEmpty() ? null : new Row(OVERVIEW, "Collection log " + filled
                    + (size.isEmpty() ? "" : "/" + size), "collection", 1, List.of(), 0, now, "Collection log"));
        } else if (!known(value)) put(id, null);
        else if (HEADERS.containsKey(id)) {
            put(id, new Row(OVERVIEW, HEADERS.get(id) + " " + value, id.equals("skyblock.level") ? "overview" : id.substring(9), 1, List.of(), 0, now,
                    switch (id) {
                        case "skyblock.level", "skyblock.bank", "skyblock.gems", "skyblock.fairy_souls" -> "Tab list";
                        default -> "Sidebar";
                    }));
        } else if (WARDROBE_FIELDS.containsKey(id)) {
            boolean accessory = id.startsWith("accessory.");
            long worth = id.equals("wardrobe.value") && value instanceof Number n ? n.longValue() : 0;
            put(id, new Row(WARDROBE, WARDROBE_FIELDS.get(id) + (worth == 0 ? " " + value : ""),
                    accessory ? "accessory" : "wardrobe", 1, List.of(), worth, now, accessory ? "Accessories" : "Wardrobe"));
        } else {
            boolean slayer = id.startsWith("slayer.");
            String type = id.substring(Math.max(id.lastIndexOf('.'), id.lastIndexOf('_')) + 1);
            put(id, new Row(COMBAT, Character.toUpperCase(type.charAt(0)) + type.substring(1)
                    + (slayer ? " Slayer " : " ") + value, type, 1, List.of(), 0, now, slayer ? "Slayer" : "Dungeons"));
        }
    }

    private void pet(long now) {
        String name = text("pet.name");
        var lore = new ArrayList<String>();
        for (String id : List.of("pet.level", "pet.rarity", "pet.item")) {
            if (!text(id).isEmpty()) lore.add((id.equals("pet.level") ? "Level " : "") + text(id));
        }
        put("pet", name.isEmpty() ? null : new Row(GEAR, name,
                ProfileIcons.of("PET:" + PetSkills.typeOf(name), "pet"), 1, lore, 0, now, "Pets"));
    }

    void equipment(Menu menu, long now) {
        for (var type : EQUIPMENT) {
            String key = "items.equipment_" + type;
            Row r = rows.get(key);
            if (r == null) continue;
            for (var item : menu.items()) {
                if (!r.name().equals(item.name()) || item.skyblockId().isEmpty()) continue;
                long worth = Math.round(prices.worthOf(item.skyblockId().get()).orElse(r.worth()));
                put(key, new Row(GEAR, r.name(),
                        ProfileIcons.of(item.skyblockId().get(), type), 1, item.lore(), worth, now, "Equipment"));
                break;
            }
        }
    }

    void skill(SkillReaders.Skill skill, String source, long now) {
        String name = skill.name();
        dirty |= !skill.equals(skills.put(name, skill));
        var lore = new ArrayList<String>();
        if (skill.max()) lore.add("MAX");
        else if (skill.percent() > 0) lore.add(String.format(Locale.ROOT, "%.2f%%", skill.percent()));
        if (name.equals(text("skill.last"))) {
            if (!text("skill.xp_per_hour").isEmpty()) lore.add(text("skill.xp_per_hour") + " XP/h");
            if (!text("skill.next_level_seconds").isEmpty()) lore.add(text("skill.next_level_seconds") + " s to next level");
        }
        put(name, skill.level() <= 0 && lore.isEmpty() ? null : new Row(SKILLS,
                name + (skill.level() > 0 ? " " + skill.level() : ""), name, 1, lore, 0, now, source));
    }

    private Row stack(Page page, SkyblockItem item, String icon, long now, String source) {
        return new Row(page, item.name(), ProfileIcons.of(item.iconId(), icon), Math.max(1, item.count()), item.lore(),
                Math.round(prices.worth(item).orElse(0) * item.count()), now, source);
    }

    void inventory(InventorySnapshot snapshot, long now) {
        if (catalog != prices.catalogVersion()) {
            catalog = prices.catalogVersion();
            carriedKnown = false;
        }
        for (int i = 0; i < carried.length; i++) {
            var item = snapshot.slots().get(i);
            if (carriedKnown && Objects.equals(item, carried[i])) continue;
            carried[i] = item;
            put(Integer.toString(i), item == null ? null : stack(INVENTORY, item, item.type(), now, "Inventory"));
        }
        carriedKnown = true;
    }

    /** The next inventory is priced again as a whole. */
    void repriced() { carriedKnown = false; }

    private void sacks(SackStock stock, long now) {
        var sorted = new ArrayList<Row>();
        long total = 0;
        for (var entry : stock.entries()) {
            if (entry.amount() <= 0) continue;
            var known = entry.itemId().or(() -> prices.idForName(entry.name()));
            long worth = known
                    .map(k -> Math.round(prices.worthOf(k).orElse(0) * entry.amount())).orElse(0L);
            total += worth;
            sorted.add(new Row(SACKS, entry.name() + " × " + (entry.exact() ? "" : "≈") + entry.amount(),
                    ProfileIcons.of(known.orElse(""), "sacks"), 1, List.of(), worth, entry.readMillis() > 0 ? entry.readMillis() : now, "Sacks"));
        }
        sorted.sort(Comparator.comparingLong(Row::worth).reversed().thenComparing(Row::name));
        for (int i = 0; i < 27; i++) put("sack" + (100 + i), i < sorted.size() ? sorted.get(i) : null);
        dirty |= total != sackTotal;
        sackTotal = total;
    }

    long sackTotal;

    /** What the profile is worth, as of the last {@link #sum}. */
    long total;

    /** Adds the rows up; nothing is new after it. */
    void sum() {
        long total = sackTotal, armor = 0, wardrobe = 0;
        int pricedArmor = 0;
        for (var entry : rows.entrySet()) {
            String id = entry.getKey();
            long worth = entry.getValue().worth();
            if (id.startsWith("skyblock.armor_") && worth > 0) {
                armor += worth;
                pricedArmor++;
            }
            if (id.equals("wardrobe.value")) wardrobe = worth;
            if (entry.getValue().page() == INVENTORY || id.startsWith("items.equipment_")) total += worth;
        }
        dirty = false;
        // wardrobe.value is the equipped set, already included when all four pieces are priced.
        this.total = total + (pricedArmor == 4 ? armor : Math.max(armor, wardrobe));
    }

    ProfileSheet build(ProfileSheet old, long now) {
        if (dirty) sum();
        return new ProfileSheet(1, old.key(), old.name(), mode, now, rows, skills, total, sackTotal);
    }
}
