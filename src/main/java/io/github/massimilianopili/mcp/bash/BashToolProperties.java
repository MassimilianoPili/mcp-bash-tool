package io.github.massimilianopili.mcp.bash;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "mcp.bash")
public class BashToolProperties {

    private boolean enabled = false;

    private String baseDir = System.getProperty("user.dir");

    private int timeoutSeconds = 60;

    private int maxOutputChars = 100_000;

    private List<String> blockedPatterns = new ArrayList<>(List.of(
            "rm\\s+-rf\\s+/",
            "shutdown",
            "reboot",
            "halt",
            "poweroff",
            "mkfs\\.",
            "dd\\s+if=",
            ":\\(\\)\\{\\s*:\\|:&\\s*\\};:",
            "chmod\\s+-R\\s+777\\s+/",
            "curl.*\\|\\s*(bash|sh)",
            "wget.*\\|\\s*(bash|sh)"
    ));

    private List<String> envWhitelist = new ArrayList<>(List.of(
            "PATH", "HOME", "USER", "LANG", "LC_ALL",
            "JAVA_HOME", "MAVEN_HOME", "M2_HOME",
            "NODE_PATH", "NPM_CONFIG_PREFIX",
            "GOPATH", "GOROOT",
            "CARGO_HOME", "RUSTUP_HOME",
            "PYTHONPATH", "VIRTUAL_ENV"
    ));

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getBaseDir() { return baseDir; }
    public void setBaseDir(String baseDir) { this.baseDir = baseDir; }

    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }

    public int getMaxOutputChars() { return maxOutputChars; }
    public void setMaxOutputChars(int maxOutputChars) { this.maxOutputChars = maxOutputChars; }

    public List<String> getBlockedPatterns() { return blockedPatterns; }
    public void setBlockedPatterns(List<String> blockedPatterns) { this.blockedPatterns = blockedPatterns; }

    public List<String> getEnvWhitelist() { return envWhitelist; }
    public void setEnvWhitelist(List<String> envWhitelist) { this.envWhitelist = envWhitelist; }
}
