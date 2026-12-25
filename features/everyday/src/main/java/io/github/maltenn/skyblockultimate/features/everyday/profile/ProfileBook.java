package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.skyblock.Profiles;
import java.util.*;

final class ProfileBook implements SheetSource {
    private final LinkedHashMap<String, ProfileSheet> sheets = new LinkedHashMap<>();
    private ProfileSheet current = ProfileSheet.empty("", "");
    private int cap;
    private boolean passing;

    ProfileBook(String json, int cap) {
        for (var sheet : ProfileSheetCodec.summaries(json)) sheets.put(sheet.key(), sheet.summary());
        limit(cap);
    }

    void limit(int keep) {
        cap = Math.max(1, keep);
        // Every warp shows the name before the ID. That passing sheet must not push out a saved profile.
        while (sheets.size() > cap + (passing ? 1 : 0)) sheets.pollFirstEntry();
    }

    void update(ProfileSheet sheet) {
        current = sheet;
        if (!sheet.key().isBlank()) sheets.putLast(sheet.key(), sheet);
        limit(cap);
    }

    void forget(String key) {
        sheets.remove(key);
        if (current.key().equals(key)) current = ProfileSheet.empty("", "");
    }

    void select(String key, String name, ProfileSheet saved) { select(key, name, saved, false); }

    void select(String key, String name, ProfileSheet saved, boolean nameOnly) {
        passing = nameOnly;
        if (!current.key().isBlank()) sheets.put(current.key(), current.summary());
        var prior = sheets.getOrDefault(key, ProfileSheet.empty(key, name));
        update(saved.key().equals(key) && saved.seen() >= prior.seen() ? saved : prior);
    }

    ProfileSheet current() { return current; }
    List<ProfileSheet> profiles() { return List.copyOf(sheets.reversed().values()); }
    /** Whether {@code /sbu pv} offers it already: by its key, or while only the name is known by a profile of that name. */
    boolean lists(String key, String name) {
        if (sheets.containsKey(key)) return true;
        if (!ProfileSheet.empty(key, name).provisional()) return false;
        for (var sheet : sheets.values()) {
            if (sheet.name().equals(name) && Profiles.alpha(sheet.key()) == Profiles.alpha(key)) return true;
        }
        return false;
    }
    int count() { return sheets.size(); }
    String save() { return ProfileSheetCodec.save(sheets.values().stream().map(ProfileSheet::summary).toList()); }
    @Override public Optional<ProfileSheet> own(String key) { return Optional.ofNullable(sheets.get(key)); }
}
