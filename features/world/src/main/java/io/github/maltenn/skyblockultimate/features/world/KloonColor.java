package io.github.maltenn.skyblockultimate.features.world;

import java.util.List;

enum KloonColor {
    RED(0xFFFF5555), ORANGE(0xFFFF9922), YELLOW(0xFFFFFF55), GREEN(0xFF55E07A),
    AQUA(0xFF55FFFF), BLUE(0xFF5577FF), PURPLE(0xFFAD55FF), PINK(0xFFFF88CC);

    static final List<KloonColor> ALL = List.of(values());
    final int argb;
    final String label;

    KloonColor(int argb) {
        this.argb = argb;
        label = name().charAt(0) + name().substring(1).toLowerCase(java.util.Locale.ROOT);
    }

    static KloonColor parse(String text) {
        for (var color : ALL) if (color.name().equals(text)) return color;
        return null;
    }
}
