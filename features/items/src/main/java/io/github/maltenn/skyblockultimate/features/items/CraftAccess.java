package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.skyblock.PlayerProgress;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.track.Trackers;
import io.github.maltenn.skyblockultimate.api.value.Values;
import java.util.*;

/** One suggestion list. Direct observations take precedence over inferred requirements. */
final class CraftAccess {
    /** The book is replaced after a reading. Decode saved pages only when building a new list. */
    record Inputs(PlayerProgress progress, CraftPlanBook book, String profile) {
        static Inputs read(Values values) {
            return new Inputs(values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE),
                    CraftSteps.observations(values), values.get(SkyblockValues.PROFILE_ID).orElse(null));
        }

        CraftAccess build(Trackers trackers) {
            var access = new CraftAccess(progress, book);
            if (profile != null && book.size() == 0) access.restore(trackers);
            return access;
        }
    }

    private final PlayerProgress progress;
    private CraftPlanBook pages;
    private final Set<String> families = new HashSet<>();
    private final Set<String> open = new HashSet<>();
    private final Set<String> shut = new HashSet<>();
    private final Map<String, List<AccessoryNeed>> needs = new HashMap<>();

    CraftAccess(PlayerProgress progress) {
        this.progress = progress;
    }

    CraftAccess(PlayerProgress progress, CraftPlanBook pages) {
        this(progress);
        observe(pages);
    }

    CraftAccess(Values values, Trackers trackers, CraftedMinions crafted, MinionStock stock) {
        this(values.get(PlayerProgress.VALUE).orElse(PlayerProgress.NONE));
        for (var icon : crafted.icons().values()) {
            if (icon.highest() > 0) MinionTable.find(icon.name()).ifPresent(m -> families.add(m.id()));
        }
        // A minion in the hand can be bought, which opens no recipe. Nobody trades on Bingo, so there it was crafted.
        if (values.get(SkyblockValues.PROFILE_MODE).filter("Bingo"::equalsIgnoreCase).isPresent()) {
            for (var entry : stock.entrySet()) if (entry.getValue() > 0) carried(entry.getKey());
        }
        if (trackers == null || values.get(SkyblockValues.PROFILE_ID).isEmpty()) return;
        trackers.tracker(Id.of("items.bingo_minions")).label(BingoMinions.HAD).ifPresent(ids -> {
            for (String id : ids.split(",")) carried(id);
        });
        var current = CraftSteps.observations(values);
        if (current.size() == 0) restore(trackers);
        else observe(current);
    }

    private void restore(Trackers trackers) {
        var saved = CraftPlanBook.decode(trackers.tracker(CraftSteps.RECIPES)::label);
        if (saved.size() > 0) observe(saved);
    }

    private void observe(CraftPlanBook seen) {
        pages = seen.after(progress);
        for (var page : pages.seen()) {
            page.item().id().ifPresent(id -> (page.locked() ? shut : open).add(id.toUpperCase(Locale.ROOT)));
        }
    }

    private void carried(String key) {
        if (key.contains("_GENERATOR_")) families.add(family(key));
    }

    private static String family(String key) { return key.substring(0, key.lastIndexOf('_')); }

    static String key(String name, int tier) {
        return MinionTable.find(name).map(m -> m.key(tier)).orElse("");
    }

    boolean proven(String key) {
        return open.contains(key) || key.contains("_GENERATOR_") && families.contains(family(key));
    }

    List<AccessoryNeed> needs(String key) {
        return needs.computeIfAbsent(key, id -> proven(id) ? List.of() : CraftNeeds.of(id, progress));
    }

    boolean locked(String key) {
        return shut.contains(key) && !proven(key) || AccessoryNeed.worst(needs(key)) == AccessoryNeed.State.MISSING;
    }

    /** Shopping also knows the exact percentage from a collection reward, sometimes only by name. */
    Optional<String> lock(String key, String name) {
        if (proven(key)) return Optional.empty();
        var label = pages == null ? Optional.<String>empty() : pages.lock(name);
        if (label.isEmpty() && !locked(key)) return Optional.empty();
        return label.filter(s -> !s.isEmpty()).or(() -> Optional.of(missing(key)));
    }

    boolean petLocked(String key, String name) {
        return locked(key) || !proven(key) && pages != null
                && (pages.lock(name + " Pet").isPresent() || pages.lock(name).isPresent());
    }

    String missing(String key) {
        return needs(key).stream().filter(n -> n.state() == AccessoryNeed.State.MISSING)
                .map(AccessoryNeed::text).findFirst().orElseGet(() -> check(key));
    }

    String check(String key) {
        return needs(key).stream().filter(n -> n.state() == AccessoryNeed.State.UNKNOWN)
                .map(AccessoryNeed::text).findFirst().orElse("");
    }
}
