package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/** Current inventory query. Values passed to matches are whole-stack prices. */
@Experimental
public interface MenuSearch {
    String query();
    boolean matches(String name, Optional<String> skyblockId, List<String> lore, OptionalDouble value);
    /** Parse command words independently of the optional box. */
    MenuSearch forQuery(String words);
}
