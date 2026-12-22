package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.*;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.*;
import static io.github.maltenn.skyblockultimate.features.items.FactoryPatterns.*;

final class FactoryRead {
    private FactoryRead() {}

    enum Kind { EMPLOYEE, COACH, TOWER, OTHER }
    record Upgrade(int slot, String name, Kind kind, int level, long cost, double current,
                   double step, double hours, boolean mismatch) {
        boolean maxed() { return cost == 0; }
        String target() {
            return name + " " + (kind == Kind.EMPLOYEE ? Integer.toString(level + 1) : roman(level + 1));
        }
        double gain(Reading r, long chargeHours) {
            return switch (kind) {
                case EMPLOYEE -> step * r.multiplier;
                case COACH -> step * r.base;
                case TOWER -> step * r.base * hours / chargeHours;
                case OTHER -> 0;
            };
        }
    }
    record Prestige(int slot, int level, long made, long needs, boolean ready, boolean maxed) {}
    record Reading(List<Upgrade> upgrades, double multiplier, double base, double temporary,
                   long active, long cap, Prestige prestige, boolean checked, boolean cookie) {}

    private static final Map<String, Integer> RAW = Map.of(
            "Bro", 1, "Cousin", 2, "Sis", 3, "Daddy", 4, "Granny", 5, "Uncle", 6, "Dog", 7);

    static Optional<Reading> read(Menu menu, long active) {
        if (!menu.type().equals("chocolate_factory")) return Optional.empty();
        var upgrades = new ArrayList<Upgrade>();
        double base = 0, total = 0, temporary = 0, shown = 0, boost = 0;
        boolean cookie = false;
        long cap = 0;
        Prestige prestige = null;
        for (var item : menu.items()) {
            String name = item.name().strip();
            if (PRODUCTION.compiled().matcher(name).matches()) {
                for (String raw : item.lore()) {
                    String line = raw.strip();
                    var part = PART.compiled().matcher(line);
                    if (part.matches()) {
                        if (part.group("x") == null) continue;
                        String source = part.group("source");
                        if (source.startsWith("Time Tower")) temporary += number(part.group("amount"));
                        if (source.equals("Cookie Buff")) cookie = true;
                    } else {
                        base = amount(BASE, line, base);
                        total = amount(MULTIPLIER, line, total);
                        shown = amount(TOTAL_RATE, line, shown);
                    }
                }
                continue;
            }
            var employee = EMPLOYEE.compiled().matcher(name);
            var tier = TIER.compiled().matcher(name);
            if (employee.matches()) {
                String who = employee.group("who");
                int level = (int) number(employee.group("level"));
                if (level < 10000) upgrades.add(upgrade(item, "Rabbit " + who, Kind.EMPLOYEE, level));
            } else if (tier.matches()) {
                String type = tier.group("upgrade");
                int level = parseRoman(tier.group("tier"));
                if (level < 0) continue;
                if (type.equals("Chocolate Factory")) {
                    long made = -1, needs = 0;
                    boolean ready = false, max = false;
                    for (String raw : item.lore()) {
                        String line = raw.strip();
                        made = (long) amount(THIS_PRESTIGE, line, made);
                        needs = (long) amount(PRESTIGE_NEEDS, line, needs);
                        cap = (long) amount(MAX_CHOCOLATE, line, cap);
                        var state = PRESTIGE_STATE.compiled().matcher(line);
                        if (state.matches()) {
                            ready = state.group("ready") != null;
                            max = !ready;
                        }
                    }
                    prestige = new Prestige(item.slot(), level, made, needs, ready, max);
                    continue;
                }
                Kind kind = switch (type) {
                    case "Coach Jackrabbit" -> Kind.COACH;
                    case "Time Tower" -> Kind.TOWER;
                    default -> Kind.OTHER;
                };
                var u = upgrade(item, type, kind, level);
                if (kind == Kind.TOWER) boost = u.current;
                upgrades.add(u);
            }
        }
        if (temporary == 0 && active > 0) temporary = boost;
        boolean checked = shown > 0 && total > temporary && Math.abs(base * total - shown) <= shown * .005;
        return Optional.of(new Reading(List.copyOf(upgrades), Math.max(0, total - temporary), base,
                temporary, temporary > 0 ? active : 0, cap, prestige, checked, cookie));
    }

    private static Upgrade upgrade(MenuItem item, String name, Kind kind, int level) {
        String joined = RabbitPatterns.joined(item.lore());
        long cost = 0;
        if (!MAXED.compiled().matcher(joined).matches()) {
            for (String line : ChocolateRead.block(item.lore())) {
                var match = ChocolatePatterns.COST.compiled().matcher(line.strip());
                if (!match.matches()) continue;
                try {
                    cost = ChocolateRead.number(match.group("amount"));
                } catch (NumberFormatException overflow) {
                    cost = 0;
                }
                break;
            }
        }
        double current = 0, step = 0, hours = 0;
        boolean mismatch = false;
        double next = preview(item.lore(), kind);
        switch (kind) {
            case EMPLOYEE -> {
                current = amount(PRODUCES, joined, 0);
                step = RAW.getOrDefault(name.substring(7), 0);
                if (step == 0 && level > 0) step = current / level;
                mismatch = next > 0 && next != step && next - current != step;
            }
            case COACH -> {
                current = amount(COACH, joined, 0);
                // Subtract decimal lore values exactly so equal paybacks still tie by name.
                step = next > current ? difference(next, current) : next > 0 && next < current ? next : .01;
            }
            case TOWER -> {
                var tower = TOWER_BOOST.compiled().matcher(joined);
                if (tower.matches()) {
                    current = number(tower.group("boost"));
                    hours = number(tower.group("hours"));
                }
                step = next > current ? difference(next, current) : .1;
            }
            case OTHER -> { }
        }
        return new Upgrade(item.slot(), name, kind, level, cost, current, step, hours, mismatch);
    }

    private static double difference(double next, double current) {
        return java.math.BigDecimal.valueOf(next).subtract(java.math.BigDecimal.valueOf(current)).doubleValue();
    }

    private static double preview(List<String> lore, Kind kind) {
        for (int i = 1; i < lore.size(); i++) {
            if (!UPGRADE.compiled().matcher(lore.get(i - 1).strip()).matches()) continue;
            String line = lore.get(i).strip();
            var next = NEXT_RATE.compiled().matcher(line);
            if (next.matches() && (next.group("x") == null) == (kind == Kind.EMPLOYEE))
                return number(next.group("amount"));
            var tower = TOWER_BOOST.compiled().matcher(line);
            if (kind == Kind.TOWER && tower.matches()) return number(tower.group("boost"));
        }
        return 0;
    }

    private static double amount(TextPattern pattern, String text, double fallback) {
        var m = pattern.compiled().matcher(text);
        return m.matches() ? number(m.group("amount")) : fallback;
    }

    private static double number(String text) {
        double n = OrderPatterns.number(text);
        return Double.isFinite(n) && n < Long.MAX_VALUE ? n : 0;
    }

    private static String roman(int n) {
        if (n <= 12) return Format.roman(n);
        if (n > 500) return Integer.toString(n);
        return "C".repeat(n / 100) + switch (n / 10 % 10) {
            case 9 -> "XC";
            case 4 -> "XL";
            default -> (n % 100 >= 50 ? "L" : "") + "X".repeat(n / 10 % 5);
        } + (n % 10 == 0 ? "" : Format.roman(n % 10));
    }

    static int parseRoman(String text) {
        if (text == null) return 0;
        int result = 0, previous = 0;
        for (int i = text.length() - 1; i >= 0; i--) {
            int digit = switch (text.charAt(i)) {
                case 'I' -> 1;
                case 'V' -> 5;
                case 'X' -> 10;
                case 'L' -> 50;
                case 'C' -> 100;
                default -> 0;
            };
            result += digit < previous ? -digit : digit;
            previous = digit;
        }
        return result > 0 && result <= 250 && roman(result).equals(text) ? result : -1;
    }
}
