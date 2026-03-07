package io.github.massimilianopili.mcp.bash;

/**
 * Result of a shell command execution, serialized to JSON for the LLM.
 */
public record CommandResult(
        int exitCode,
        String stdout,
        String stderr,
        boolean timedOut,
        boolean truncated,
        long durationMs
) {}
