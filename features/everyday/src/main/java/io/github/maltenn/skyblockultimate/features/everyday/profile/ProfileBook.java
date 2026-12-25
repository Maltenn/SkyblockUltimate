package io.github.maltenn.skyblockultimate.features.everyday.profile;

import java.util.*;
import java.util.function.UnaryOperator;

final class ProfileBook implements SheetSource {
    private final LinkedHashMap<String, ProfileSheet> sheets = new LinkedHashMap<>();
    private ProfileSheet current = ProfileSheet.empty("", "");
    private int cap;
    private boolean passing;
    /** Makes the open profile's newest sheet from the one before, once somebody asks: a purse changes all day. */
    private UnaryOperator<ProfileSheet> waiting;

    ProfileBook(String json, int cap) {
        for (var sheet : ProfileSheetCodec.summaries(json)) sheets.put(sheet.key(), sheet.summary());
        limit(cap);
    }

    void limit(int keep) {
        cap = Math.max(1, keep);
        // Every warp shows the name before the ID. That passing sheet must not push out a saved profile.
        while (sheets.size() > cap + (passing ? 1 : 0)) sheets.pollFirstEntry();
    }

    void changed(UnaryOperator<ProfileSheet> next) { waiting = next; }

    private void settle() {
        if (waiting == null) return;
        var next = waiting;
        waiting = null;
        update(next.apply(current));
    }

    void update(ProfileSheet sheet) {
        waiting = null;
        current = sheet;
        if (!sheet.key().isBlank()) sheets.putLast(sheet.key(), sheet);
        limit(cap);
    }

    void forget(String key) {
        settle();
        sheets.remove(key);
        if (current.key().equals(key)) current = ProfileSheet.empty("", "");
    }

    void select(String key, String name, ProfileSheet saved) { select(key, name, saved, false); }

    void select(String key, String name, ProfileSheet saved, boolean nameOnly) {
        settle();
        passing = nameOnly;
        if (!current.key().isBlank()) sheets.put(current.key(), current.summary());
        var prior = sheets.getOrDefault(key, ProfileSheet.empty(key, name));
        update(saved.key().equals(key) && saved.seen() >= prior.seen() ? saved : prior);
    }

    /** Those of the open profile, which no change of its values touches. */
    String key() { return current.key(); }
    String name() { return current.name(); }
    int size() { return sheets.size(); }

    ProfileSheet current() {
        settle();
        return current;
    }

    List<ProfileSheet> profiles() {
        settle();
        return List.copyOf(sheets.reversed().values());
    }

    String save() {
        settle();
        return ProfileSheetCodec.save(sheets.values().stream().map(ProfileSheet::summary).toList());
    }

    @Override public Optional<ProfileSheet> own(String key) {
        settle();
        return Optional.ofNullable(sheets.get(key));
    }
}
