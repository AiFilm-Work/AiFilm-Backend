package com.aifilm.api.auth.token;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AuthTokenProperties.class)
public class AuthTokenConfig {

    @Bean
    JwtEncoder accessTokenEncoder(AuthTokenProperties authTokenProperties) {
        return NimbusJwtEncoder.withSecretKey(authTokenProperties.accessTokenHmacKey())
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    JwtDecoder accessTokenDecoder(AuthTokenProperties authTokenProperties) {
        return NimbusJwtDecoder.withSecretKey(authTokenProperties.accessTokenHmacKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

}
