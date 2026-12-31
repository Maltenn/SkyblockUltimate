package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * The skill each pet belongs to, such as {@code Mining} for the Scatha. From NotEnoughUpdates-REPO (MIT, notice beside
 * {@code pet_skills.tsv}). A pet that is missing there has no skill here: never guess one.
 */
@Experimental
public final class PetSkills {
    /** The skill of a pet that gains from every skill. */
    public static final String ALL = "All";
    private static final Map<String, String> SKILLS = load();

    private PetSkills() {}

    private static Map<String, String> load() {
        try (var input = PetSkills.class.getResourceAsStream("/skyblockultimate/item/pet_skills.tsv")) {
            var skills = new TreeMap<String, String>();
            new String(Objects.requireNonNull(input).readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank() && !line.startsWith("#")).map(line -> line.split("\t"))
                    .forEach(row -> skills.put(row[0], row[1]));
            return skills;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load pet skills", e);
        }
    }

    /** Every known pet type, such as {@code BLACK_CAT}, in alphabetical order. */
    public static Set<String> types() {
        return Collections.unmodifiableSet(SKILLS.keySet());
    }

    /** @param pet a type such as {@code BLACK_CAT} or the name the game shows, such as {@code Black Cat} */
    public static Optional<String> of(String pet) {
        return Optional.ofNullable(SKILLS.get(typeOf(pet)));
    }

    /**
     * The type an item gives a pet, such as {@code BLACK_CAT}, from the name the game shows. Three names do not spell
     * their type: Iron Golem, T-Rex and Montezuma (NotEnoughUpdates-REPO items). A type stays as it is.
     */
    public static String typeOf(String pet) {
        String type = pet.strip().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+", "_");
        return switch (type) {
            case "IRON_GOLEM" -> "GOLEM";
            case "T_REX" -> "TYRANNOSAURUS";
            case "MONTEZUMA" -> "FRACTURED_MONTEZUMA_SOUL";
            default -> type;
        };
    }
}
