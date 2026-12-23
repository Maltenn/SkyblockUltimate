package io.github.maltenn.skyblockultimate.features.items;

import static io.github.maltenn.skyblockultimate.api.item.CityProjectPatterns.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import java.math.BigDecimal;
import java.util.*;

record CityProjectReading(Map<String, Long> costs, Set<Integer> marks, long seconds, boolean incomplete) {
    private static final CityProjectReading CLOSED = new CityProjectReading(Map.of(), Set.of(), 0, false);

    static CityProjectReading read(Menu menu) {
        var marker = menu.item(4).orElse(null);
        if (marker == null || marker.lore().isEmpty()
                || !PROJECT.compiled().matcher(marker.lore().getFirst()).matches()) return null;
        var costs = new LinkedHashMap<String, Long>();
        var marks = new HashSet<Integer>();
        long next = Long.MAX_VALUE;
        boolean incomplete = false;
        for (var item : menu.items()) {
            var lore = item.lore();
            if (lore.isEmpty()) continue;
            String last = lore.getLast();
            if (COMPLETE.compiled().matcher(last).matches()) {
                if (item.slot() == 4) return CLOSED;
                continue;
            }
            if (READY.compiled().matcher(last).matches()) marks.add(item.slot());
            if (OPEN.compiled().matcher(item.name()).matches()) incomplete |= !materials(lore, costs);
            for (String line : lore) {
                var again = AGAIN.compiled().matcher(line);
                if (again.matches()) {
                    long delay = delay(again.group("time").strip());
                    if (delay > 0) next = Math.min(next, delay);
                }
            }
        }
        return new CityProjectReading(costs, marks, next == Long.MAX_VALUE ? 0 : next, incomplete);
    }

    static long delay(String time) {
        if (SOON.compiled().matcher(time).matches()) return 5;
        var match = TIME.compiled().matcher(time);
        if (time.isEmpty() || !match.matches()) return 0;
        long seconds = 0;
        for (int i = 1; i <= 4; i++) {
            seconds *= i == 2 ? 24 : 60;
            if (match.group(i) != null) seconds += Long.parseLong(match.group(i));
        }
        return seconds < 3600 ? seconds + 60 : seconds;
    }

    private static boolean materials(List<String> lore, Map<String, Long> costs) {
        for (int i = lore.size() - 1; i >= 0; i--) {
            var header = HEADER.compiled().matcher(lore.get(i).strip());
            if (!header.matches()) continue;
            if (header.group("inline") != null) return add(header.group("inline"), costs);
            boolean found = false;
            for (int j = i + 1; j < lore.size(); j++) {
                String line = lore.get(j).strip();
                if (line.isEmpty() || READY.compiled().matcher(line).matches()
                        || AGAIN.compiled().matcher(line).matches()) break;
                if (!add(line, costs)) return false;
                found = true;
            }
            return found;
        }
        return false;
    }

    private static boolean add(String line, Map<String, Long> costs) {
        var match = COST.compiled().matcher(line);
        if (!match.matches()) return false;
        String name = match.group("name");
        if (BITS.compiled().matcher(name).matches()) return true;
        String number = match.group("before");
        if (number == null) number = Objects.requireNonNullElse(match.group("after"), "1");
        int scale = switch (Character.toLowerCase(number.charAt(number.length() - 1))) {
            case 'k' -> 3;
            case 'm' -> 6;
            case 'b' -> 9;
            default -> 0;
        };
        if (scale != 0) number = number.substring(0, number.length() - 1);
        try {
            long n = new BigDecimal(number.replace(",", "")).movePointRight(scale).longValueExact();
            if (n <= 0 || n > Integer.MAX_VALUE) return false;
            costs.merge(name, n, Math::addExact);
            return true;
        } catch (ArithmeticException | NumberFormatException invalid) {
            return false;
        }
    }
}
