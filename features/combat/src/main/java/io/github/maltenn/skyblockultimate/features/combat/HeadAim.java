package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

/** Angular separation on the sphere, including when looking almost straight up or down. */
record HeadAim(double yaw, double pitch, double error) {
    static HeadAim from(Vec3 eye, Look look, Vec3 point) {
        double dx = point.x() - eye.x();
        double dy = point.y() - eye.y();
        double dz = point.z() - eye.z();
        double horizontal = Math.hypot(dx, dz);
        double yaw = horizontal == 0 ? 0 : Math.toDegrees(Math.atan2(-dx, dz)) - look.yaw();
        if (yaw >= 180) yaw -= 360;
        if (yaw < -180) yaw += 360;
        double pitch = -Math.atan2(dy, horizontal);
        double view = Math.toRadians(look.pitch());
        double dot = Math.sin(view) * Math.sin(pitch)
                + Math.cos(view) * Math.cos(pitch) * Math.cos(Math.toRadians(yaw));
        return new HeadAim(yaw, Math.toDegrees(pitch) - look.pitch(),
                Math.toDegrees(Math.acos(Math.clamp(dot, -1, 1))));
    }

    static boolean onTarget(double errorDeg, double distance, double toleranceDeg) {
        return errorDeg <= Math.toDegrees(Math.atan2(.3, distance)) + toleranceDeg;
    }

    static String direction(double yawErr, double pitchErr) {
        if (yawErr == 0 && pitchErr == 0) return "on";
        if (Math.abs(yawErr) > Math.abs(pitchErr)) return yawErr < 0 ? "left" : "right";
        return pitchErr < 0 ? "up" : "down";
    }
}
