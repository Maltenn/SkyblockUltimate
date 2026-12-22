package io.github.maltenn.skyblockultimate.core.presence;

import java.util.Set;

/** Public metadata for the Discord desktop application. */
public final class DiscordApp {
    // Set to the Skyblock Ultimate Discord application id (public, not a secret). See docs/guides/marc-steps.md
    public static final long ID = 0L;
    static final Set<String> IMAGES = Set.of("logo");

    private DiscordApp() {}
}
