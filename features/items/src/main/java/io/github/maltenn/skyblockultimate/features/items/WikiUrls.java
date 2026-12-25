package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.link.Links.Link;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

record WikiUrls(Link page, Link search, boolean fallback) {
    private static final String FANDOM = "https://hypixel-skyblock.fandom.com/wiki/";
    private static final String OFFICIAL = "https://hypixelskyblock.minecraft.wiki/";

    static WikiUrls build(String destination, String page, String search, WikiTitles.WikiTarget target) {
        String title = encodeTitle(target.title());
        String query = URLEncoder.encode(target.query(), StandardCharsets.UTF_8);
        if (destination.equals("official")) {
            return pair(OFFICIAL + "w/" + encodeTitle(target.plain()), OFFICIAL + "index.php?search=" + query, false);
        }
        boolean custom = destination.equals("custom");
        if (custom && valid(page, "{title}") && valid(search, "{query}")) {
            try {
                return pair(expand(page, title, query), expand(search, title, query), false);
            } catch (IllegalArgumentException invalid) {
                // A malformed URI invalidates the pair together.
            }
        }
        return pair(FANDOM + title, FANDOM + "Special:Search?query=" + query + "&scope=internal", custom);
    }

    private static boolean valid(String template, String placeholder) {
        // Keep stack text out of the authority, even for a user-defined template.
        if (!template.startsWith("https://") || !template.contains(placeholder)) return false;
        int first = template.indexOf('{');
        return template.substring(8, first).chars().anyMatch(c -> c == '/' || c == '?' || c == '#');
    }

    private static String expand(String template, String title, String query) {
        return template.replace("{title}", title).replace("{query}", query);
    }

    private static WikiUrls pair(String page, String search, boolean fallback) {
        return new WikiUrls(new Link("Page", URI.create(page)), new Link("Search", URI.create(search)), fallback);
    }

    private static String encodeTitle(String title) {
        var encoded = new StringBuilder();
        var hex = HexFormat.of().withUpperCase();
        for (byte b : title.replace(' ', '_').getBytes(StandardCharsets.UTF_8)) {
            if (b >= 'a' && b <= 'z' || b >= 'A' && b <= 'Z' || b >= '0' && b <= '9' || "_-.()".indexOf(b) >= 0) {
                encoded.append((char) b);
            } else {
                encoded.append('%').append(hex.toHexDigits(b));
            }
        }
        return encoded.toString();
    }
}
