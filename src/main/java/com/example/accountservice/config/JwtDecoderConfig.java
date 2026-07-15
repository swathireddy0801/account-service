package com.example.accountservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Configuration
public class JwtDecoderConfig {

    /**
     * Validates tokens signed with the shared internal secret (HS256). This
     * intentionally uses a *different* secret from any client-facing token
     * issuer, so a client-facing token (even a legitimate one) can never be
     * replayed against the Account Service directly - only the Gateway,
     * which holds this secret, can mint tokens this service accepts.
     */
    @Bean
    public JwtDecoder jwtDecoder(@Value("${security.jwt.internal-secret}") String secret,
                                  @Value("${security.jwt.internal-audience}") String expectedAudience) {
        SecretKeySpec key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).build();

        OAuth2TokenValidator<Jwt> withTimestamp = JwtValidators.createDefaultWithValidators(new JwtTimestampValidator());
        OAuth2TokenValidator<Jwt> withAudience = new AudienceValidator(expectedAudience);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(withTimestamp, withAudience));

        return decoder;
    }

    /**
     * Bearer tokens only - no query-param token support, which would leak
     * tokens into access logs.
     */
    @Bean
    public DefaultBearerTokenResolver bearerTokenResolver() {
        DefaultBearerTokenResolver resolver = new DefaultBearerTokenResolver();
        resolver.setAllowUriQueryParameter(false);
        return resolver;
    }

    private record AudienceValidator(String expectedAudience) implements OAuth2TokenValidator<Jwt> {
        @Override
        public org.springframework.security.oauth2.core.OAuth2TokenValidatorResult validate(Jwt token) {
            List<String> audience = token.getAudience();
            if (audience != null && audience.contains(expectedAudience)) {
                return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success();
            }
            return org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure(
                    new org.springframework.security.oauth2.core.OAuth2Error(
                            "invalid_token", "Required audience '" + expectedAudience + "' is missing", null));
        }
    }
}
