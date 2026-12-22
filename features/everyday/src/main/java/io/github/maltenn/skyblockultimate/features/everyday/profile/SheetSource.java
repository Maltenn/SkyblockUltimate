package io.github.maltenn.skyblockultimate.features.everyday.profile;

import java.util.Optional;

/** A future opt-in remote source can return the same versioned sheet. */
interface SheetSource {
    Optional<ProfileSheet> own(String key);
}
