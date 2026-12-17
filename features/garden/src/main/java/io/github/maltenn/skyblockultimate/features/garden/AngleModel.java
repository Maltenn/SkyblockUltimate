package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.world.Look;

final class AngleModel {
    enum Status { ON, CLOSE, OFF }

    record Target(float yaw, float low, float high) {
        float pitchError(float pitch) {
            return Math.clamp(pitch, low, high) - pitch;
        }
    }

    private AngleModel() {}

    static double yawOffset(double k) {
        return Math.toDegrees(Math.atan(1 / k));
    }

    static float relative(float yaw) {
        return yaw - 90 * Math.round(yaw / 90);
    }

    static float targetYaw(float currentYaw, Layout layout) {
        float offset = layout.diagonal() ? (float) yawOffset(layout.blocksPerStep()) : 0;
        return nearest(currentYaw, Math.copySign(Math.min(offset, 90 - offset), relative(currentYaw)));
    }

    static float nearest(float yaw, float offset) {
        float target = 90 * Math.round((yaw - offset) / 90) + offset;
        return target >= 180 ? target - 360 : target < -180 ? target + 360 : target;
    }

    static float yawError(float current, float target) {
        float delta = target - current;
        return delta >= 180 ? delta - 360 : delta < -180 ? delta + 360 : delta;
    }

    static Status status(Look look, Target target, float tolerance) {
        return status(look, target, tolerance, tolerance);
    }

    static Status status(Look look, Target target, float yawTolerance, float pitchTolerance) {
        float distance = Math.max(Math.abs(yawError(look.yaw(), target.yaw())) / yawTolerance,
                Math.abs(target.pitchError(look.pitch())) / pitchTolerance);
        return distance <= 1 ? Status.ON : distance <= 3 ? Status.CLOSE : Status.OFF;
    }
}
