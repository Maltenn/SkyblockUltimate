package io.github.maltenn.skyblockultimate.platform.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import net.minecraft.world.entity.animal.parrot.Parrot;
import org.junit.jupiter.api.Test;

class ParrotVariantTest {
    @Test void watchedParrotNamesAndReadFailure() {
        assertEquals(List.of("red_blue", "blue", "green", "yellow_blue", "gray"),
                Arrays.stream(Parrot.Variant.values()).map(v -> EntityCapture.parrotVariant(() -> v)).toList());
        assertEquals("", EntityCapture.parrotVariant(() -> null));
        assertEquals("", EntityCapture.parrotVariant(() -> { throw new NoSuchMethodError(); }));
    }
}
