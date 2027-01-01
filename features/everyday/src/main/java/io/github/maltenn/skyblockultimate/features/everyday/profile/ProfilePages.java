package io.github.maltenn.skyblockultimate.features.everyday.profile;

import static io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.Page.*;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.*;
import java.util.*;

final class ProfilePages {
    static Set<Page> known(ProfileSheet sheet) {
        return known(sheet.rows(), sheet.worth(), sheet.mode());
    }

    static Set<Page> known(Map<String, Row> rows, long worth, String mode) {
        Set<Page> pages = EnumSet.noneOf(Page.class);
        for (Row row : rows.values()) pages.add(row.page());
        if (!pages.isEmpty() || worth > 0 || !mode.isEmpty()) pages.add(OVERVIEW);
        return pages;
    }

    static String title(Page page) {
        if (page == NETWORTH) return "Net worth";
        return page.name().charAt(0) + page.name().substring(1).toLowerCase(Locale.ROOT);
    }

    static String seen(long now, long time, String source) {
        return "Seen " + ago(now, time) + " · " + source;
    }

    private static String ago(long now, long time) {
        long s = Math.max(0, (now - time) / 1000);
        return SkyblockCalendar.rough(s) + " ago";
    }

    static MenuItem item(int slot, String icon, String name, String... lines) {
        return new MenuItem(slot, ProfileIcons.id(icon), Optional.empty(), 1, name, List.of(lines));
    }

    static List<MenuItem> render(ProfileSheet sheet, List<ProfileSheet> profiles, Page page, long now) {
        return render(sheet, profiles, page, now, null, Map.of());
    }

    static List<MenuItem> render(ProfileSheet sheet, List<ProfileSheet> profiles, Page page, long now, NetWorthTracker net,
                                 Map<String, String> others) {
        String own = sheet.label(others.getOrDefault(sheet.key(), ""));
        var items = new ArrayList<MenuItem>();
        if (net != null) items.add(new MenuItem(8, ProfileIcons.id("networth"), Optional.empty(), 1,
                title(NETWORTH), List.of(), page == NETWORTH));
        for (Page tab : known(sheet)) {
            items.add(new MenuItem(tab.slot(), ProfileIcons.id(tab.name()), Optional.empty(), 1,
                    title(tab), List.of(), tab == page));
        }
        items.add(item(7, "head", "Profiles", own));
        items.add(item(45, "back", "Back"));
        items.add(item(49, "close", "Close"));
        if (page == NETWORTH && net != null) {
            breakdown(items, net, now);
            return items;
        }
        int slot = 9;
        if (page == PROFILES) {
            for (var profile : profiles) {
                var level = profile.rows().get("skyblock.level");
                var lore = new ArrayList<String>();
                if (level != null) lore.add(level.name());
                lore.add(seen(now, profile.seen(), "Profile"));
                items.add(item(slot++, "head", profile.label(others.getOrDefault(profile.key(), "")), lore.toArray(String[]::new)));
            }
            return items;
        }
        if (page == OVERVIEW) {
            items.add(item(slot++, "head", own, seen(now, sheet.seen(), "Profile")));
            var avg = SkillReaders.average(sheet.skills());
            if (avg.isPresent() && avg.getAsDouble() > 0) {
                items.add(item(slot++, "skills", String.format(Locale.ROOT, "Skill average %.2f", avg.getAsDouble()),
                        seen(now, sheet.seen(), "Skills")));
            }
            if (sheet.worth() > 0) items.add(item(slot++, "worth", "Items with a price · " + coins(sheet.worth()),
                    seen(now, sheet.seen(), "Known prices")));
        }
        var entries = sheet.rows().entrySet().stream().filter(e -> e.getValue().page() == page)
                .sorted(Map.Entry.comparingByKey()).toList();
        for (var entry : entries) {
            var r = entry.getValue();
            int index = slot++;
            if (page == INVENTORY) {
                int original = Integer.parseInt(entry.getKey());
                index = original < 9 ? original + 36 : original;
            }
            var lore = new ArrayList<>(r.lore());
            if (r.worth() > 0) lore.add(coins(r.worth()));
            lore.add(r.seen() == 0 ? r.source() : seen(now, r.seen(), r.source()));
            items.add(new MenuItem(index, ProfileIcons.id(r.icon()), ProfileIcons.skyblock(r.icon()), r.count(), r.name(), lore));
        }
        return items;
    }

    static String shortCoins(long amount) {
        long unit = 1;
        int i = 0;
        // Two decimals, halves up: from 999.995 on it is the next unit.
        while (amount / (double) unit >= 999.995 && i < 4) {
            unit *= 1000;
            i++;
        }
        if (unit == 1) return Long.toString(amount);
        return java.math.BigDecimal.valueOf(amount, 3 * i).setScale(2, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString() + "kMBT".charAt(i - 1);
    }

    private static String age(NetWorthTracker net, long now, NetWorth.Part part) {
        boolean stale = now - part.seen() > net.settings.get(ProfileViewer.STALE) * 3600000L;
        return (stale ? "⚠ " : "") + seen(now, part.seen(), part.category().label);
    }

    private static void breakdown(List<MenuItem> items, NetWorthTracker net, long now) {
        var sheet = net.sheet;
        int slot = 9;
        String mode = net.pricer.label();
        var oldest = sheet.parts().stream().min(Comparator.comparingLong(NetWorth.Part::seen)).orElseThrow();
        if (sheet.total() > 0) {
            var summary = new ArrayList<>(List.of(coins(sheet.total()), mode));
            if (net.pricer.upgrades()) summary.add("Upgrades count at estimated resale value.");
            summary.add("Oldest: " + oldest.category().label + ", " + ago(now, oldest.seen()));
            items.add(item(slot++, "networth", "Net worth · " + shortCoins(sheet.total()), summary.toArray(String[]::new)));
        }
        if (sheet.sellable() > 0) items.add(item(slot++, "worth", "Sellable · " + shortCoins(sheet.sellable()), mode));
        if (sheet.soulbound() > 0) items.add(item(slot++, "gear", "Soulbound · " + shortCoins(sheet.soulbound()),
                net.settings.get(ProfileViewer.SOULBOUND) ? "Included" : "Excluded", mode));
        var unseen = EnumSet.allOf(NetWorth.Category.class);
        if (!net.settings.get(ProfileViewer.CHESTS)) unseen.remove(NetWorth.Category.ISLAND_CHESTS);
        var missing = new ArrayList<String>();
        for (var part : sheet.parts()) {
            var category = part.category();
            unseen.remove(category);
            String parts = "No price for " + part.missingParts() + (part.missingParts() == 1 ? " upgrade part" : " upgrade parts");
            if (part.value() <= 0) {
                if (part.missingParts() > 0) missing.add(category.label + " · " + parts);
                if (part.unpriced() > 0) missing.add(category.label + " · " + part.unpriced() + " without a price");
                continue;
            }
            var lines = new ArrayList<String>();
            if (part.upgrades() > 0) lines.add("Upgrades " + shortCoins(part.upgrades()));
            if (part.missingParts() > 0) lines.add(parts);
            for (var rated : part.top()) {
                lines.add(net.name(rated.stack()) + " · " + shortCoins(rated.value())
                        + (rated.stack().soulbound() ? " · Soulbound" : "")
                        + (category == NetWorth.Category.ISLAND_CHESTS ? " / " + ago(now, net.chestSeen(rated.stack())) : ""));
            }
            if (part.unpriced() > 0) lines.add(part.unpriced() + " without a price");
            if (category == NetWorth.Category.MUSEUM && !net.settings.get(ProfileViewer.MUSEUM)) lines.add("Excluded");
            lines.add(switch (category) {
                case MUSEUM -> "Estimate from base prices";
                case SHARDS -> "Priced as in the Hunting Box";
                case STORAGE -> part.lumpOnly() ? "Estimate from base prices" : mode;
                case BANK, PURSE -> "Coins";
                default -> mode;
            });
            if (category == NetWorth.Category.ISLAND_CHESTS) lines.add("Shared with your co-op, like the bank.");
            if (category == NetWorth.Category.ISLAND_CHESTS || category == NetWorth.Category.STORAGE)
                lines.add("Moved stacks can count twice until you reopen both places.");
            lines.add(age(net, now, part));
            String prefix = category == NetWorth.Category.BANK ? "≈" : "";
            items.add(item(slot++, category.name(), category.label + " · " + prefix + shortCoins(part.value()),
                    lines.toArray(String[]::new)));
        }
        if (!missing.isEmpty()) items.add(item(slot++, "inventory", "Missing prices", missing.toArray(String[]::new)));
        if (!unseen.isEmpty()) {
            var labels = unseen.stream().map(c -> c.label).toList();
            var hints = new ArrayList<String>();
            for (int i = 0; i < labels.size(); i += 3)
                hints.add(String.join(", ", labels.subList(i, Math.min(i + 3, labels.size()))));
            hints.add("Open /wardrobe, /pets, /accessories, /equipment or /quiver");
            hints.add("Check sacks, storage, museum and the tab list");
            String title = labels.size() <= 3 ? "Not seen yet: " + hints.removeFirst() : "Not seen yet";
            items.add(item(slot, "overview", title, hints.toArray(String[]::new)));
        }
    }

    static String coins(long value) { return String.format(Locale.US, "%,d coins", value); }
}
