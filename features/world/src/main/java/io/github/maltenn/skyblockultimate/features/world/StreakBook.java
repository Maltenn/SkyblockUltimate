package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.track.SavedNumbers;
import io.github.maltenn.skyblockultimate.features.world.CreatureCatalog.Species;
import java.time.Instant;
import java.util.Optional;

final class StreakBook {
    interface Store {
        long total(String key);
        long session(String key);
        void add(String key, long amount);
        void replace(String key, long amount);
        Optional<String> label(String key);
        void setLabel(String key, String value);
    }

    record Dug(Species species, long session, long term, long profile, long since, long seconds,
               boolean backToBack, double average, boolean partial) {}

    private final Store store;
    private final CreatureCatalog catalog;

    StreakBook(Store store, CreatureCatalog catalog) {
        this.store = store;
        this.catalog = catalog;
    }

    static String term(long now) {
        return prefix(MythTerm.termYear(Instant.ofEpochMilli(now)));
    }

    static String prefix(int year) {
        return "t" + year + ".";
    }

    // Read old learned spellings alongside the canonical counter without rewriting past terms.
    long count(Species species, String scope, long now) {
        return count(species, scope.equals("session"), scope.equals("term") ? term(now) : "creature.");
    }

    /** For a list of all species, which has the same prefix for each. */
    long count(Species species, boolean session, String prefix) {
        long count = 0;
        for (String key : catalog.keys(species))
            count += session ? store.session(prefix + key) : store.total(prefix + key);
        return count;
    }

    double average(String key) {
        long found = store.total("found." + key);
        return found == 0 ? -1 : (double) store.total("streak_sum." + key) / found;
    }

    long seconds(String label, long now) {
        return store.label(label).flatMap(SavedNumbers::whole).map(time -> Math.max(0, now - time) / 1000).orElse(-1L);
    }

    /**
     * Another of the species you just dug, hatched from your cocoon. It is a creature to fight, so it
     * joins the counts, but nothing was dug for it: every streak and average keeps its value.
     */
    void hatched(Species species, long now) {
        count(species, term(now));
        store.add("cocoon." + species.key(), 1);
        store.add("cocoons", 1);
        store.add(term(now) + "cocoons", 1);
    }

    long cocoons(String scope, long now) {
        return switch (scope) {
            case "session" -> store.session("cocoons");
            case "term" -> store.total(term(now) + "cocoons");
            default -> store.total("cocoons");
        };
    }

    private void count(Species species, String term) {
        store.add("all", 1);
        store.add("creature." + species.key(), 1);
        store.add(term + "all", 1);
        store.add(term + species.key(), 1);
    }

    Dug dug(Species species, Optional<String> griffin, long now) {
        String key = species.key();
        String term = term(now);
        count(species, term);
        for (Species rare : catalog.rares()) {
            String start = "start." + rare.key();
            if (store.label(start).isEmpty()) store.setLabel(start, Long.toString(now));
            if (!rare.key().equals(key) && rare.eligible(griffin)) store.add("since." + rare.key(), 1);
        }

        long since = -1;
        long seconds = -1;
        boolean partial = false;
        boolean consecutive = false;
        if (species.rare()) {
            since = store.total("since." + key);
            seconds = seconds("last." + key, now);
            partial = store.total("found." + key) == 0;
            consecutive = !partial && since == 0;
            if (!partial && (store.total("found." + key) == 1 || since < store.total("best." + key)))
                store.replace("best." + key, since);
            if (partial || since > store.total("worst." + key)) store.replace("worst." + key, since);
            store.replace("since." + key, 0);
            store.add("found." + key, 1);
            store.add("streak_sum." + key, since);
            if (consecutive) store.add("b2b." + key, 1);
            store.setLabel("last." + key, Long.toString(now));
        }
        return new Dug(species, count(species, "session", now), count(species, "term", now),
                count(species, "profile", now), since, seconds, consecutive, species.rare() ? average(key) : -1, partial);
    }
}
