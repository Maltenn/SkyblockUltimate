package io.github.maltenn.skyblockultimate.core.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.ToolKeys;
import io.github.maltenn.skyblockultimate.core.ClientThread;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

/** Who lets the tool keys count. The keys themselves live in the platform. */
public final class ToolKeyRegistry implements ToolKeys {
    private final ClientThread thread;
    private final List<Gate> gates = new ArrayList<>();
    private boolean available;

    public ToolKeyRegistry(ClientThread thread) {
        this.thread = thread;
    }

    private final class Gate implements Subscription {
        private final BooleanSupplier holding;

        private Gate(BooleanSupplier holding) {
            this.holding = holding;
        }

        @Override
        public void close() {
            thread.check("ToolKeys.close");
            gates.remove(this);
        }
    }

    @Override
    public Subscription during(BooleanSupplier holding) {
        thread.check("ToolKeys.during");
        Gate gate = new Gate(Objects.requireNonNull(holding));
        gates.add(gate);
        return gate;
    }

    @Override
    public boolean available() {
        return available;
    }

    public void report(boolean healthy) {
        thread.check("ToolKeys.report");
        available = healthy;
    }

    /** Whether anybody still wants the keys: false at once when the last feature stops. */
    public boolean wanted() {
        return !gates.isEmpty();
    }

    /** Whether the right tool is in hand. A gate that fails is shut and thrown out, so a broken feature holds no key. */
    public boolean holding() {
        for (Gate gate : List.copyOf(gates)) {
            try {
                if (gate.holding.getAsBoolean()) return true;
            } catch (RuntimeException | LinkageError broken) {
                gates.remove(gate);
            }
        }
        return false;
    }
}
