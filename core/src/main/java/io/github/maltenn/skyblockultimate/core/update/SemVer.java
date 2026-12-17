package io.github.maltenn.skyblockultimate.core.update;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded SemVer 2.0 release number. Build metadata affects identity but never precedence. */
public record SemVer(int major, int minor, int patch, List<String> prerelease, String build)
        implements Comparable<SemVer> {
    private static final String NUMBER = "(0|[1-9][0-9]{0,8})";
    private static final String IDS = "([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*)";
    private static final Pattern VERSION = Pattern.compile("v?" + NUMBER + "\\." + NUMBER + "\\." + NUMBER
            + "(?:-" + IDS + ")?(?:\\+" + IDS + ")?");

    public SemVer {
        prerelease = List.copyOf(prerelease);
    }

    public static SemVer parse(String text) {
        return tryParse(text).orElseThrow(() -> new IllegalArgumentException("invalid release version"));
    }

    public static Optional<SemVer> tryParse(String text) {
        if (text == null || text.length() > 64) {
            return Optional.empty();
        }
        Matcher match = VERSION.matcher(text);
        if (!match.matches()) {
            return Optional.empty();
        }
        List<String> ids = match.group(4) == null ? List.of() : List.of(match.group(4).split("\\."));
        if (ids.size() > 10) {
            return Optional.empty();
        }
        for (String id : ids) {
            if (numeric(id) && (id.length() > 9 || (id.length() > 1 && id.startsWith("0")))) {
                return Optional.empty();
            }
        }
        String build = match.group(5) == null ? "" : match.group(5);
        for (String id : build.split("\\.")) {
            if (id.length() > 9 && numeric(id)) {
                return Optional.empty();
            }
        }
        return Optional.of(new SemVer(Integer.parseInt(match.group(1)), Integer.parseInt(match.group(2)),
                Integer.parseInt(match.group(3)), ids, build));
    }

    private static boolean numeric(String id) {
        return id.chars().allMatch(Character::isDigit);
    }

    public boolean isPrerelease() {
        return !prerelease.isEmpty();
    }

    int compareCore(SemVer other) {
        int order = Integer.compare(major, other.major);
        if (order == 0) {
            order = Integer.compare(minor, other.minor);
        }
        return order == 0 ? Integer.compare(patch, other.patch) : order;
    }

    @Override
    public int compareTo(SemVer other) {
        int order = compareCore(other);
        if (order != 0) {
            return order;
        }
        if (isPrerelease() != other.isPrerelease()) {
            return isPrerelease() ? -1 : 1;
        }
        for (int i = 0; i < Math.min(prerelease.size(), other.prerelease.size()); i++) {
            String left = prerelease.get(i);
            String right = other.prerelease.get(i);
            if (left.equals(right)) {
                continue;
            }
            boolean a = numeric(left);
            boolean b = numeric(right);
            if (a != b) {
                return a ? -1 : 1;
            }
            return a ? Integer.compare(Integer.parseInt(left), Integer.parseInt(right)) : left.compareTo(right);
        }
        return Integer.compare(prerelease.size(), other.prerelease.size());
    }

    @Override
    public String toString() {
        return major + "." + minor + "." + patch + (isPrerelease() ? "-" + String.join(".", prerelease) : "")
                + (build.isEmpty() ? "" : "+" + build);
    }
}
