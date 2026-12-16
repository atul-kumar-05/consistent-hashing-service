package com.example.consistenthashing.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "consistent-hashing")
public class ConsistentHashProperties {

    private int defaultVirtualNodes = 150;
}
