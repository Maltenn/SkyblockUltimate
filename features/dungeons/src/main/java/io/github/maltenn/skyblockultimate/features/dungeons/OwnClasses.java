package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

final class OwnClasses {
    private final Map<DungeonClass, Integer> levels = new EnumMap<>(DungeonClass.class);
    private DungeonClass selected;
    private int catacombs = -1;

    Optional<DungeonClass> selected() {
        return Optional.ofNullable(selected);
    }

    void select(DungeonClass role) {
        selected = role;
    }

    int level(DungeonClass role) {
        return levels.getOrDefault(role, -1);
    }

    boolean learn(DungeonClass role, int level) {
        if (level < 0 || level > 50 || level == level(role)) return false;
        levels.put(role, level);
        return true;
    }

    int catacombs() {
        return catacombs;
    }

    boolean learnCatacombs(int level) {
        if (level < 0 || level > 50 || level == catacombs) return false;
        catacombs = level;
        return true;
    }

    /** What proves at least this level never takes a higher one back. */
    boolean provesCatacombs(int level) {
        return level > catacombs && learnCatacombs(level);
    }

    boolean tab(String self, String line) {
        var skill = ProgressPatterns.SKILL.compiled().matcher(line.strip());
        if (skill.matches()) return learnCatacombs(Integer.parseInt(skill.group("level")));
        if (self.isEmpty() || !line.contains(self)) return false;
        var member = PartyRoster.MEMBER.compiled().matcher(line.strip());
        if (!member.matches() || !self.equalsIgnoreCase(member.group("player"))) return false;
        String role = member.group("role");
        int space = role.indexOf(' ');
        if (space < 0) return false;
        String number = role.substring(space + 1);
        int level = number.equals("0") ? 0 : Roman.parse(number).orElse(-1);
        return DungeonClass.of(role.substring(0, space)).map(cls -> learn(cls, level)).orElse(false);
    }

    /** A level of the Dungeoneering menu. */
    boolean menu(String name) {
        var match = PartyFinderPatterns.OWN_LEVEL.compiled().matcher(name.strip());
        if (!match.matches()) return false;
        int level = number(match.group("level"));
        return match.group("cata") != null ? learnCatacombs(level)
                : DungeonClass.of(match.group("cls")).map(cls -> learn(cls, level)).orElse(false);
    }

    /** A level in digits or Roman numerals, 0 when the name has none, or -1. */
    static int number(String level) {
        if (level == null) return 0;
        return Character.isDigit(level.charAt(0)) ? Integer.parseInt(level) : Roman.parse(level).orElse(-1);
    }

    String encode() {
        StringBuilder data = new StringBuilder("v1:").append(selected().map(cls -> cls.id).orElse(""));
        levels.forEach((cls, level) -> data.append(':').append(cls.id).append('=').append(level));
        if (catacombs >= 0) data.append(":cata=").append(catacombs);
        return data.toString();
    }

    static OwnClasses decode(String data) {
        var result = new OwnClasses();
        if (!data.startsWith("v1:")) return result;
        String[] fields = data.split(":", -1);
        DungeonClass.of(fields[1]).ifPresent(result::select);
        for (int i = 2; i < fields.length; i++) {
            String[] pair = fields[i].split("=", 2);
            if (pair.length != 2) continue;
            try {
                int level = Integer.parseInt(pair[1]);
                if (pair[0].equals("cata")) result.learnCatacombs(level);
                DungeonClass.of(pair[0]).ifPresent(role -> result.learn(role, level));
            } catch (NumberFormatException ignored) {
                // Keep other valid observations.
            }
        }
        return result;
    }
}
