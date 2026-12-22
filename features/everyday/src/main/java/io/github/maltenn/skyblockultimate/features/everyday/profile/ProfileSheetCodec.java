package io.github.maltenn.skyblockultimate.features.everyday.profile;

import com.google.gson.Gson;
import java.util.*;

final class ProfileSheetCodec {
    private static final Gson JSON = new Gson();

    static String save(ProfileSheet sheet) { return JSON.toJson(sheet); }
    static String save(Collection<ProfileSheet> sheets) { return JSON.toJson(sheets); }

    static ProfileSheet load(String json) {
        try {
            return Objects.requireNonNull(JSON.fromJson(json, ProfileSheet.class));
        } catch (RuntimeException malformed) {
            return ProfileSheet.empty("", "");
        }
    }

    static List<ProfileSheet> summaries(String json) {
        try {
            return List.of(JSON.fromJson(json, ProfileSheet[].class));
        } catch (RuntimeException malformed) {
            return List.of();
        }
    }
}
