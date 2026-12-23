package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.Optional;
import java.util.OptionalLong;

final class GreenhouseRead {
    private GreenhouseRead() {}

    record Diagnosis(OptionalLong nextStageSeconds, Optional<String> status, boolean harvestable,
                     boolean drops, Optional<Water> water) {}

    enum Harvest { READY, DROPS, GROWING }

    enum Water {
        OK, LOW;

        String id() {
            return this == OK ? "ok" : "low";
        }
    }

    private static final TitleMatch DIAGNOSTICS = new TitleMatch(GreenhousePatterns.MENU);

    static boolean isDiagnostics(Menu menu) {
        return DIAGNOSTICS.test(menu.title());
    }

    static Optional<MenuItem> beacon(Menu menu) {
        return choose(menu, 24, "minecraft:beacon");
    }

    static Optional<MenuItem> bucket(Menu menu) {
        return choose(menu, 21, "minecraft:water_bucket");
    }

    private static Optional<MenuItem> choose(Menu menu, int slot, String id) {
        return menu.item(slot).filter(item -> item.itemId().equals(id))
                .or(() -> menu.items().stream().filter(item -> item.itemId().equals(id)).findFirst());
    }

    static Diagnosis read(Menu menu) {
        var beacon = beacon(menu);
        var status = beacon.flatMap(GreenhouseRead::status);
        return new Diagnosis(stage(menu), status, status.filter("Harvestable"::equals).isPresent(),
                beacon.filter(GreenhouseRead::drops).isPresent(), bucket(menu).flatMap(GreenhouseRead::water));
    }

    private static OptionalLong stage(Menu menu) {
        var preferred = menu.item(20);
        if (preferred.isPresent()) {
            var seconds = time(preferred.get());
            if (seconds.isPresent()) return seconds;
        }
        for (var item : menu.items()) {
            if (item.slot() == 20) continue;
            var seconds = time(item);
            if (seconds.isPresent()) return seconds;
        }
        return OptionalLong.empty();
    }

    private static OptionalLong time(MenuItem item) {
        for (String line : item.lore()) {
            var match = GreenhousePatterns.NEXT_STAGE.compiled().matcher(line.strip());
            if (!match.matches() || match.group("time").isBlank()) continue;
            var seconds = GardenTab.seconds(match.group("time"));
            if (seconds.orElse(0) > 0) return seconds;
        }
        return OptionalLong.empty();
    }

    private static Optional<String> status(MenuItem beacon) {
        String status = null;
        for (String line : beacon.lore()) {
            var match = GreenhousePatterns.STATUS.compiled().matcher(line.strip());
            if (match.matches()) {
                status = match.group("status");
                if (status.equals("Harvestable")) break;
            }
        }
        return Optional.ofNullable(status);
    }

    private static boolean drops(MenuItem beacon) {
        return beacon.lore().stream().anyMatch(line -> GreenhousePatterns.DROPS.compiled().matcher(line.strip()).matches());
    }

    static Harvest harvest(MenuItem beacon) {
        if (status(beacon).filter("Harvestable"::equals).isPresent()) return Harvest.READY;
        return drops(beacon) ? Harvest.DROPS : Harvest.GROWING;
    }

    static Optional<Water> water(MenuItem bucket) {
        if (!bucket.itemId().equals("minecraft:water_bucket")) return Optional.empty();
        boolean ok = bucket.lore().stream().anyMatch(line -> GreenhousePatterns.WATER_OK.compiled().matcher(line.strip()).matches());
        return Optional.of(ok ? Water.OK : Water.LOW);
    }
}
