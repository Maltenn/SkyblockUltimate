package io.github.maltenn.skyblockultimate.features.items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * How often the player equips which pet from the Pets menu. A use loses half its weight in two weeks, so the list follows
 * what the player does now and not what they did last year.
 */
final class PetUses {
    static final long HALF_LIFE = 14L * 24 * 60 * 60 * 1000;
    /** More than any list shows, so a rarely used pet does not push out a common one. */
    private static final int KEPT = 60;

    /**
     * @param weight its uses as they counted {@code at} that time, 0 for a favorite that was never equipped
     * @param page where it was last seen in the menu, 0 when that is not known
     */
    record Pet(UUID uuid, String icon, String name, double weight, long at, int page, boolean favorite) {
        double weight(long now) {
            return weight * Math.pow(0.5, Math.max(0, now - at) / (double) HALF_LIFE);
        }

        /** What a page of the menu shows, without any use. */
        static Pet shown(UUID uuid, String icon, String name, int page, boolean favorite) {
            return new Pet(uuid, icon, name, 0, 0, page, favorite);
        }

        Pet counted(double weight, long at) {
            return new Pet(uuid, icon, name, weight, at, page, favorite);
        }

        Pet on(int page) {
            return new Pet(uuid, icon, name, weight, at, page, favorite);
        }
    }

    private final Map<UUID, Pet> pets = new LinkedHashMap<>();

    void used(Pet shown, long now) {
        Pet old = pets.get(shown.uuid);
        pets.put(shown.uuid, shown.counted((old == null ? 0 : old.weight(now)) + 1, now));
        trim(now);
    }

    /** What a page of the menu shows of a pet. Only favorites and pets that were equipped before are kept. */
    void seen(Pet shown, long now) {
        Pet old = pets.get(shown.uuid);
        if (old == null && !shown.favorite) return;
        pets.put(shown.uuid, old == null ? shown : shown.counted(old.weight, old.at));
        trim(now);
    }

    /** A whole page was read: what was on it before and is not now was moved, sold or put away. */
    void page(int page, Set<UUID> there) {
        pets.replaceAll((uuid, pet) -> pet.page == page && !there.contains(uuid) ? pet.on(0) : pet);
        pets.values().removeIf(pet -> pet.weight == 0 && (!pet.favorite || pet.page == 0));
    }

    /**
     * The pets that are somewhere in the menu, most used first; favorites that were never equipped come last.
     *
     * @param here the pets on the open page, or those a search found
     */
    List<Pet> top(long now, int most, Set<UUID> here) {
        return pets.values().stream().filter(pet -> pet.page > 0 || here.contains(pet.uuid))
                .sorted(Comparator.comparingDouble((Pet pet) -> pet.weight(now)).reversed()).limit(most).toList();
    }

    private void trim(long now) {
        while (pets.size() > KEPT) {
            pets.values().stream().min(Comparator.comparingDouble(pet -> pet.weight(now)))
                    .ifPresent(least -> pets.remove(least.uuid));
        }
    }

    String save() {
        List<String> lines = new ArrayList<>();
        for (Pet pet : pets.values()) {
            lines.add(String.join("\t", pet.uuid.toString(), plain(pet.icon), plain(pet.name),
                    Double.toString(pet.weight), Long.toString(pet.at), Integer.toString(pet.page), pet.favorite ? "1" : "0"));
        }
        return String.join("\n", lines);
    }

    private static String plain(String text) {
        return text.replace('\t', ' ').replace('\n', ' ');
    }

    static PetUses load(String text) {
        PetUses uses = new PetUses();
        for (String line : text.split("\n")) {
            String[] part = line.split("\t", -1);
            if (part.length != 7 || uses.pets.size() >= KEPT) continue;
            try {
                UUID uuid = UUID.fromString(part[0]);
                double weight = Double.parseDouble(part[3]);
                if (!Double.isFinite(weight) || weight < 0 || part[1].isBlank()) continue;
                uses.pets.put(uuid, new Pet(uuid, part[1], part[2], weight, Long.parseLong(part[4]),
                        Math.max(0, Integer.parseInt(part[5])), part[6].equals("1")));
            } catch (IllegalArgumentException damaged) {
                // One bad line costs one pet.
            }
        }
        return uses;
    }

    /** Adds what was counted before it was known whose profile this is. */
    void merge(PetUses early, long now) {
        early.pets.forEach((uuid, pet) -> pets.merge(uuid, pet, (old, young) -> 
                young.counted(old.weight(now) + young.weight(now), now)));
        trim(now);
    }
}
