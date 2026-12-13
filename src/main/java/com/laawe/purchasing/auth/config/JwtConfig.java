package com.laawe.purchasing.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "jwt")
public class JwtConfig {
    private String secret;
    private Long expiration = 3600000L;
    private Long refreshExpiration = 604800000L;
    private String issuer = "http://localhost:8081";
}
