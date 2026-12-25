package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** The Community Shop's Account and Profile Upgrades. The reference gives patterns, no whole example lines. */
final class UpgradePatterns {
    static final String SOURCE = "SkyHanni UpgradeReminder.kt fame.upgrades";

    static final TextPattern TYPE = TextPattern.of("menu.community_upgrade.type",
            "(?<type>Account|Profile) Upgrade", "Account Upgrade", "Profile Upgrade");
    static final TextPattern DURATION = TextPattern.of("menu.community_upgrade.duration",
            "Duration: (?<duration>.+)", "Duration: Instant!", "Duration: 1d");
    /** "Click to instantly upgrade!" is Skyblocker's CommunityShopAdder.java: running, with a way to pay for the rest. */
    static final TextPattern RUNNING = TextPattern.of("menu.community_upgrade.running",
            "Currently upgrading!|Click to instantly upgrade!", "Currently upgrading!", "Click to instantly upgrade!");
    static final TextPattern READY = TextPattern.of("menu.community_upgrade.ready",
            "Click to claim!", "Click to claim!");
    static final TextPattern STARTABLE = TextPattern.of("menu.community_upgrade.startable",
            "Click to start upgrade!", "Click to start upgrade!");
    static final TextPattern STARTED = TextPattern.anchored("chat.community_upgrade.started", "You started the ",
            "You started the (?<upgrade>.+) upgrade!", "You started the Minion Slots III upgrade!");
    static final TextPattern CLAIMED = TextPattern.anchored("chat.community_upgrade.claimed", "You claimed the ",
            "You claimed the (?<upgrade>.+) upgrade!", "You claimed the Minion Slots III upgrade!");

    private UpgradePatterns() {}
}
