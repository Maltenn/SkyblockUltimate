package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;

record InfernoFuel(String id, String grade, int speed, String specialty, String name, int low, int high) {
    static InfernoFuel read(MenuItem slot) {
        if (slot == null || slot.count() <= 0) return null;
        var id = slot.skyblockId().filter(key -> !key.isBlank());
        if (id.isPresent()) return InfernoTable.fuel(id.get());
        if (!InfernoPatterns.FUEL.compiled().matcher(slot.name().strip()).matches()) return null;
        int speed = 0;
        String name = "";
        for (String line : slot.lore()) {
            var multiplier = InfernoPatterns.SPEED.compiled().matcher(line);
            var specialty = InfernoPatterns.SPECIALTY.compiled().matcher(line);
            if (multiplier.matches()) speed = Integer.parseInt(multiplier.group("speed"));
            if (specialty.matches()) name = specialty.group("name");
        }
        return InfernoTable.byLore(speed, name);
    }

    boolean guardedAt(String minimum) {
        return switch (minimum) {
            case "legendary" -> grade.equals("Hypergolic");
            case "epic" -> !grade.equals("Rare");
            default -> true;
        };
    }
}
