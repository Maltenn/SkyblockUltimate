package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Look;
import org.junit.jupiter.api.Test;

class AngleModelTest {
    @Test
    void lanes() {
        Layout straight = SpeedModel.defaultLayout("Melon");
        assertEquals(26.57, AngleModel.yawOffset(2), .01);
        assertEquals(-180, AngleModel.targetYaw(178, straight));
        assertEquals(0, AngleModel.targetYaw(2, straight));
        assertEquals(-90, AngleModel.targetYaw(-88, straight));
        assertEquals(45, AngleModel.targetYaw(40, new Layout(1, true, -5, 5)));
        assertEquals(-26.57, AngleModel.targetYaw(-20, new Layout(2, true, -5, 5)), .01);
        assertEquals(2, AngleModel.yawError(179, -179));
        assertEquals(-2, AngleModel.yawError(-179, 179));
    }

    @Test
    void pitchAndTolerance() {
        var band = new AngleModel.Target(90, -60, -50);
        assertEquals(AngleModel.Status.ON, AngleModel.status(new Look(91, -55), band, 1));
        assertEquals(AngleModel.Status.CLOSE, AngleModel.status(new Look(93, -47), band, 1));
        assertEquals(AngleModel.Status.OFF, AngleModel.status(new Look(93.1f, -55), band, 1));
        var exact = new AngleModel.Target(90, -60, -60);
        assertEquals(AngleModel.Status.OFF, AngleModel.status(new Look(90, -55), exact, 1));
    }
}
