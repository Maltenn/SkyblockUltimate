package io.github.maltenn.skyblockultimate.core;

/** Lifecycle state of one feature (docs/architecture.md section 3.2). */
public enum FeatureState {
    /** Switched off by the user, by the kill switch, or held by a pause ({@link PauseGate#holds}). */
    DISABLED,
    /** Allowed to run, but its scope does not match right now. Costs nothing. */
    ENABLED,
    /** Running: it holds an instance and its resources. */
    ACTIVE,
    /** Switched off for this session after repeated errors. */
    FAILED
}
