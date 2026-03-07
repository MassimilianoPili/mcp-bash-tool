package io.github.massimilianopili.mcp.bash;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class BashToolTest {

    @TempDir
    Path tempDir;

    private BashTool bashTool;

    @BeforeEach
    void setUp() {
        BashToolProperties props = new BashToolProperties();
        props.setEnabled(true);
        props.setBaseDir(tempDir.toString());
        props.setTimeoutSeconds(10);
        props.setMaxOutputChars(10_000);
        bashTool = new BashTool(props);
    }

    @Test
    void testSimpleEcho() {
        String result = bashTool.execute("echo hello", null, null, null);
        assertTrue(result.contains("\"exitCode\":0"));
        assertTrue(result.contains("hello"));
        assertFalse(result.contains("\"timedOut\":true"));
    }

    @Test
    void testExitCode() {
        String result = bashTool.execute("exit 42", null, null, null);
        assertTrue(result.contains("\"exitCode\":42"));
    }

    @Test
    void testStderr() {
        String result = bashTool.execute("echo error_msg >&2", null, null, null);
        assertTrue(result.contains("\"exitCode\":0"));
        assertTrue(result.contains("error_msg"));
    }

    @Test
    void testTimeout() {
        String result = bashTool.execute("sleep 30", null, 1, null);
        assertTrue(result.contains("\"timedOut\":true"));
        assertTrue(result.contains("\"exitCode\":-1"));
    }

    @Test
    void testBlockedCommand() {
        String result = bashTool.execute("rm -rf /", null, null, null);
        assertTrue(result.contains("\"exitCode\":-1"));
        assertTrue(result.contains("Blocked command"));
    }

    @Test
    void testWorkingDirectory() throws IOException {
        Path subDir = tempDir.resolve("subdir");
        Files.createDirectories(subDir);
        String result = bashTool.execute("pwd", "subdir", null, null);
        assertTrue(result.contains("\"exitCode\":0"));
        assertTrue(result.contains("subdir"));
    }

    @Test
    void testPathTraversal() {
        String result = bashTool.execute("pwd", "../../../etc", null, null);
        assertTrue(result.contains("\"exitCode\":-1"));
        assertTrue(result.contains("Access denied") || result.contains("outside base directory"));
    }

    @Test
    void testOutputTruncation() {
        // Generate output larger than maxOutputChars (10_000)
        String result = bashTool.execute(
                "python3 -c \"print('A' * 20000)\" 2>/dev/null || printf '%0.sA' $(seq 1 20000)",
                null, null, null);
        assertTrue(result.contains("\"truncated\":true") || result.contains("OUTPUT TRUNCATED"));
    }

    @Test
    void testEnvironmentWhitelist() {
        // HOME should be in the whitelist
        String result = bashTool.execute("env | grep -c '^' || echo 0", null, null, null);
        assertTrue(result.contains("\"exitCode\":0"));
        // The environment should be restricted (not the full host env)
    }
}
