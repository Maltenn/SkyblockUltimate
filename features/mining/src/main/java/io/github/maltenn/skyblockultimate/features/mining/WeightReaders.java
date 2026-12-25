package io.github.maltenn.skyblockultimate.features.mining;

import static io.github.maltenn.skyblockultimate.features.mining.MiningWeightPatterns.*;
import static io.github.maltenn.skyblockultimate.features.mining.WeightInputs.State.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.skyblock.SkillXpGained;
import io.github.maltenn.skyblockultimate.features.mining.WeightInputs.Reading;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

final class WeightReaders {
    private static final Set<String> COLLECTIONS = WeightCosts.DEFAULT.rows().stream()
            .filter(r -> r.group().equals("collection")).map(WeightCosts.Row::id).collect(Collectors.toSet());

    // One matcher per expression for a whole page.
    private final LineMatcher skill = new LineMatcher(SKILL);
    private final LineMatcher max = new LineMatcher(MAX);
    private final LineMatcher reached = new LineMatcher(REACHED);
    private final LineMatcher counter = new LineMatcher(COUNTER);
    private final LineMatcher coopHeader = new LineMatcher(COOP);
    private final LineMatcher exact = new LineMatcher(TOTAL);
    private final LineMatcher contributor = new LineMatcher(MEMBER);

    private WeightReaders() {}

    static Optional<Reading> xp(SkillXpGained event, int level, long now) {
        if (!event.skill().equals("Mining")) return Optional.empty();
        if (event.progress().isPresent() && event.needed().isPresent()) {
            double needed = event.needed().getAsDouble();
            long progress = (long) event.progress().getAsDouble();
            if (needed == 0 && progress >= SkillCurve.cumulative(60)) {
                return Optional.of(new Reading(progress, KNOWN, now));
            }
            // The event expands suffixes. Allow half a tenth of a million on compact levels.
            int next = SkillCurve.levelForNeeded(needed, needed >= 1e6 && needed % 100000 == 0 ? 50000 : 0.5);
            if (next > 0) return Optional.of(new Reading(SkillCurve.cumulative(next - 1) + progress, KNOWN, now));
        } else if (event.percent().isPresent() && level >= 0 && level < 60) {
            int start = SkillCurve.cumulative(level);
            int span = SkillCurve.cumulative(level + 1) - start;
            return Optional.of(new Reading(start + (long) (span * event.percent().getAsDouble() / 100), APPROX, now));
        }
        return Optional.empty();
    }

    static Map<String, Reading> menu(Menu menu, String player, long now) {
        Map<String, Reading> updates = new HashMap<>();
        var lines = new WeightReaders();
        switch (menu.type()) {
            case "your_skills" -> menu.items().forEach(item -> lines.skill(item, now, updates));
            case "collection_category" -> menu.items().forEach(item -> lines.collection(item, player, now, updates));
            case "collection" -> menu.item(4).ifPresent(item -> lines.collection(item, player, now, updates));
            default -> { }
        }
        return updates;
    }

    private void skill(MenuItem item, long now, Map<String, Reading> out) {
        var name = skill.match(item.name());
        if (name == null) return;
        int level = level(name.group("level"));
        if (level > 60) return;
        out.put("level", new Reading(level, KNOWN, now));
        boolean maxed = false;
        for (String line : item.lore()) {
            if (max.matches(line)) {
                out.remove("xp");
                maxed = true;
                continue;
            }
            if (maxed) {
                // The line under it is all the XP of the skill, not the XP since the last level.
                var all = reached.match(line);
                if (all == null) return;
                MiningTab.number(all.group("total")).ifPresent(amount -> out.put("xp", new Reading(amount, KNOWN, now)));
                return;
            }
            var progress = counter.match(line);
            if (progress != null) {
                String have = progress.group("have");
                int dot = have.indexOf('.');
                MiningTab.number(dot < 0 ? have : have.substring(0, dot)).ifPresent(amount ->
                        out.put("xp", new Reading(SkillCurve.cumulative(level) + amount, KNOWN, now)));
            }
        }
    }

    private static int level(String raw) {
        if (Character.isDigit(raw.charAt(0))) return Integer.parseInt(raw);
        int total = 0;
        int previous = 0;
        for (char c : raw.toCharArray()) {
            int value = switch (c) {
                case 'L' -> 50;
                case 'X' -> 10;
                case 'V' -> 5;
                default -> 1;
            };
            total += value - (value > previous ? 2 * previous : 0);
            previous = value;
        }
        return total;
    }

    private void collection(MenuItem item, String player, long now, Map<String, Reading> out) {
        String id = item.skyblockId().orElse("");
        if (!COLLECTIONS.contains(id)) return;
        Reading total = null;
        Reading own = null;
        boolean coop = false;
        boolean others = false;
        long sum = 0;
        boolean rounded = false;
        boolean members = false;
        for (String line : item.lore()) {
            if (coopHeader.matches(line)) {
                coop = true;
                continue;
            }
            var collected = exact.match(line);
            var progress = collected == null && total == null ? counter.match(line) : null;
            if (collected != null) {
                total = new Reading(MiningTab.number(collected.group("amount")).orElseThrow(), KNOWN, now);
            } else if (progress != null) {
                total = new Reading(MiningTab.number(progress.group("have")).orElseThrow(), KNOWN, now);
            } else if (coop) {
                var member = contributor.match(line);
                if (member == null) continue;
                String raw = member.group("amount");
                boolean shortForm = Character.isLetter(raw.charAt(raw.length() - 1));
                long amount = MiningTab.number(raw).orElseThrow();
                members = true;
                sum += amount;
                rounded |= shortForm;
                if (member.group("name").equalsIgnoreCase(player)) {
                    own = new Reading(amount, shortForm ? APPROX : KNOWN, now);
                } else if (amount > 0) others = true;
            }
        }
        if (total == null && members) total = new Reading(sum, rounded ? APPROX : KNOWN, now);
        if (total != null) out.put("profile_" + id, total);
        if (!coop || (own != null && !others)) own = total;
        if (own != null) out.put(id, own);
        else if (coop) out.put(id, new Reading(0, MISSING, now));
    }
}
