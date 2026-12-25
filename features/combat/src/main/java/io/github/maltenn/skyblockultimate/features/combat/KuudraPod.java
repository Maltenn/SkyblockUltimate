package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;

/** The three pods inside Kuudra. Places from Athen KuudraPod.kt (BSD-3-Clause, kuudra_pods.LICENSE.txt). */
enum KuudraPod {
    LEFT(new Box(new Vec3(-154, 24, -173), new Vec3(-149, 32, -169)), Box.block(-153, 27, -173)),
    MIDDLE(new Box(new Vec3(-156, 25, -157), new Vec3(-152, 32, -152)), Box.block(-156, 28, -157)),
    RIGHT(new Box(new Vec3(-170, 24, -169), new Vec3(-167, 32, -165)), Box.block(-168, 27, -169));

    /** Around the whole pod, and the one block most stunners aim at. */
    final Box box, aim;

    KuudraPod(Box box, Box aim) {
        this.box = box;
        this.aim = aim;
    }

    /** Whether these feet are where Kuudra's victim lands, or close enough to still be inside. */
    static boolean inside(Vec3 feet) {
        double x = feet.x() + 161;
        double z = feet.z() + 186;
        return feet.y() > 15 && feet.y() < 55 && x * x + z * z <= 40 * 40;
    }
}
