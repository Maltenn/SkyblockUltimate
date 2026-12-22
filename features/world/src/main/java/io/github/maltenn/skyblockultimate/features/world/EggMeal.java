package io.github.maltenn.skyblockultimate.features.world;

enum EggMeal {
    BREAKFAST("Breakfast", 7, false), LUNCH("Lunch", 14, false), DINNER("Dinner", 21, false),
    BRUNCH("Brunch", 7, true), DEJEUNER("Déjeuner", 14, true), SUPPER("Supper", 21, true);

    final String label;
    final int hour;
    final boolean alternate;

    EggMeal(String label, int hour, boolean alternate) {
        this.label = label;
        this.hour = hour;
        this.alternate = alternate;
    }

    static EggMeal parse(String label) {
        if ("Déjeune".equals(label)) return DEJEUNER;
        for (var meal : values()) if (meal.label.equals(label)) return meal;
        System.getLogger("world.hoppity_eggs").log(System.Logger.Level.DEBUG, "Unknown meal {0}", label);
        return null;
    }
}
