package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightPatterns.*;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightInputs.State.*;
import static io.github.maltenn.skyblockultimate.features.garden.FarmWeightTable.*;
import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.features.garden.FarmWeightInputs.Reading;
import java.util.*;

final class FarmWeightReaders {
    static int level(SkillXpGained event) {
        if (!event.skill().equals("Farming") || event.progress().isEmpty() || event.needed().isEmpty()) return -1;
        double required = event.needed().getAsDouble();
        if (required == 0) return event.progress().getAsDouble() >= FarmingLevels.cumulative(60) ? 60 : -1;
        return FarmingLevels.level(required);
    }

    static Map<String, Reading> menu(Menu menu, String player, long now) {
        var out = new HashMap<String, Reading>();
        switch (menu.type()) {
            case "your_skills" -> {
                for (var item : menu.items()) {
                    var name = SKILL.compiled().matcher(item.name());
                    if (!name.matches()) continue;
                    int level = FarmingLevels.parse(name.group("level"));
                    if (level >= 0 && level <= 60) out.put("farming_level", new Reading(level, KNOWN, now, 0));
                }
            }
            case "collection_category" -> menu.items().forEach(i -> collection(i, true, player, now, out));
            case "collection" -> menu.item(4).ifPresent(i -> collection(i, false, player, now, out));
            case "crafted_minions" -> {
                for (var item : menu.items()) {
                    var name = MINION.compiled().matcher(item.name());
                    if (!name.matches()) continue;
                    for (var line : item.lore()) {
                        var tier = MINION_TIER.compiled().matcher(line.strip());
                        if (!tier.matches()) continue;
                        boolean crafted = tier.group("mark").equals("✔") && tier.group("tier").equals("XII");
                        out.put("minion." + name.group("name"), new Reading(crafted ? 1 : 0, APPROX, now, 0));
                        if (crafted) break;
                    }
                }
            }
            case "bestiary" -> {
                if (!FAMILY.compiled().matcher(menu.titleDetail().orElse("").strip()).matches()) break;
                for (var item : menu.items()) {
                    var pest = PEST.compiled().matcher(item.name());
                    if (!pest.matches() || !DEFAULT.pests().containsValue(pest.group("name"))) continue;
                    for (var line : item.lore()) {
                        var kills = KILLS.compiled().matcher(line.strip());
                        if (kills.matches()) out.put("pest." + pest.group("name"), number(kills.group("kills"), now));
                    }
                }
            }
            default -> {
                if (!ShopRead.ANITA_MENU.test(menu.title())) break;
                for (var item : menu.items()) {
                    if (!FortunePatterns.EXTRA.compiled().matcher(item.name()).matches()) continue;
                    var tier = FortuneRead.anita(item.lore());
                    if (tier == null) continue;
                    double ratio = tier.current() / tier.gain();
                    out.put("anita_tier", new Reading((long) ratio, ratio == (long) ratio ? KNOWN : APPROX, now, 0));
                }
            }
        }
        return out;
    }

    private static Reading number(String text, long now) {
        boolean shortForm = Character.isLetter(text.charAt(text.length() - 1));
        return new Reading(GardenTab.number(text).orElseThrow(), shortForm ? APPROX : KNOWN, now, 0);
    }

    private static void collection(MenuItem item, boolean category, String player, long now, Map<String, Reading> out) {
        String id = item.skyblockId().orElse("");
        if (!DEFAULT.crops().containsKey(id)) return;
        boolean coop = false;
        boolean other = false;
        Reading own = null, counter = null, total = null;
        for (String raw : item.lore()) {
            String line = raw.strip();
            var progress = COUNTER.compiled().matcher(line);
            var sum = TOTAL.compiled().matcher(line);
            if (progress.matches()) counter = number(progress.group("have"), now);
            else if (sum.matches()) total = number(sum.group("amount"), now);
            else if (COOP.compiled().matcher(line).matches()) coop = true;
            else if (coop) {
                var member = MEMBER.compiled().matcher(line);
                if (!member.matches()) continue;
                var amount = number(member.group("amount"), now);
                if (player.equalsIgnoreCase(member.group("name"))) own = amount;
                else if (amount.amount() > 0) other = true;
            }
        }
        Reading profile = total != null ? total : counter;
        if (profile != null) out.put("profile." + id, profile);
        if (!coop || category && counter != null) own = category && counter != null ? counter : profile;
        else if (own != null && !other && profile != null) own = profile;
        if (own != null) out.put(id, own);
        else if (coop) out.put(id, new Reading(0, MISSING, now, 0));
    }

    /** Accumulate page identities only for this visit. Unlisted minions become known zeros at the end. */
    static final class Visit {
        private int pages;
        private final Map<Integer, Map<String, Reading>> seen = new HashMap<>();

        Map<String, Reading> accept(Menu menu, Map<String, Reading> updates, long now) {
            String[] page = menu.titleDetail().orElse("1/1").split("/");
            if (page.length != 2) return updates;
            int count = Integer.parseInt(page[1]);
            if (count != pages) seen.clear();
            pages = count;
            seen.put(Integer.parseInt(page[0]), updates);
            if (seen.size() != pages) return updates;
            var all = new HashMap<String, Reading>();
            for (String name : MINIONS) all.put("minion." + name, new Reading(0, KNOWN, now, 0));
            for (var rows : seen.values()) rows.forEach((id, r) -> all.put(id, new Reading(r.amount(), KNOWN, now, 0)));
            return all;
        }
    }
}
