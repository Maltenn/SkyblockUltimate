package io.github.maltenn.skyblockultimate.core.data;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A mod version, major.minor.patch. A suffix such as {@code -SNAPSHOT} is ignored. */
public record ModVersion(int major, int minor, int patch) implements Comparable<ModVersion> {
    private static final Pattern FORMAT = Pattern.compile("(\\d{1,4})\\.(\\d{1,4})\\.(\\d{1,4})(?:[-+].*)?");

    public static ModVersion parse(String text) {
        Matcher m = FORMAT.matcher(text);
        if (!m.matches()) {
            throw new IllegalArgumentException("not a version: '" + text + "'");
        }
        return new ModVersion(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
    }

    @Override
    public int compareTo(ModVersion o) {
        if (major != o.major) {
            return Integer.compare(major, o.major);
        }
        if (minor != o.minor) {
            return Integer.compare(minor, o.minor);
        }
        return Integer.compare(patch, o.patch);
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch;
    }
}
