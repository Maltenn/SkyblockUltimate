package io.github.maltenn.skyblockultimate.features.everyday.profile;

import com.google.gson.Gson;
import java.util.*;

final class ProfileSheetCodec {
    private static final Gson JSON = new Gson();

    /** The text written or read last with what it says, so the next island does not take it apart again. */
    private record Read(String json, List<ProfileSheet> sheets) { }
    private static volatile Read last = new Read("", List.of());
    /** The same for the open profile's own text. */
    private static volatile Read open = last;

    static String save(ProfileSheet sheet) {
        String json = JSON.toJson(sheet);
        open = new Read(json, List.of(sheet));
        return json;
    }

    static String save(Collection<ProfileSheet> sheets) {
        var saved = List.copyOf(sheets);
        String json = JSON.toJson(saved);
        last = new Read(json, saved);
        return json;
    }

    static ProfileSheet load(String json) {
        var known = open;
        if (!known.sheets.isEmpty() && known.json.equals(json)) return known.sheets.getFirst();
        try {
            return Objects.requireNonNull(JSON.fromJson(json, ProfileSheet.class));
        } catch (RuntimeException malformed) {
            return ProfileSheet.empty("", "");
        }
    }

    static List<ProfileSheet> summaries(String json) {
        var known = last;
        if (known.json.equals(json)) return known.sheets;
        try {
            var sheets = List.of(JSON.fromJson(json, ProfileSheet[].class));
            last = new Read(json, sheets);
            return sheets;
        } catch (RuntimeException malformed) {
            return List.of();
        }
    }
}
