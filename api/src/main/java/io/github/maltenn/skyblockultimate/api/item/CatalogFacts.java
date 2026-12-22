package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

/** From Hypixel's public item list. {@code tier} is empty when the list omits it. */
@Experimental
public record CatalogFacts(String category, Optional<Rarity> tier, Optional<String> origin,
                           boolean riftTransferable, Optional<Boolean> recombobulatable) {}
