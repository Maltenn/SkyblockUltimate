package io.github.maltenn.skyblockultimate.core.alert;

import io.github.maltenn.skyblockultimate.api.alert.Alerts;
import io.github.maltenn.skyblockultimate.api.alert.SoundChoice;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary.Mode;
import io.github.maltenn.skyblockultimate.api.alert.SoundLibrary.SoundSetup;
import java.util.List;
import java.util.Optional;

/** Pure decision over the last scan. The caller handles reporting and output. */
record SoundRouter(SoundSetup setup, List<String> files) {
    record Decision(Optional<SoundChoice> choice, double volume, String route, Optional<String> missing) {}

    Decision resolve(String key, Alerts.Sound cue) {
        return resolve(key, SoundChoice.of(cue));
    }

    Decision resolve(String key, SoundChoice original) {
        SoundChoice fallback = SoundChoice.of(original.cue().orElse(Alerts.Sound.PING));
        SoundChoice choice = original;
        String route = key;
        if (setup.mode() == Mode.BUILT_IN && original.kind() != SoundChoice.Kind.NONE) {
            choice = fallback;
        } else if (setup.mode() == Mode.NORMAL) {
            if (!setup.routes().containsKey(key) && original.cue().isPresent()) route = "cue:" + original.name();
            choice = setup.routes().getOrDefault(route, original);
        }
        if (setup.mode() == Mode.OFF || choice.kind() == SoundChoice.Kind.NONE) {
            return new Decision(Optional.empty(), 0, route, Optional.empty());
        }
        Optional<String> missing = Optional.empty();
        if (choice.kind() == SoundChoice.Kind.FILE && !files.contains(choice.name())) {
            missing = Optional.of(choice.name());
            choice = fallback;
        }
        return new Decision(Optional.of(choice), choice.volume() * setup.volume(), route, missing);
    }
}
