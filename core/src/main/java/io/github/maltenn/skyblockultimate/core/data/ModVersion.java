package io.github.maltenn.skyblockultimate.core.data;

import io.github.maltenn.skyblockultimate.core.update.SemVer;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A mod version, major.minor.patch, with the pre-release part of its suffix ({@code alpha.5}) if it has one. Ordered as
 * SemVer orders them: {@code 0.1.0-alpha.2}, {@code 0.1.0-alpha.10}, {@code 0.1.0}. Build metadata after a {@code +}
 * is ignored. What a version without suffix means as the end of a range is up to {@link VersionRange}.
 */
public record ModVersion(int major, int minor, int patch, List<String> prerelease) implements Comparable<ModVersion> {
    private static final Pattern FORMAT = Pattern.compile("(\\d{1,4})\\.(\\d{1,4})\\.(\\d{1,4})((?:-[^+]*)?)(?:\\+.*)?");

    public ModVersion {
        prerelease = List.copyOf(prerelease);
    }

    /** @throws IllegalArgumentException also for a suffix that is not SemVer: guessing could switch off the wrong mods */
    public static ModVersion parse(String text) {
        Matcher m = match(text);
        return of(m, suffix(m).orElseThrow(() -> new IllegalArgumentException("not a version: '" + text + "'")));
    }

    /** The version of this mod. An odd suffix, say of somebody's own build, must not cost it all live data. */
    public static ModVersion installed(String text) {
        Matcher m = match(text);
        return of(m, suffix(m).orElse(List.of()));
    }

    private static Matcher match(String text) {
        Matcher m = FORMAT.matcher(text);
        if (!m.matches()) {
            throw new IllegalArgumentException("not a version: '" + text + "'");
        }
        return m;
    }

    private static Optional<List<String>> suffix(Matcher m) {
        return SemVer.tryParse("0.0.0" + m.group(4)).map(SemVer::prerelease);
    }

    private static ModVersion of(Matcher m, List<String> prerelease) {
        return new ModVersion(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)),
                prerelease);
    }

    /** By major.minor.patch alone. */
    int compareNumbers(ModVersion o) {
        if (major != o.major) {
            return Integer.compare(major, o.major);
        }
        if (minor != o.minor) {
            return Integer.compare(minor, o.minor);
        }
        return Integer.compare(patch, o.patch);
    }

    @Override
    public int compareTo(ModVersion o) {
        return semVer().compareTo(o.semVer());
    }

    private SemVer semVer() {
        return new SemVer(major, minor, patch, prerelease, "");
    }

    @Override
    public String toString() {
        return semVer().toString();
    }
}
