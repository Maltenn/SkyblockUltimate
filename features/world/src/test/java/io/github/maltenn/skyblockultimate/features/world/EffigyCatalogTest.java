package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.features.world.EffigyCatalog.Effigy;
import java.util.List;
import org.junit.jupiter.api.Test;

class EffigyCatalogTest {
    @Test
    void onlyValidData() {
        assertNotNull(EffigyCatalog.class.getResource("/data/world/blood_effigies.csv"));
        assertEquals(List.of(), EffigyCatalog.load());
        assertEquals(List.of(new Effigy(4, 1, 2, -3)), EffigyCatalog.parse(
                "# example\nindex,x,y,z,source,note\n4,1,2,-3,RECORDED,fixture"));
        assertTrue(EffigyCatalog.parse("1,2,bad,4,RECORDED,").isEmpty());
    }
}
