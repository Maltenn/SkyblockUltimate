package io.github.maltenn.skyblockultimate.api.world;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Visible armor-stand name in plain text. */
@Experimental
public record NameTag(int id, String text, Vec3 position) {}
