package io.github.massimilianopili.mcp.bash;

import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@ConditionalOnProperty(prefix = "mcp.bash", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(BashToolProperties.class)
@Import(BashTool.class)
public class BashToolAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(name = "bashToolCallbackProvider")
    public ToolCallbackProvider bashToolCallbackProvider(BashTool bashTool) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(bashTool)
                .build();
    }
}
