package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BestiaryPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.regex.Matcher;

record BestiaryPage(Kind kind, List<Family> families, List<Area> areas, OptionalInt milestone,
                    boolean progressHidden, List<String> variants, Map<Integer, String> slots) {
    enum Kind { AREAS, FAMILIES, VARIANTS }
    record Area(String name, OptionalLong found, OptionalLong completed, long total) {}
    private record Fraction(BestiaryNumber.Amount current, BestiaryNumber.Amount needed) {
        boolean exact() {
            return current.exact() && needed.exact();
        }
    }

    static Optional<BestiaryPage> read(Menu menu, long now) {
        String title = menu.title().strip();
        var match = TITLE.compiled().matcher(title);
        boolean named = match.matches();
        if (!named && !SEARCH.compiled().matcher(title).matches()) return Optional.empty();
        boolean evidence = named && "Bestiary".equals(match.group("parent"));
        String category = named && match.group("category") != null ? match.group("category") : "";
        if (menu.items().isEmpty() && !evidence) return Optional.empty();
        var variant = VARIANT.compiled().matcher("");
        var variantNames = new LinkedHashSet<String>();
        for (MenuItem item : menu.items()) {
            if (variant.reset(item.name()).matches()) variantNames.add(variant.group("name").strip());
        }
        boolean variants = !variantNames.isEmpty();
        var ms = MILESTONE.compiled().matcher("");
        var patterns = new LoreMatchers();
        var families = new ArrayList<Family>();
        var slots = new HashMap<Integer, String>();
        var areas = new ArrayList<Area>();
        var milestone = OptionalInt.empty();
        boolean hidden = false;
        for (MenuItem item : menu.items()) {
            if (ms.reset(item.name()).matches()) {
                milestone = BestiaryNumber.tier(ms.group("milestone"));
                continue;
            }
            try {
                var lore = new Lore();
                lore.read(item.lore(), patterns);
                evidence |= lore.evidence;
                hidden |= lore.hidden;
                if (lore.area) {
                    areas.add(new Area(item.name(), lore.found, lore.completed, lore.total));
                } else {
                    if (variants && item.slot() != 4) continue;
                    if (!variants && item.slot() == 4 && !category.isEmpty() && !lore.evidence) continue;
                    lore.family(item.name(), variants ? "" : category, now).ifPresent(family -> {
                        families.add(family);
                        slots.put(item.slot(), family.key());
                    });
                }
            } catch (ArithmeticException | IllegalArgumentException ignored) {
                // A malformed amount or numeral cannot invalidate the other slots.
            }
        }
        if (!evidence) return Optional.empty();
        Kind kind = variants ? Kind.VARIANTS : families.isEmpty() && (!areas.isEmpty() || title.equals("Bestiary"))
                ? Kind.AREAS : Kind.FAMILIES;
        return Optional.of(new BestiaryPage(kind, List.copyOf(families), List.copyOf(areas), milestone, hidden,
                List.copyOf(variantNames), Map.copyOf(slots)));
    }

    // One set per menu read. A new page picks up pattern overrides and retains no previous lore.
    private static final class LoreMatchers {
        final Matcher counts = FAMILIES.compiled().matcher("");
        final Matcher progress = NEXT.compiled().matcher("");
        final Matcher all = OVERALL.compiled().matcher("");
        final Matcher count = KILLS.compiled().matcher("");
        final Matcher limit = CAP.compiled().matcher("");
        final Matcher bonus = MAGIC_FIND.compiled().matcher("");
        final Matcher locked = LOCKED.compiled().matcher("");
        final Matcher hidden = HIDDEN.compiled().matcher("");
    }

    private static final class Lore {
        private boolean evidence, area, hidden, locked, max, overall, exact = true;
        private OptionalLong found = OptionalLong.empty();
        private OptionalLong completed = OptionalLong.empty();
        private long total = -1;
        private long rounding;
        private long kills = -1;
        private Fraction next, full;
        private OptionalInt goal = OptionalInt.empty();
        private OptionalInt cap = OptionalInt.empty();
        private OptionalLong magic = OptionalLong.empty();

        void read(List<String> lines, LoreMatchers p) {
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i).strip();
                if (p.counts.reset(line).matches()) {
                    evidence = area = true;
                    var f = fraction(p.counts.group("count") == null ? following(lines, i) : p.counts.group("count"));
                    if (f != null) {
                        total = f.needed.value();
                        if (p.counts.group("kind").equals("Found")) found = OptionalLong.of(f.current.value());
                        else completed = OptionalLong.of(f.current.value());
                    }
                } else if (p.progress.reset(line).matches()) {
                    goal = OptionalInt.of(BestiaryNumber.tier(p.progress.group("tier"))
                            .orElseThrow(IllegalArgumentException::new));
                    evidence = true;
                    String after = following(lines, i);
                    next = fraction(after);
                    if (next != null) rounding = BestiaryNumber.rounding(after.substring(0, after.indexOf('/')));
                } else if (p.all.reset(line).matches()) {
                    overall = true;
                    full = fraction(following(lines, i));
                    max = p.all.group("max") != null && Double.parseDouble(p.all.group("percent").replace("%", "")) == 100;
                } else if (p.count.reset(line).matches()) {
                    evidence = true;
                    var n = BestiaryNumber.amount(p.count.group("kills"));
                    kills = n.value();
                    exact &= n.exact();
                } else if (p.locked.reset(line).matches()) {
                    evidence = locked = true;
                } else if (p.hidden.reset(line).matches()) {
                    hidden = true;
                } else if (p.limit.reset(line).matches()) {
                    cap = BestiaryNumber.tier(p.limit.group("tier"));
                } else if (p.bonus.reset(line).matches()) {
                    var n = BestiaryNumber.amount(p.bonus.group("amount"));
                    magic = OptionalLong.of(n.value());
                    exact &= n.exact();
                }
            }
        }

        // The bar has struck-through spaces before its count. Only the last word matters.
        private static String following(List<String> lines, int i) {
            if (i + 1 == lines.size()) return "";
            String line = lines.get(i + 1).strip();
            return line.substring(line.lastIndexOf(' ') + 1);
        }

        private static Fraction fraction(String line) {
            var m = FRACTION.compiled().matcher(line);
            if (!m.matches()) return null;
            return new Fraction(BestiaryNumber.amount(m.group("current")), BestiaryNumber.amount(m.group("needed")));
        }

        Optional<Family> family(String label, String category, long now) {
            var m = FAMILY.compiled().matcher(label);
            if (!(evidence || overall) || !m.matches() || VARIANT.compiled().matcher(label).matches()
                    || label.equals(category) && !evidence) return Optional.empty();
            String name = m.group("name").strip();
            if (Family.key(name).isEmpty()) return Optional.empty();
            OptionalInt tier = BestiaryNumber.tier(m.group("tier"));
            if (tier.isEmpty() && m.group("tier") != null) return Optional.empty();
            if (tier.isEmpty() && !locked) tier = OptionalInt.of(Math.max(0, goal.orElse(1) - 1));
            OptionalLong nextAt = OptionalLong.empty();
            OptionalLong maxAt = OptionalLong.empty();
            if (full != null) {
                if (kills < 0) {
                    kills = full.current.value();
                    exact &= full.current.exact();
                }
                maxAt = OptionalLong.of(full.needed.value());
                exact &= full.needed.exact();
                max |= kills >= full.needed.value();
            }
            if (next != null) {
                long current = next.current.value();
                if (kills < 0 && tier.orElse(-1) == 0) {
                    kills = current;
                    exact &= next.current.exact();
                }
                if (kills >= 0) {
                    long left = Math.max(0, next.needed.value() - current);
                    boolean cumulative = current == kills || (!next.current.exact()
                            && Math.abs(current - kills) <= rounding);
                    nextAt = OptionalLong.of(cumulative ? next.needed.value() : Math.addExact(kills, left));
                    exact &= next.needed.exact() && (cumulative || next.current.exact());
                }
            }
            return Optional.of(new Family(Family.key(name), name, category, tier, kills, exact,
                    nextAt, maxAt, cap, magic, max, locked, now));
        }
    }
}
