package io.github.maltenn.skyblockultimate.core.diagnostics;

import io.github.maltenn.skyblockultimate.core.FeatureState;
import io.github.maltenn.skyblockultimate.core.diagnostics.DiagnosticsInput.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** All views use the same sanitized lines. Never retain the input or the secrets. */
public final class DiagnosticsReport {
    // Add entries only once support reports establish a reproducible conflict.
    private static final Set<String> KNOWN_CONFLICTS = Set.of();
    private static final int LIMIT = 1900;
    private record Section(String title, String key, boolean relevant, List<String> lines) {}

    private final List<Section> full = new ArrayList<>();
    private final List<Section> brief = new ArrayList<>();
    private final String header;
    private final String generated;

    public DiagnosticsReport(DiagnosticsInput in, Scrubber scrubber) {
        var v = in.versions();
        header = scrubber.scrub("Skyblock Ultimate " + v.mod() + " diagnostics");
        generated = scrubber.scrub("Generated " + Instant.ofEpochMilli(in.generatedAtMillis()));
        var issues = new ArrayList<String>();
        var session = in.session();
        var location = in.location();
        var context = location.context();
        var data = in.data();
        var patterns = in.patterns();

        String versions = "Minecraft " + v.minecraft() + ", Fabric Loader " + v.loader() + ", Fabric API "
                + v.fabricApi() + ", Java " + v.java() + " (" + v.vendor() + "), " + v.os() + " " + v.arch()
                + (v.development() ? " (development)" : "") + ", " + in.mods().size() + " other mods";
        add(scrubber, "Versions", "versions", List.of(versions), List.of());
        // Game settings worth a look. Not a fault of the mod, so they never count as a problem.
        if (!in.hints().isEmpty()) add(scrubber, "Game settings", "game", in.hints(), List.of());
        List<String> mods = new ArrayList<>(), conflicts = new ArrayList<>();
        for (var mod : in.mods().stream().sorted(Comparator.comparing(ModInfo::id).thenComparing(ModInfo::version)).toList()) {
            String line = mod.id() + " " + mod.version();
            (KNOWN_CONFLICTS.contains(mod.id()) ? conflicts : mods).add(line);
        }
        add(scrubber, "Other mods", "mods", conflicts, mods);

        List<String> badHooks = new ArrayList<>(), hooks = new ArrayList<>();
        for (var hook : in.hooks()) {
            boolean bad = switch (hook.status()) {
                case "WORKING" -> false;
                case "UNPROVEN" -> context.onSkyblock() && session.skyblockMillis() > 60_000;
                default -> true;
            };
            String line = (hook.name() + ": " + hook.status() + " " + hook.detail()).stripTrailing();
            (bad ? badHooks : hooks).add(line);
            if (bad) issues.add("hook " + hook.status().toLowerCase(Locale.ROOT) + " (" + hook.name() + ")");
        }
        add(scrubber, "Hooks", "hooks", badHooks, hooks);

        boolean bundled = data.origin().equalsIgnoreCase("bundled");
        boolean stale = bundled && !data.lastCheck().equals("not checked yet");
        boolean dataIssue = stale || !data.signatureOk() || data.lastCheck().startsWith("failed")
                || !data.problems().isEmpty();
        boolean changed = !data.featureKills().isEmpty() || !data.patternKills().isEmpty()
                || !data.patternOverrides().isEmpty();
        if (dataIssue) issues.add("check data release");
        if (!data.patternKills().isEmpty() || !data.patternOverrides().isEmpty()) issues.add("pattern changes");
        var dataLines = new ArrayList<String>();
        dataLines.add("Release " + data.sequence() + " (" + data.origin() + "), signature "
                + (!data.signatureOk() ? "unverified" : bundled ? "bundled with mod" : "verified")
                + ", last check: " + data.lastCheck());
        new TreeMap<>(data.problems()).forEach((key, value) -> dataLines.add(key + ": " + value));
        if (changed) dataLines.add("Feature kills " + data.featureKills().size() + ", pattern kills "
                + data.patternKills().stream().sorted().toList() + ", overrides "
                + data.patternOverrides().stream().sorted().toList());
        section(scrubber, "Data", "data", dataIssue || changed, dataLines);

        List<String> failed = new ArrayList<>(), states = new ArrayList<>();
        for (var feature : in.features()) {
            boolean off = feature.state() == FeatureState.FAILED;
            String line = feature.id() + " " + feature.state() + feature.lastError().map(error ->
                    " after " + feature.errors() + (feature.errors() == 1 ? " error" : " errors")
                            + ", last: during " + error.during()
                            + ", " + error.type() + ": " + error.message()).orElse("");
            (off ? failed : states).add(line);
            if (off) issues.add("feature off after errors (" + feature.id() + ")");
        }
        for (var kill : data.featureKills()) {
            var range = kill.versions();
            String ids = in.features().stream().filter(f -> kill.covers(f.id())).map(f -> f.id().value())
                    .collect(Collectors.joining(", "));
            String versionsAffected = range.since().map(v1 -> " from " + v1).orElse("")
                    + range.until().map(v2 -> " before " + v2).orElse("");
            failed.add(kill.target() + " killed: " + kill.reason() + " ("
                    + (versionsAffected.isEmpty() ? "all versions" : "versions" + versionsAffected) + ")"
                    + (ids.isEmpty() || ids.equals(kill.target()) ? "" : " " + ids));
            issues.add("kill switch (" + kill.target() + ")");
        }
        add(scrubber, "Features", "features", failed, states);

        List<String> overrides = new ArrayList<>(), settings = new ArrayList<>();
        for (var setting : in.settings()) {
            (setting.overridden() ? overrides : settings).add(setting.id() + " = " + setting.value()
                    + " (default " + setting.defaultValue() + ")" + (setting.overridden() ? " OVERRIDDEN" : ""));
        }
        if (!overrides.isEmpty()) issues.add(overrides.size() + " setting override(s)");
        add(scrubber, "Settings", "settings", overrides, settings);
        boolean unknown = context.onHypixel() && (context.onSkyblock() ? context.island().isEmpty()
                : location.serverType().isBlank());
        if (unknown) issues.add("unknown location");
        String place = context.onSkyblock() ? "SkyBlock, island " + context.island().orElse("unknown")
                : context.onHypixel() ? "Hypixel" : "Outside Hypixel";
        if (!location.mode().isBlank()) place += ", mode " + location.mode();
        if (!location.serverType().isBlank()) place += ", type " + location.serverType();
        if (!location.lobby().isBlank()) place += ", lobby " + location.lobby();
        if (!location.server().isBlank()) place += ", server " + location.server();
        section(scrubber, "Location", "location", unknown, List.of(place));
        section(scrubber, "Patterns", "patterns", false, List.of("Confidence " + new TreeMap<>(patterns.confidence()),
                "Overridden " + patterns.overridden().stream().sorted().toList(),
                "Disabled " + patterns.killed().stream().sorted().toList()));
        if (session.dropped() > 0) issues.add(session.dropped() + " dropped facts");
        section(scrubber, "Session", "session", session.dropped() > 0, List.of("Uptime " + session.uptimeMillis() / 1000
                + "s, facts processed " + session.processed() + ", dropped " + session.dropped()
                + ", recording " + session.recording() + ", playtest " + session.playtest()));
        var recent = in.problems().stream().map(p -> Instant.ofEpochMilli(p.atMillis()) + " " + p.owner()
                + " during " + p.during() + ": " + p.message() + " (x" + p.count() + ")").toList();
        if (!recent.isEmpty() && issues.isEmpty()) issues.add("recent session errors");
        add(scrubber, "Recent problems", "problems", recent, List.of());

        String verdict = issues.isEmpty() ? "No problems found" : issues.size()
                + (issues.size() == 1 ? " problem: " : " problems: ")
                + String.join(", ", issues.stream().limit(3).toList()) + (issues.size() > 3 ? ", ..." : "");
        var summary = new Section(scrubber.scrub("Summary"), scrubber.scrub("summary"), true, List.of(scrubber.scrub(verdict)));
        full.addFirst(summary);
        brief.addFirst(summary);
    }

    private void section(Scrubber scrubber, String title, String key, boolean relevant, List<String> lines) {
        add(scrubber, title, key, relevant ? lines : List.of(), relevant ? List.of() : lines);
    }

    private void add(Scrubber scrubber, String title, String key, List<String> important, List<String> rest) {
        title = scrubber.scrub(title);
        key = scrubber.scrub(key);
        var lines = new ArrayList<String>();
        important.forEach(line -> lines.add(scrubber.scrub(line)));
        if (!lines.isEmpty()) brief.add(new Section(title, key, true, List.copyOf(lines)));
        rest.forEach(line -> lines.add(scrubber.scrub(line)));
        full.add(new Section(title, key, !important.isEmpty(), lines.isEmpty() ? List.of(scrubber.scrub("none")) : List.copyOf(lines)));
    }

    private static List<String> lines(List<Section> sections) {
        var result = new ArrayList<String>();
        for (var section : sections) {
            result.add("== " + section.title() + " ==");
            section.lines().forEach(line -> result.add(" " + line));
        }
        return result;
    }

    public String fullText() {
        return header + " (full)\n" + generated + "\n" + String.join("\n", lines(full));
    }

    public String shortText() {
        var result = new StringBuilder("```\n").append(header).append(" (short)\n");
        var lines = lines(brief);
        int start = result.length();
        for (String line : lines) result.append(line).append('\n');
        for (int omitted = 0; ; omitted++) {
            String tail = (omitted == 0 ? "" : "... (" + omitted + " more lines, use /sbu diagnostics copy)\n") + "```";
            if (result.length() + tail.length() <= LIMIT) return result.append(tail).toString();
            if (result.length() == start) return "```\nSkyblock Ultimate diagnostics (short)\n" + tail;
            result.setLength(result.length() - lines.get(lines.size() - omitted - 1).length() - 1);
        }
    }

    public List<String> search(String term) {
        return matching(full, term.toLowerCase(Locale.ROOT));
    }

    public List<String> chatLines() {
        return matching(brief, "").stream().limit(12).toList();
    }

    private static List<String> matching(List<Section> sections, String query) {
        var result = new ArrayList<String>();
        for (var section : sections) {
            boolean all = section.title().toLowerCase(Locale.ROOT).contains(query) || section.key().contains(query);
            for (String line : section.lines()) {
                if (all || line.toLowerCase(Locale.ROOT).contains(query)) result.add("[" + section.key() + "] " + line);
            }
        }
        return List.copyOf(result);
    }
}
