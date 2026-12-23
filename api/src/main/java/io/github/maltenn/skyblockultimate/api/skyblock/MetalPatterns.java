package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Shared by the evidence catalog and the Crystal Hollows chat listener. */
@Experimental
public final class MetalPatterns {
    /** Source: SkyHanni MetalDetectorSolver.kt, CrystalNucleusChatFilter.kt, Skyblocker MetalDetector.java; OBSERVED */
    public static final TextPattern FOUND = TextPattern.anchored("chat.mining.metal_found", "Metal Detector",
            "You found .+ with your Metal Detector!", "You found Gemstone Powder with your Metal Detector!",
            "You found Gemstone Powder x147 with your Metal Detector!",
            "You found ☘ Flawed Jade Gemstone x4 with your Metal Detector!",
            "You found ☘ Flawed Jade Gemstone x2 with your Metal Detector!",
            "You found \uE053 Flawed Jade Gemstone x2 with your Metal Detector!",
            "You found Scavenged Diamond Axe with your Metal Detector!",
            "You found Scavenged Emerald Hammer with your Metal Detector!");

    /** Source: SkyHanni CrystalNucleusChatFilter.kt; OBSERVED */
    public static final TextPattern PICKUP = TextPattern.of("chat.mining.metal_pickup", "PICK IT UP!", "PICK IT UP!");

    private MetalPatterns() {}
}
