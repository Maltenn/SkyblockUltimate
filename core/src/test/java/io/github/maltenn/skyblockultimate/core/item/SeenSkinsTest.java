package io.github.maltenn.skyblockultimate.core.item;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SeenSkinsTest {
    private final SeenSkins skins = new SeenSkins();

    @Test
    void anAnimatedSkinKeepsItsFirstPicture() {
        assertTrue(skins.skin("PET:GUARDIAN").isEmpty());
        skins.put("PET:GUARDIAN", "one");
        int revision = skins.revision();
        skins.put("PET:GUARDIAN", "two");
        skins.put("PET:SQUID", "");
        assertEquals("one", skins.skin("PET:GUARDIAN").orElseThrow());
        assertTrue(skins.skin("PET:SQUID").isEmpty());
        assertEquals(revision, skins.revision());
    }

    @Test
    void theOldestGoesWhenFull() {
        for (int i = 0; i <= SeenSkins.LIMIT; i++) skins.put("PET:" + i, "skin" + i);
        assertTrue(skins.skin("PET:0").isEmpty());
        assertEquals("skin1", skins.skin("PET:1").orElseThrow());
        assertEquals("skin" + SeenSkins.LIMIT, skins.skin("PET:" + SeenSkins.LIMIT).orElseThrow());
    }
}
