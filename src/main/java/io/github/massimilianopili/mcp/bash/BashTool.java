package io.github.massimilianopili.mcp.bash;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

@Service
public class BashTool {

    private static final Logger log = LoggerFactory.getLogger(BashTool.class);
    private static final int MAX_TIMEOUT_SECONDS = 300;

    private final BashToolProperties properties;
    private final CommandSecurity security;
    private final Path baseDir;

    public BashTool(BashToolProperties properties) {
        this.properties = properties;
        this.baseDir = Path.of(properties.getBaseDir()).toAbsolutePath().normalize();
        this.security = new CommandSecurity(properties.getBlockedPatterns());
    }

    @Tool(name = "bash_execute",
          description = "Execute a shell command with timeout, working directory, and environment variables. "
                  + "Returns JSON with exitCode, stdout, stderr, timedOut, truncated, durationMs. "
                  + "Working directory is relative to the configured base directory. "
                  + "Some dangerous commands (rm -rf /, shutdown, etc.) are blocked by default.")
    public String execute(
            @ToolParam(description = "Shell command to execute, e.g. 'mvn clean test', 'ls -la', 'npm install'")
            String command,
            @ToolParam(description = "Working directory relative to base dir. Default: base dir itself.",
                       required = false)
            String workingDir,
            @ToolParam(description = "Timeout in seconds. Default: 60. Max: 300.",
                       required = false)
            Integer timeoutSeconds,
            @ToolParam(description = "Additional environment variables as 'KEY=VALUE' entries. "
                     + "Only whitelisted keys are accepted.",
                       required = false)
            List<String> envVars) {

        // 1. Security check
        Optional<String> violation = security.checkCommand(command);
        if (violation.isPresent()) {
            log.warn("Blocked command: {} — reason: {}", command, violation.get());
            return toJson(new CommandResult(-1, "", violation.get(), false, false, 0));
        }

        // 2. Resolve working directory
        Path workDir;
        try {
            workDir = resolveWorkDir(workingDir);
        } catch (SecurityException e) {
            return toJson(new CommandResult(-1, "", e.getMessage(), false, false, 0));
        }

        // 3. Resolve timeout
        int timeout = resolveTimeout(timeoutSeconds);

        // 4. Build process
        ProcessBuilder pb = new ProcessBuilder("sh", "-c", command);
        pb.directory(workDir.toFile());
        pb.redirectErrorStream(false);

        // 5. Set environment (whitelist only)
        Map<String, String> env = pb.environment();
        env.clear();
        for (String key : properties.getEnvWhitelist()) {
            String val = System.getenv(key);
            if (val != null) {
                env.put(key, val);
            }
        }
        if (envVars != null) {
            for (String kv : envVars) {
                String[] parts = kv.split("=", 2);
                if (parts.length == 2 && properties.getEnvWhitelist().contains(parts[0])) {
                    env.put(parts[0], parts[1]);
                }
            }
        }

        // 6. Execute with timeout
        long startMs = System.currentTimeMillis();
        try {
            Process process = pb.start();

            // Read stdout and stderr in parallel to avoid buffer deadlock
            CompletableFuture<String> stdoutFuture = readStreamAsync(process.getInputStream());
            CompletableFuture<String> stderrFuture = readStreamAsync(process.getErrorStream());

            boolean completed = process.waitFor(timeout, TimeUnit.SECONDS);
            long durationMs = System.currentTimeMillis() - startMs;

            if (!completed) {
                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);
                String stdout = safeGet(stdoutFuture);
                String stderr = safeGet(stderrFuture);
                log.info("Command timed out after {}s: {}", timeout, truncateLog(command));
                return toJson(new CommandResult(-1,
                        truncate(stdout), truncate(stderr),
                        true, isOverLimit(stdout) || isOverLimit(stderr), durationMs));
            }

            String stdout = stdoutFuture.get(5, TimeUnit.SECONDS);
            String stderr = stderrFuture.get(5, TimeUnit.SECONDS);
            int exitCode = process.exitValue();

            log.info("Command completed (exit={}): {} [{}ms]", exitCode, truncateLog(command), durationMs);
            return toJson(new CommandResult(exitCode,
                    truncate(stdout), truncate(stderr),
                    false, isOverLimit(stdout) || isOverLimit(stderr), durationMs));

        } catch (Exception e) {
            long durationMs = System.currentTimeMillis() - startMs;
            log.error("Command execution failed: {}", e.getMessage(), e);
            return toJson(new CommandResult(-1, "", "Execution error: " + e.getMessage(),
                    false, false, durationMs));
        }
    }

    private Path resolveWorkDir(String workingDir) {
        if (workingDir == null || workingDir.isBlank()) {
            return baseDir;
        }
        Path resolved = baseDir.resolve(workingDir).toAbsolutePath().normalize();
        if (!resolved.startsWith(baseDir)) {
            throw new SecurityException("Access denied: path outside base directory");
        }
        if (!resolved.toFile().isDirectory()) {
            throw new SecurityException("Working directory does not exist: " + workingDir);
        }
        return resolved;
    }

    private int resolveTimeout(Integer timeoutSeconds) {
        if (timeoutSeconds == null || timeoutSeconds <= 0) {
            return properties.getTimeoutSeconds();
        }
        return Math.min(timeoutSeconds, MAX_TIMEOUT_SECONDS);
    }

    private CompletableFuture<String> readStreamAsync(InputStream stream) {
        return CompletableFuture.supplyAsync(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream))) {
                StringBuilder sb = new StringBuilder();
                char[] buf = new char[8192];
                int read;
                while ((read = reader.read(buf)) != -1) {
                    sb.append(buf, 0, read);
                }
                return sb.toString();
            } catch (IOException e) {
                return "[Error reading stream: " + e.getMessage() + "]";
            }
        });
    }

    private String truncate(String output) {
        int max = properties.getMaxOutputChars();
        if (output.length() <= max) {
            return output;
        }
        return output.substring(0, max) + "\n[OUTPUT TRUNCATED at " + max + " chars, total: " + output.length() + "]";
    }

    private boolean isOverLimit(String output) {
        return output.length() > properties.getMaxOutputChars();
    }

    private String safeGet(CompletableFuture<String> future) {
        try {
            return future.get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            return "[Error reading output: " + e.getMessage() + "]";
        }
    }

    private String truncateLog(String command) {
        return command.length() > 100 ? command.substring(0, 100) + "..." : command;
    }

    private String toJson(CommandResult result) {
        // Manual JSON to avoid Jackson dependency
        return "{\"exitCode\":" + result.exitCode()
                + ",\"stdout\":" + jsonString(result.stdout())
                + ",\"stderr\":" + jsonString(result.stderr())
                + ",\"timedOut\":" + result.timedOut()
                + ",\"truncated\":" + result.truncated()
                + ",\"durationMs\":" + result.durationMs() + "}";
    }

    private String jsonString(String value) {
        if (value == null) return "\"\"";
        return "\"" + value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")
                + "\"";
    }
}
