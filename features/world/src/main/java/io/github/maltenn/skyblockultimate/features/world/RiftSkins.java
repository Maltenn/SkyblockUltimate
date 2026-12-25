package io.github.maltenn.skyblockultimate.features.world;

import java.util.Map;
import java.util.Set;

/**
 * Skins of the heads that Rift mobs are made of, as the hash in the skin's address.
 *
 * <p>From SkyHanni-REPO (https://github.com/SkyHanniStudios/SkyHanni-REPO), constants/Skulls.json, commit
 * cf1cf3a7c344fde3a1cff20dd811f41cff38f2d9, MIT License, Copyright (c) 2022 hannibal2; full notice in
 * data/world/area_places.LICENSE.txt. Changed: six entries taken, each decoded from its base64 text to the hash.
 * Not checked live by us.
 */
final class RiftSkins {
    /** VOLT_DOING_LIGHTNING, VOLT_FRIENDLY, VOLT_HOSTILE */
    static final Map<String, VoltWatch.State> VOLT = Map.of(
            "e1b1bfb536b6416b26a283d2d8ad4b1771bbe5b76896e2727d5e833bc894982d", VoltWatch.State.CHARGING,
            "7aea6251e58e3d20552a035d424561eaee083feacd1e6cb3c2a5cf945ce6d76e", VoltWatch.State.FRIENDLY,
            "8f9ede970d40c5b245cbd651349ee166f695d250345f8f0e63fcb10cfb5a2b78", VoltWatch.State.HOSTILE);
    /** MOB_ODONATA */
    static final String ODONATA = "9fd806defdfdf59b1f2609c8ee364666de66127a623415b5430c9358c601ef7c";
    /** VERMIN_FLY, VERMIN_SPIDER. Silverfish are the vanilla mob. */
    static final String FLY = "7eefcb90c1030cbaff62790e690158fd18639cca5fe1f72442bd9efd5aaf422a",
            SPIDER = "8fdf62d4e03ca594c8cd21dd175327f1cf77c4bc057a0959603d83a68ba27008";
    static final Set<String> VERMIN = Set.of(FLY, SPIDER);

    private RiftSkins() {}
}
