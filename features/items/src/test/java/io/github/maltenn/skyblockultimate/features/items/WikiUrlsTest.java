package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WikiUrlsTest {
    private static final String BASE = "https://hypixel-skyblock.fandom.com/wiki/";
    private static final WikiTitles.WikiTarget TARGET = new WikiTitles.WikiTarget("Aspect of the End", "My Sword");

    @Test
    void fandomEncoding() {
        var urls = WikiUrls.build("fandom", "", "", TARGET);
        assertEquals(BASE + "Aspect_of_the_End", urls.page().uri().toString());
        assertEquals(BASE + "Special:Search?query=My+Sword&scope=internal", urls.search().uri().toString());
        var special = new WikiTitles.WikiTarget("Farmer's Boots (Mr. ?)&/%é", "a+b & c");
        var encoded = WikiUrls.build("fandom", "", "", special);
        assertEquals(BASE + "Farmer%27s_Boots_(Mr._%3F)%26%2F%25%C3%A9", encoded.page().uri().toString());
        assertTrue(encoded.search().uri().toString().contains("query=a%2Bb+%26+c&"));
    }

    @Test
    void otherDestinations() {
        var old = WikiUrls.build("official", "", "", TARGET);
        assertEquals("https://hypixelskyblock.minecraft.wiki/w/Aspect_of_the_End", old.page().uri().toString());
        assertEquals("https://hypixelskyblock.minecraft.wiki/index.php?search=My+Sword", old.search().uri().toString());
        var book = new WikiTitles.WikiTarget("Looting Enchantment", "Enchanted Book", "Looting");
        assertEquals("https://hypixelskyblock.minecraft.wiki/w/Looting",
                WikiUrls.build("official", "", "", book).page().uri().toString());
        assertEquals(BASE + "Looting_Enchantment", WikiUrls.build("fandom", "", "", book).page().uri().toString());
        var custom = WikiUrls.build("custom", "https://x.org/{title}?q={query}", "https://x.org/?s={query}", TARGET);
        assertEquals("https://x.org/Aspect_of_the_End?q=My+Sword", custom.page().uri().toString());
        assertEquals("https://x.org/?s=My+Sword", custom.search().uri().toString());
    }

    @Test
    void invalidPairFallsBackTogether() {
        for (String page : new String[]{"http://x.org/{title}", "https://x.org/", "https://bad host/{title}",
                "https://{title}.org/"}) {
            var urls = WikiUrls.build("custom", page, "https://x.org/{query}", TARGET);
            assertTrue(urls.fallback());
            assertTrue(urls.page().uri().toString().startsWith(BASE));
            assertTrue(urls.search().uri().toString().startsWith(BASE));
        }
    }
}
