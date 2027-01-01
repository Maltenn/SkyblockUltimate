package io.github.maltenn.skyblockultimate.features.everyday.profile;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.Row;
import io.github.maltenn.skyblockultimate.features.everyday.profile.ProfileSheet.Page;
import java.util.*;

final class ProfileSheetCodec {
    private static final Gson JSON = new Gson();

    private static final Set<String> PAGES = Arrays.stream(Page.values()).map(Page::name)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    // The previous reader rejects the entire sheet (or list of profiles) on an unknown page.
    // Keep newer pages in a sibling field that it skips. No row is stored twice.
    private record Stored(int v, String key, String name, String mode, long seen, Map<String, Row> rows,
                          Map<String, SkillReaders.Skill> skills, long worth, long sackTotal, Map<String, Row> extraRows) {}

    private static String encode(ProfileSheet sheet) {
        if (sheet.rows().values().stream().noneMatch(row -> row.page() == Page.COLLECTIONS)) return JSON.toJson(sheet);
        var rows = new LinkedHashMap<String, Row>();
        var extra = new LinkedHashMap<String, Row>();
        sheet.rows().forEach((key, row) -> (row.page() == Page.COLLECTIONS ? extra : rows).put(key, row));
        return JSON.toJson(new Stored(sheet.v(), sheet.key(), sheet.name(), sheet.mode(), sheet.seen(), rows,
                sheet.skills(), sheet.worth(), sheet.sackTotal(), extra));
    }

    private static final Gson READER = new GsonBuilder().registerTypeAdapter(ProfileSheet.class,
            (JsonDeserializer<ProfileSheet>) (json, type, context) -> {
                var tree = json.getAsJsonObject();
                var rows = tree.getAsJsonObject("rows");
                if (tree.has("extraRows")) tree.getAsJsonObject("extraRows").entrySet()
                        .forEach(e -> rows.add(e.getKey(), e.getValue()));
                rows.entrySet().removeIf(e -> !PAGES.contains(e.getValue().getAsJsonObject().get("page").getAsString()));
                return JSON.fromJson(tree, ProfileSheet.class);
            }).create();

    /** The text written or read last with what it says, so the next island does not take it apart again. */
    private record Read(String json, List<ProfileSheet> sheets, List<String> texts) {
        Read(String json, List<ProfileSheet> sheets) { this(json, sheets, List.of()); }

        /** What was written for this very sheet, or null: only the open profile's changes. */
        String text(ProfileSheet sheet) {
            for (int i = 0; i < texts.size(); i++) if (sheets.get(i) == sheet) return texts.get(i);
            return null;
        }
    }
    private static volatile Read last = new Read("", List.of());
    /** The same for the open profile's own text. */
    private static volatile Read open = last;

    static String save(ProfileSheet sheet) {
        String json = encode(sheet);
        open = new Read(json, List.of(sheet));
        return json;
    }

    static String save(Collection<ProfileSheet> sheets) {
        var saved = List.copyOf(sheets);
        var before = last;
        var text = new StringJoiner(",", "[", "]");
        var texts = new ArrayList<String>();
        for (var sheet : saved) {
            String one = before.text(sheet);
            if (one == null) one = encode(sheet);
            texts.add(one);
            text.add(one);
        }
        String json = text.toString();
        last = new Read(json, saved, texts);
        return json;
    }

    static ProfileSheet load(String json) {
        var known = open;
        if (!known.sheets.isEmpty() && known.json.equals(json)) return known.sheets.getFirst();
        try {
            return Objects.requireNonNull(READER.fromJson(json, ProfileSheet.class));
        } catch (RuntimeException malformed) {
            return ProfileSheet.empty("", "");
        }
    }

    static List<ProfileSheet> summaries(String json) {
        var known = last;
        if (known.json.equals(json)) return known.sheets;
        try {
            var sheets = List.of(READER.fromJson(json, ProfileSheet[].class));
            last = new Read(json, sheets);
            return sheets;
        } catch (RuntimeException malformed) {
            return List.of();
        }
    }
}
