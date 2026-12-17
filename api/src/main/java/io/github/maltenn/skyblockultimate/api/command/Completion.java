package io.github.maltenn.skyblockultimate.api.command;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Optional;

@Experimental
public record Completion(String text, Optional<String> tooltip, double boost, boolean dim) {}
