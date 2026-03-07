# MCP Bash Tool

Spring Boot starter library that provides secure shell command execution via the Model Context Protocol (MCP). Enables AI models to safely execute bash commands with configurable security constraints, timeout management, and output truncation.

Published on Maven Central as `io.github.massimilianopili:mcp-bash-tool`.

## Features

- **Shell command execution** — Run arbitrary bash commands via `sh -c` with full I/O capture
- **Command blocklist** — Dangerous commands blocked via configurable regex patterns (rm -rf /, shutdown, fork bomb, curl|bash, etc.)
- **Path sandboxing** — Working directory confined to configurable base directory with traversal protection
- **Timeout enforcement** — Configurable per-command timeout (default 60s, max 300s) with forced process termination
- **Output truncation** — Automatic truncation of stdout/stderr (default 100KB) to prevent LLM context overflow
- **Environment isolation** — Whitelist-only environment variables passed to child process
- **Spring Boot auto-configuration** — Opt-in via `mcp.bash.enabled=true`, zero manual bean wiring

## MCP Tool

### `bash_execute`

Execute a shell command with timeout, working directory, and environment variables.

| Parameter | Type | Required | Description |
|-----------|------|----------|-------------|
| `command` | String | Yes | Shell command to execute |
| `workingDir` | String | No | Working directory relative to base dir |
| `timeoutSeconds` | Integer | No | Timeout in seconds (default: 60, max: 300) |
| `envVars` | List\<String\> | No | Additional env vars as `KEY=VALUE` (whitelisted keys only) |

**Response**:
```json
{
  "exitCode": 0,
  "stdout": "...",
  "stderr": "...",
  "timedOut": false,
  "truncated": false,
  "durationMs": 150
}
```

## Configuration

Prefix: `mcp.bash`

| Property | Default | Description |
|----------|---------|-------------|
| `enabled` | `false` | Opt-in activation |
| `base-dir` | `user.dir` | Root directory for command execution |
| `timeout-seconds` | `60` | Default timeout (max 300) |
| `max-output-chars` | `100000` | Max stdout+stderr characters |
| `blocked-patterns` | 11 patterns | Regex patterns for dangerous commands |
| `env-whitelist` | PATH, HOME, JAVA_HOME, etc. | Env vars passed to child process |

## Usage

Add dependency:
```xml
<dependency>
    <groupId>io.github.massimilianopili</groupId>
    <artifactId>mcp-bash-tool</artifactId>
    <version>0.1.0</version>
</dependency>
```

Enable in `application.yml`:
```yaml
mcp:
  bash:
    enabled: true
    base-dir: /data/project
```

## Project Structure

```
├── src/main/java/.../mcp/bash/
│   ├── BashTool.java                  # @Tool service, command execution logic
│   ├── BashToolProperties.java        # @ConfigurationProperties (mcp.bash.*)
│   ├── BashToolAutoConfiguration.java # Auto-configuration, conditional beans
│   ├── CommandSecurity.java           # Regex-based command validation
│   └── CommandResult.java             # Result record (6 fields)
├── src/test/java/.../mcp/bash/
│   ├── BashToolTest.java              # 8 tests: echo, timeout, traversal, truncation
│   └── CommandSecurityTest.java       # 10 tests: blocked patterns, custom config
├── pom.xml                            # Java 21, Spring Boot 3.4.1, Spring AI 1.0.0
└── CLAUDE.md
```

## Build

```bash
mvn clean install                    # Local install
mvn clean deploy -P release          # Maven Central (requires GPG + OSSRH secrets)
```

## Dependencies

| Package | Scope | Purpose |
|---------|-------|---------|
| `spring-ai-model` 1.0.0 | provided | MCP tool annotations (@Tool) |
| `spring-boot-autoconfigure` 3.4.1 | optional | Auto-configuration |
| `spring-context` 6.2.1 | provided | Dependency injection |
| `slf4j-api` | compile | Logging |

Zero external runtime dependencies. Async I/O via `CompletableFuture`, JSON via manual string building.

## Security Model

1. **Command blocklist** — 11 default regex patterns (case-insensitive), fully configurable
2. **Path sandboxing** — Working directory must reside within `baseDir`, normalized path check
3. **Environment isolation** — Only whitelisted env vars passed to child process
4. **Output truncation** — Prevents context overflow, marked with `truncated: true`
5. **Timeout enforcement** — Hard 300s limit, `destroyForcibly()` on timeout
