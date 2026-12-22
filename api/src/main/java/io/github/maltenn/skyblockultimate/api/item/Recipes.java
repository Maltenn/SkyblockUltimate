package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

@Experimental
public interface Recipes {
    List<Recipe> producing(String key);
    List<Recipe> using(String key);
    Collection<Recipe> all();
    List<Recipe> byKind(RecipeKind kind);
    int size();
    long version();
    /** Viewer integration only. The catalogue is readable even without a viewer. */
    boolean available();

    /** Viewer preferences never restrict the catalogue itself. */
    void viewerKinds(java.util.Set<RecipeKind> kinds);
    boolean visible(RecipeKind kind);
    long viewerVersion();

    /** Own the single active catalogue until closed. The supplier runs on the IO executor. */
    Subscription load(Supplier<List<Recipe>> source);
}
