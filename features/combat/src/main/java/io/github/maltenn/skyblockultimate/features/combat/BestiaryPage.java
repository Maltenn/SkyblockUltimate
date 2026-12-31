package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.BestiaryPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

record BestiaryPage(Kind kind, List<Family> families, List<Area> areas, OptionalInt milestone, OptionalInt tiers,
                    boolean progressHidden, List<String> variants, Map<Integer, String> slots) {
    enum Kind { AREAS, FAMILIES, VARIANTS }
    record Area(String name, OptionalLong found, OptionalLong completed, long total) {}
    private record Fraction(BestiaryNumber.Amount current, BestiaryNumber.Amount needed) {
        boolean exact() {
            return current.exact() && needed.exact();
        }
    }

    static Optional<BestiaryPage> read(Menu menu, long now) {
        return new Reader().read(menu, now);
    }

    /**
     * Reads pages and remembers what each item said, since a page repaints with one count changed and is opened again
     * with none. Client thread only.
     */
    static final class Reader {
        private static final int LIMIT = 128;

        /** One item's meaning under a category; {@code family} still has the time of its first read. */
        private record Kept(List<String> lore, String category, boolean variants, Lore read, Optional<Family> family) {}

        private final Map<String, Kept> kept = new HashMap<>();
        private final LoreMatchers patterns = new LoreMatchers();
        private Pattern[] inForce = {};

        Optional<BestiaryPage> read(Menu menu, long now) {
            if (!LoreMatchers.unchanged(inForce)) {
                inForce = LoreMatchers.inForce();
                kept.clear();
            }
            if (kept.size() > LIMIT) kept.clear();
            return page(menu, now, this);
        }

        private Kept item(MenuItem item, String category, boolean variants, long now) {
            Kept known = kept.get(item.name());
            if (known != null && known.variants == variants && known.category.equals(category)
                    && known.lore.equals(item.lore())) return known;
            var lore = new Lore();
            lore.read(item.lore(), patterns);
            Optional<Family> family = Optional.empty();
            try {
                if (!lore.area) family = lore.family(item.name(), variants ? "" : category, now, patterns);
            } catch (ArithmeticException | IllegalArgumentException ignored) {
                // Without its family the item still tells what kind of page this is.
            }
            known = new Kept(item.lore(), category, variants, lore, family);
            kept.put(item.name(), known);
            return known;
        }
    }

    private static Optional<BestiaryPage> page(Menu menu, long now, Reader reader) {
        String title = menu.title().strip();
        var match = TITLE.compiled().matcher(title);
        boolean named = match.matches();
        if (!named && !SEARCH.compiled().matcher(title).matches()) return Optional.empty();
        boolean evidence = named && "Bestiary".equals(match.group("parent"));
        String category = named && match.group("category") != null ? match.group("category") : "";
        if (menu.items().isEmpty() && !evidence) return Optional.empty();
        var patterns = reader.patterns;
        var variantNames = new LinkedHashSet<String>();
        for (MenuItem item : menu.items()) {
            var variant = patterns.variant.match(item.name());
            if (variant != null) variantNames.add(variant.group("name").strip());
        }
        boolean variants = !variantNames.isEmpty();
        var families = new ArrayList<Family>();
        var slots = new HashMap<Integer, String>();
        var areas = new ArrayList<Area>();
        var milestone = OptionalInt.empty();
        var tiers = OptionalInt.empty();
        boolean hidden = false;
        for (MenuItem item : menu.items()) {
            var ms = patterns.milestone.match(item.name());
            if (ms != null) {
                milestone = BestiaryNumber.tier(ms.group("milestone"));
                for (String line : item.lore()) {
                    var total = patterns.tiers.match(line.strip());
                    if (total != null) tiers = OptionalInt.of(Integer.parseInt(total.group("tiers").replace(",", "")));
                }
                continue;
            }
            try {
                var read = reader.item(item, category, variants, now);
                var lore = read.read;
                evidence |= lore.proof;
                hidden |= lore.hidden;
                if (lore.area) {
                    areas.add(new Area(item.name(), lore.found, lore.completed, lore.total));
                } else {
                    if (variants && item.slot() != 4) continue;
                    if (!variants && item.slot() == 4 && !category.isEmpty() && !lore.evidence) continue;
                    if (read.family.isEmpty()) continue;
                    var family = read.family.get();
                    families.add(family.readAt() == now ? family : family.readAt(now));
                    slots.put(item.slot(), family.key());
                }
            } catch (ArithmeticException | IllegalArgumentException ignored) {
                // A malformed amount or numeral cannot invalidate the other slots.
            }
        }
        if (!evidence) return Optional.empty();
        Kind kind = variants ? Kind.VARIANTS : families.isEmpty() && (!areas.isEmpty() || title.equals("Bestiary"))
                ? Kind.AREAS : Kind.FAMILIES;
        return Optional.of(new BestiaryPage(kind, List.copyOf(families), List.copyOf(areas), milestone, tiers, hidden,
                List.copyOf(variantNames), Map.copyOf(slots)));
    }

    private static final class LoreMatchers {
        final LineMatcher variant = new LineMatcher(VARIANT);
        final LineMatcher milestone = new LineMatcher(MILESTONE);
        final LineMatcher tiers = new LineMatcher(TIERS);
        final LineMatcher name = new LineMatcher(FAMILY);
        final LineMatcher fraction = new LineMatcher(FRACTION);
        final LineMatcher counts = new LineMatcher(FAMILIES);
        final LineMatcher progress = new LineMatcher(NEXT);
        final LineMatcher all = new LineMatcher(OVERALL);
        final LineMatcher count = new LineMatcher(KILLS);
        final LineMatcher limit = new LineMatcher(CAP);
        final LineMatcher bonus = new LineMatcher(MAGIC_FIND);
        final LineMatcher locked = new LineMatcher(LOCKED);
        final LineMatcher hidden = new LineMatcher(HIDDEN);
        private static final List<TextPattern> USED = List.of(VARIANT, MILESTONE, FAMILY, FRACTION, FAMILIES, NEXT,
                OVERALL, KILLS, CAP, MAGIC_FIND, LOCKED, HIDDEN, TIERS);

        static Pattern[] inForce() {
            return USED.stream().map(TextPattern::compiled).toArray(Pattern[]::new);
        }

        /** Whether these are still the expressions in force, or a correction arrived. */
        static boolean unchanged(Pattern[] before) {
            if (before.length != USED.size()) return false;
            for (int i = 0; i < before.length; i++) if (before[i] != USED.get(i).compiled()) return false;
            return true;
        }
    }

    private static final class Lore {
        /**
         * {@code proof}: only the Bestiary says this. "Progress to Tier" alone is also on the goals of the SkyBlock Guide,
         * whose title has the same shape ("Guide ➜ Professional").
         */
        private boolean evidence, proof, area, hidden, locked, max, overall, exact = true;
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
                Matcher m;
                if ((m = p.counts.match(line)) != null) {
                    evidence = proof = area = true;
                    var f = fraction(m.group("count") == null ? following(lines, i) : m.group("count"), p);
                    if (f != null) {
                        total = f.needed.value();
                        if (m.group("kind").equals("Found")) found = OptionalLong.of(f.current.value());
                        else completed = OptionalLong.of(f.current.value());
                    }
                } else if ((m = p.progress.match(line)) != null) {
                    goal = OptionalInt.of(BestiaryNumber.tier(m.group("tier"))
                            .orElseThrow(IllegalArgumentException::new));
                    evidence = true;
                    String after = following(lines, i);
                    next = fraction(after, p);
                    if (next != null) rounding = BestiaryNumber.rounding(after.substring(0, after.indexOf('/')));
                } else if ((m = p.all.match(line)) != null) {
                    overall = true;
                    full = fraction(following(lines, i), p);
                    max = m.group("max") != null && Double.parseDouble(m.group("percent").replace("%", "")) == 100;
                } else if ((m = p.count.match(line)) != null) {
                    evidence = proof = true;
                    var n = BestiaryNumber.amount(m.group("kills"));
                    kills = n.value();
                    exact &= n.exact();
                } else if ((m = p.locked.match(line)) != null) {
                    evidence = proof = locked = true;
                } else if ((m = p.hidden.match(line)) != null) {
                    hidden = true;
                } else if ((m = p.limit.match(line)) != null) {
                    cap = BestiaryNumber.tier(m.group("tier"));
                } else if ((m = p.bonus.match(line)) != null) {
                    var n = BestiaryNumber.amount(m.group("amount"));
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

        private static Fraction fraction(String line, LoreMatchers p) {
            var m = p.fraction.match(line);
            if (m == null) return null;
            return new Fraction(BestiaryNumber.amount(m.group("current")), BestiaryNumber.amount(m.group("needed")));
        }

        Optional<Family> family(String label, String category, long now, LoreMatchers p) {
            if (!(evidence || overall)) return Optional.empty();
            var m = p.name.match(label);
            if (m == null || p.variant.matches(label)
                    || label.equals(category) && !evidence) return Optional.empty();
            String name = m.group("name").strip();
            String key = Family.key(name);
            if (key.isEmpty()) return Optional.empty();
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
            return Optional.of(new Family(key, name, category, tier, kills, exact,
                    nextAt, maxAt, cap, magic, max, locked, now));
        }
    }
}
