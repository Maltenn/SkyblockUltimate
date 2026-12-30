package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ObtainTextTest {
    private static String read(String raw) { return ObtainText.read(raw, id -> id.equals("CROPIE") ? "Cropie" : id); }

    @Test void namesTakeThePlaceOfTheBraces() {
        assertEquals("Sold by Baker in the Hub.", read("Sold by {npc:baker} in {region:hub}."));
        assertEquals("Crafted from Cropies.", read("%%green%%Crafted from {item:CROPIE|s}%%gray%%."));
        assertEquals("Reach Wolf Slayer 6 in the Spider's Den", read("Reach {slayer:wolf} 6 in the {region:spiders_den}"));
        assertEquals("Found in the Rift.", read("Found in the {region:rift}."));
    }
}
