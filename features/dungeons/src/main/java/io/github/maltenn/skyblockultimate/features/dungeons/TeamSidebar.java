package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

final class TeamSidebar {
    record Row(String name, Optional<DungeonClass> cls, OptionalLong health, OptionalInt level, boolean dead) {}

    private TeamSidebar() {}

    static List<Row> read(List<String> sidebarLines) {
        var rows = new ArrayList<Row>();
        var match = TeamPatterns.TEAMMATE.compiled().matcher("");
        for (String line : sidebarLines) {
            if (!match.reset(line.strip()).matches()) continue;
            String level = match.group("level");
            rows.add(new Row(match.group("name"), classOf(match.group("letter")), health(match.group("health")),
                    level == null ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(level)),
                    match.group("dead") != null));
        }
        return List.copyOf(rows);
    }

    static Optional<DungeonClass> classOf(String letter) {
        for (var cls : DungeonClass.values()) {
            if (cls.letter.equalsIgnoreCase(letter)) return Optional.of(cls);
        }
        return Optional.empty();
    }

    private static OptionalLong health(String text) {
        if (text == null) return OptionalLong.empty();
        int scale = switch (Character.toLowerCase(text.charAt(text.length() - 1))) {
            case 'k' -> 1000;
            case 'm' -> 1_000_000;
            default -> 1;
        };
        String number = scale == 1 ? text : text.substring(0, text.length() - 1);
        double amount = Double.parseDouble(number.replace(",", "")) * scale;
        return amount > 100_000_000 ? OptionalLong.empty() : OptionalLong.of(Math.round(amount));
    }
}
