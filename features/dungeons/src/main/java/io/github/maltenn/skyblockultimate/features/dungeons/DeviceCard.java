package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.ui.Tone;

final class DeviceCard {
    private DeviceCard() {}

    static Devices.Card targets(long hits, boolean up, boolean polling, boolean done) {
        String count = hits == 0 ? "Ready" : (polling ? "~" : "") + hits + (hits == 1 ? " hit" : " hits");
        return new Devices.Card("Target Practice", count,
                up ? "Shoot the green block" : "Wait for the next target",
                done ? "Done" : "Shooting", done ? Tone.SUCCESS : Tone.ACCENT);
    }

    static Devices.Card lights(int left, boolean done) {
        String count = left + " left";
        return new Devices.Card("Lights On", count, "Flip the outlined levers",
                done ? "Done" : count, done ? Tone.SUCCESS : Tone.ACCENT);
    }
}
