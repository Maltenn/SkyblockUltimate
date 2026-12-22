package io.github.maltenn.skyblockultimate.features.everyday;

import java.util.SplittableRandom;

record StreamerIds(long salt) {
    private static int prefix(String id) {
        return id.startsWith("mini") || id.startsWith("mega") ? 4 : 1;
    }

    String dots(String id) {
        int n = prefix(id);
        return id.substring(0, n) + "•".repeat(id.length() - n);
    }

    String fake(String id) {
        int n = prefix(id);
        long hash = salt;
        for (int i = n; i < id.length(); i++)
            hash = Long.rotateLeft(hash ^ id.charAt(i), 23) * 0x9e3779b97f4a7c15L;
        var random = new SplittableRandom(hash);
        char[] result = id.toCharArray();
        boolean changed = false;
        for (int i = n; i < result.length; i++) {
            char c = result[i];
            if (c >= '0' && c <= '9') result[i] = (char) ('0' + random.nextInt(10));
            if (c >= 'A' && c <= 'Z') result[i] = (char) ('A' + random.nextInt(26));
            changed |= result[i] != c;
        }
        if (changed) return new String(result);
        for (int i = n; i < result.length; i++) {
            char c = result[i];
            if (c >= '0' && c <= '9' || c >= 'A' && c <= 'Z') {
                result[i] = (char) (c == '9' || c == 'Z' ? c - 1 : c + 1);
                return new String(result);
            }
        }
        return dots(id);
    }
}
