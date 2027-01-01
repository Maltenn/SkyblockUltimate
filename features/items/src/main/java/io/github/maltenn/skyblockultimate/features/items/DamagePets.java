package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.UpgradeTable;
import io.github.maltenn.skyblockultimate.api.item.PetLeveling;
import io.github.maltenn.skyblockultimate.api.item.Rarity;
import io.github.maltenn.skyblockultimate.features.items.DamageModel.Style;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** What the pets that matter for damage or effective health give. The table and its limits: docs/research/damage-page.md. */
final class DamagePets {
    /** One pet of the player's. An empty type stands for no pet at all. */
    record Pet(String type, Rarity tier, int level, String item) {
        /** Unknown on old saves, tab-only sightings and market pets. Empty means a confirmed bare pet. */
        static final String UNKNOWN = "?";

        Pet(String type, Rarity tier, int level) {
            this(type, tier, level, UNKNOWN);
        }

        Pet holding(String id) {
            return new Pet(type, tier, level, id);
        }

        Rarity effective() {
            if (item.equals(DamagePetItem.BOOST) && tier.compareTo(Rarity.MYTHIC) < 0) {
                Rarity next = Rarity.values()[tier.ordinal() + 1];
                if (Data.ROWS.containsKey(new Pet(type, next, 0))) return next;
            }
            return tier;
        }

        static final Pet NONE = new Pet("", Rarity.COMMON, 0);

        static Pet named(String name, Rarity tier, int level) {
            return new Pet(name.toUpperCase(Locale.ROOT).replace(' ', '_').replace("'", ""), tier, level);
        }

        int cap() {
            return new PetLeveling(type, tier).cap();
        }

        Pet top() {
            return new Pet(type, tier, cap(), item);
        }

        /** From level 1 to this one. */
        double xp() {
            return new PetLeveling(type, tier).totalFor(level);
        }

        String key() {
            return type + ";" + tier.ordinal();
        }

        String name() {
            return CompactorReading.words(type);
        }

        String encode() {
            return type + ";" + tier + ";" + level + (item.equals(UNKNOWN) ? "" : ";" + (item.isEmpty() ? "-" : item));
        }

        static Optional<Pet> decode(String text) {
            if (text.equals(";COMMON;0")) return Optional.of(NONE);
            String[] c = text.split(";", -1);
            if (c.length < 3 || c.length > 4 || !c[0].matches("[A-Z0-9_]+") || !c[2].matches("\\d{1,3}")) return Optional.empty();
            if (c.length == 4 && !c[3].matches("-|[A-Z0-9_]+")) return Optional.empty();
            String item = c.length == 3 ? UNKNOWN : c[3].equals("-") ? "" : c[3];
            return Rarity.parse(c[1]).map(tier -> new Pet(c[0], tier, Integer.parseInt(c[2]), item))
                    .filter(pet -> pet.level > 0 && pet.level <= pet.cap());
        }
    }

    /**
     * @param stats what the stats menu counts
     * @param perks what it says in words
     * @param bound nobody can buy it
     * @param open what it may add to the damage, which nobody counts here, or empty
     * @param alive the same for staying alive
     */
    private record Row(Map<String, Double> stats, Map<String, Double> perks, boolean bound, String open, String alive) {
    }

    private static final class Data {
        static final Map<Pet, Row> ROWS = new LinkedHashMap<>();

        static {
            for (String line : UpgradeTable.resource("damage_pets.tsv")) {
                String[] c = line.split("\t", -1);
                ROWS.put(new Pet(c[0], Rarity.valueOf(c[1]), 0), new Row(numbers(c[2]), numbers(c[3]),
                        c[4].equals("bound"), c[5].equals("-") ? "" : c[5], c[6].equals("-") ? "" : c[6]));
            }
        }

        private static Map<String, Double> numbers(String text) {
            var out = new HashMap<String, Double>();
            if (text.equals("-")) return out;
            for (String part : text.split(",")) {
                int cut = part.indexOf('=');
                out.put(part.substring(0, cut), Double.parseDouble(part.substring(cut + 1)));
            }
            return out;
        }
    }

    private DamagePets() {
    }

    /** Every pet somebody could buy, at its top level. */
    static List<Pet> all() {
        return Data.ROWS.entrySet().stream().filter(row -> !row.getValue().bound()).map(row -> row.getKey().top()).toList();
    }

    private static Optional<Row> row(Pet pet) {
        return Optional.ofNullable(Data.ROWS.get(new Pet(pet.type(), pet.effective(), 0)));
    }

    /** What a pet may do on top of the numbers here, empty when all of it is counted. */
    static String open(Pet pet, boolean alive) {
        return row(pet).map(alive ? Row::alive : Row::open).orElse("");
    }

    /** Whether any rarity of it does something for damage or effective health. */
    static boolean matters(String type) {
        return Data.ROWS.keySet().stream().anyMatch(pet -> pet.type().equals(type));
    }

    static boolean known(Pet pet) {
        return row(pet).isPresent();
    }

    /** Pets grow evenly from level 1 to their top, dragons only once they hatched at 100. */
    private static double grown(Pet pet) {
        int cap = pet.cap();
        return cap > 100 ? Math.clamp((pet.level() - 100) / (cap - 100.0), 0, 1) : Math.clamp(pet.level() / 100.0, 0, 1);
    }

    /** The part the stats menu shows as Strength and the like. */
    static Map<String, Double> stats(Pet pet) {
        var out = new HashMap<String, Double>();
        double grown = grown(pet);
        row(pet).ifPresent(row -> row.stats().forEach((stat, amount) -> out.put(stat, amount * grown)));
        var item = DamagePetItem.ITEMS.get(pet.item());
        if (item != null) item.apply(out);
        return out;
    }

    /** What its perks do, in the words of {@link DamageModel} and {@link LifeModel}. */
    static Map<String, Double> perks(Pet pet, DamageInput player) {
        var out = new HashMap<String, Double>();
        double grown = grown(pet);
        row(pet).ifPresent(row -> row.perks().forEach((perk, top) -> {
            int held = perk.indexOf('#');
            if (held >= 0) {
                if (player.weapon() != null && DamageGear.plain(player.weapon().id()).equals(perk.substring(held + 1))) put(out, perk.substring(0, held), top * grown);
                return;
            }
            int at = perk.indexOf('@');
            String kind = at < 0 ? "" : perk.substring(at + 1);
            double share = at < 0 ? 1 : kind.equals("dungeon") ? player.target() == DamageTarget.CATACOMBS ? 1 : 0
                    : player.target().share(kind);
            double amount = top * grown * share;
            switch (at < 0 ? perk : perk.substring(0, at)) {
                case "arrows" -> put(out, "hit", player.style() == Style.ARROWS ? amount : 0);
                case "arrow_strength" -> put(out, "strength", player.style() == Style.ARROWS ? amount : 0);
                case "bank" -> put(out, "any", Math.min(250, amount * player.bank() / 1e6));
                case String stat -> put(out, stat, amount);
            }
        }));
        return out;
    }

    private static void put(Map<String, Double> out, String stat, double amount) {
        if (amount != 0) out.merge(stat, amount, Double::sum);
    }

    /** All a pet gives. */
    static Map<String, Double> gives(Pet pet, DamageInput player) {
        var out = stats(pet);
        perks(pet, player).forEach((stat, amount) -> out.merge(stat, amount, Double::sum));
        return out;
    }
}
