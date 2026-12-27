package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.time.SkyblockCalendar;
import io.github.maltenn.skyblockultimate.api.time.SkyblockEvent;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

final class WinterBook {
    private static final long LATE_WINTER = SkyblockCalendar.DAYS_PER_MONTH * SkyblockCalendar.DAY_SECONDS;
    private Long tabEnd;
    private boolean warned;
    Long left;
    private Long caughtAt;
    Spawn spawn;
    long seen;
    Defense defense = new Defense(null, null, null, null, null, null);

    void tab(long now, Long seconds) {
        tabEnd = seconds == null ? null : now + seconds;
    }

    private Long remaining(Instant now) {
        if (tabEnd != null && tabEnd > now.getEpochSecond()) return tabEnd - now.getEpochSecond();
        var window = SkyblockEvent.JERRYS_WORKSHOP.current(now);
        // Open all of December: its exact end was never seen, so there is no countdown to it.
        boolean december = Duration.between(window.start(), window.end()).toSeconds() > LATE_WINTER;
        return !december && window.isActive(now) ? window.end().getEpochSecond() - now.getEpochSecond() : null;
    }

    boolean crossing(Instant now, long threshold) {
        Long previous = left;
        left = remaining(now);
        if (left == null || previous == null || warned || previous <= threshold || left > threshold) return false;
        warned = true;
        return true;
    }

    record Spawn(String player, boolean twice, boolean own, long at) {}

    void caught(long millis) {
        caughtAt = millis;
    }

    Spawn summon(String player, boolean twice, long millis) {
        boolean own = caughtAt != null && millis >= caughtAt && millis - caughtAt <= 5000;
        caughtAt = null;
        seen += twice ? 2 : 1;
        spawn = new Spawn(player, twice, own, millis);
        return spawn;
    }

    void expire(long millis, long seconds) {
        if (spawn != null && millis - spawn.at() >= seconds * 1000) spawn = null;
    }

    record Defense(Long wave, Long next, Long magma, Long damage, Long cube, Long start) {
        boolean participating() {
            return damage != null && damage > 0;
        }

        static Defense read(List<String> lines) {
            Long wave = null, next = null, magma = null, damage = null, cube = null, start = null;
            for (String line : lines) {
                var match = WinterPatterns.WAVE.compiled().matcher(line);
                if (match.matches()) wave = number(match.group("wave"));
                else if ((match = WinterPatterns.NEXT.compiled().matcher(line)).matches()) {
                    String time = match.group("time");
                    next = time.equals("Soon!") ? Long.valueOf(0) : WinterPatterns.seconds(time);
                } else if ((match = WinterPatterns.LEFT.compiled().matcher(line)).matches()) {
                    magma = number(match.group("left"));
                } else if ((match = WinterPatterns.TOTAL.compiled().matcher(line)).matches()) {
                    damage = number(match.group("damage"));
                } else if ((match = WinterPatterns.CUBE.compiled().matcher(line)).matches()) {
                    cube = number(match.group("damage"));
                } else if ((match = WinterPatterns.START.compiled().matcher(line)).matches()) {
                    start = WinterPatterns.seconds(match.group("time"));
                }
            }
            return new Defense(wave, next, magma, damage, cube, start);
        }

        private static Long number(String text) {
            String value = text.replace(",", "");
            int scale = switch (value.charAt(value.length() - 1)) {
                case 'K', 'k' -> 1000;
                case 'M', 'm' -> 1000000;
                default -> 1;
            };
            if (scale > 1) value = value.substring(0, value.length() - 1);
            try {
                return Math.round(Double.parseDouble(value) * scale);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
    }

    boolean sidebar(Defense reading) {
        Long previous = defense.wave();
        defense = reading;
        return reading.participating() && previous != null && reading.wave() != null && reading.wave() > previous;
    }
}
