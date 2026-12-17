package io.github.maltenn.skyblockultimate.features.dungeons;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.dungeons.DoorScan.Kind.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import io.github.maltenn.skyblockultimate.features.dungeons.KeyStands.KeyStand;

class KeyStandsTest {
    @Test
    void exactNamesOnly() {
        Vec3 p = new Vec3(1, 2, 3);
        var tags = List.of(" Wither Key ", "Blood Key", "Wither Key Holder", "blood key", "Key", "A Blood Key")
                .stream().map(text -> new NameTag(1, text, p)).toList();
        assertEquals(List.of(new KeyStand(WITHER, p), new KeyStand(BLOOD, p)), KeyStands.find(tags));
    }
}
