package io.github.maltenn.skyblockultimate.api.alert;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Experimental
public interface SoundLibrary {
    @Experimental
    enum Mode { NORMAL, BUILT_IN, OFF }

    @Experimental
    record SoundSetup(Mode mode, double volume, Map<String, SoundChoice> routes) {
        public static final SoundSetup DEFAULT = new SoundSetup(Mode.NORMAL, 1, Map.of());

        public SoundSetup {
            Objects.requireNonNull(mode);
            volume = Double.isFinite(volume) ? Math.clamp(volume, 0, 1) : 1;
            routes = Map.copyOf(routes);
        }
    }

    @Experimental
    interface Listener {
        void played(SoundChoice choice);
        void missing(String name, String route);
        default void initialized(long files) {}
        void rescanned(long files);
    }

    default Subscription listen(Listener listener) { return () -> {}; }
    List<String> files();
    boolean filesAvailable();
    String folder();
    void rescan();
    void configure(SoundSetup setup);
    SoundSetup setup();
}
