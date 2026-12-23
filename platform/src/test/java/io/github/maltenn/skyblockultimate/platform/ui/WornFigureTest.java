package io.github.maltenn.skyblockultimate.platform.ui;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.lang.reflect.Modifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class WornFigureTest {
    /** The painter lives as long as the game: a level or an entity held here stays in memory after its server is left. */
    @Test
    void theFigureHoldsNoLevelAndNoEntity() {
        for (var field : WornFigure.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            assertNotEquals(Object.class, field.getType(), field.getName() + " could hold anything");
            assertFalse(Level.class.isAssignableFrom(field.getType()), field.getName());
            assertFalse(Entity.class.isAssignableFrom(field.getType()), field.getName());
        }
    }
}
