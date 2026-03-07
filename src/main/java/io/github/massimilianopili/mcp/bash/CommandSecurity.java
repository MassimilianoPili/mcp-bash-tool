package io.github.massimilianopili.mcp.bash;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Checks commands against a configurable blocklist of dangerous patterns.
 * First line of defense — the baseDir constraint in BashTool is the hard boundary.
 */
public class CommandSecurity {

    private final List<Pattern> blockedPatterns;

    public CommandSecurity(List<String> patterns) {
        this.blockedPatterns = patterns.stream()
                .map(p -> Pattern.compile(p, Pattern.CASE_INSENSITIVE))
                .toList();
    }

    /**
     * @return empty if the command is allowed; violation message if blocked
     */
    public Optional<String> checkCommand(String command) {
        if (command == null || command.isBlank()) {
            return Optional.of("Command cannot be empty");
        }
        for (Pattern p : blockedPatterns) {
            if (p.matcher(command).find()) {
                return Optional.of("Blocked command pattern: " + p.pattern());
            }
        }
        return Optional.empty();
    }
}
