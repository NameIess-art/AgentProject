package com.nameless.agentproject;

import com.nameless.agentproject.config.AgentProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AgentProperties.class)
public class AgentProjectApplication {

    public static void main(String[] args) {
        SpringApplication.run(AgentProjectApplication.class, args);
    }
}

