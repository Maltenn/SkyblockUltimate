package io.github.maltenn.skyblockultimate.core.diagnostics;

import io.github.maltenn.skyblockultimate.api.feature.GameContext;
import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.core.FeatureManager.FeatureHealth;
import io.github.maltenn.skyblockultimate.core.data.KillSwitchEntry;
import io.github.maltenn.skyblockultimate.core.diagnostics.RecentProblems.Problem;
import java.util.List;
import java.util.Map;

/** Client-thread snapshot consumed immediately by DiagnosticsReport. */
public record DiagnosticsInput(Versions versions, List<ModInfo> mods, List<HookLine> hooks, DataLine data,
        List<FeatureHealth> features, List<SettingLine> settings, Location location, Patterns patterns,
        Session session, List<Problem> problems, List<String> hints, long generatedAtMillis) {
    public record Versions(String mod, String minecraft, String loader, String fabricApi, String java,
            String vendor, String os, String arch, boolean development) {}
    public record ModInfo(String id, String version) {}
    public record HookLine(String name, String status, String detail) {}
    public record DataLine(long sequence, String origin, boolean signatureOk, String lastCheck,
            Map<String, String> problems, List<KillSwitchEntry> featureKills, List<String> patternKills,
            List<String> patternOverrides) {}
    public record SettingLine(String id, String value, String defaultValue, boolean overridden) {
        /** A fixed choice is a public option ID. Never retain user-entered strings. */
        public static SettingLine from(Setting<?> setting, Object value, boolean overridden) {
            return from(setting, value, setting.defaultValue(), overridden);
        }

        /** @param standard what it is at when the player changes nothing */
        public static SettingLine from(Setting<?> setting, Object value, Object standard, boolean overridden) {
            return new SettingLine(setting.id().value(), display(setting, value), display(setting, standard), overridden);
        }

        private static String display(Setting<?> setting, Object value) {
            // A color setting keeps whatever was typed before it was one: only a color is sure to be no words.
            boolean words = setting.kind() == Setting.Kind.TEXT
                    || setting.kind() == Setting.Kind.COLOR && ColorCode.parse((String) value).isEmpty();
            if (words) return "<text, " + ((String) value).length() + " chars>";
            return String.valueOf(value);
        }
    }

    public record Location(GameContext context, String mode, String serverType, String lobby, String server) {
        public Location {
            if (mode == null) mode = "";
            if (serverType == null) serverType = "";
            lobby = serverLabel(lobby);
            server = serverLabel(server);
        }

        private static String serverLabel(String label) {
            if (label == null) return "";
            return label.indexOf('.') >= 0 || label.indexOf(':') >= 0 || label.indexOf('/') >= 0
                    ? "<server>" : label;
        }
    }
    public record Patterns(List<String> overridden, List<String> killed, Map<String, Long> confidence) {}
    public record Session(long processed, long dropped, boolean recording, boolean playtest,
            long uptimeMillis, long skyblockMillis) {}
}
