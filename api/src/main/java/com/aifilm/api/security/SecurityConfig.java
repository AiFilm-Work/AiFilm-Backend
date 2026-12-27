package com.aifilm.api.security;

import com.aifilm.api.auth.token.AccessTokenIssuer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

// Access Token(Authorization: Bearer)으로 인증한다. 서버에 로그인 상태를 저장하지 않는다.
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

    private static final String ROLE_PREFIX = "ROLE_";
    private static final String AUTH_API = "/api/v1/auth/**";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, SecurityErrorResponseHandler errorResponseHandler)
            throws Exception {
        http
                // 쿠키, 세션을 쓰지 않으므로 CSRF와 폼 로그인, HTTP Basic, 기본 로그아웃이 필요없다
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 사전 요청(OPTIONS)에는 토큰이 없으므로 인증 검사 전에 CorsConfig의 설정으로 응답한다
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, AUTH_API).permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/home", "/api/v1/movies/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/static/**").permitAll()
                        .requestMatchers("/actuator/health/**", "/error").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                // 토큰이 없을 때(401)와 권한이 부족할 때(403)의 예외 시 AIFILM 공통응답으로 응답한다.
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(errorResponseHandler)
                        .accessDeniedHandler(errorResponseHandler)
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .bearerTokenResolver(bearerTokenResolverIgnoringAuthApi())
                        // BearerTokenAuthenticationFilter에서 발생하는 JWT 검증 실패도 AI FILM의 공통 오류 응답 형식으로 처리하도록 설정한다.
                        .authenticationEntryPoint(errorResponseHandler)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter()))
                );

        return http.build();
    }

    // 로그인/재발급/로그아웃은 Access Token이 만료된 뒤에도 불려야 해서 Authorization 헤더를 읽지 않는다.
    // 읽으면 만료된 토큰이 붙어 있을 때 permitAll을 보기 전에 토큰 검증 필터에서 401로 끝난다.
    private BearerTokenResolver bearerTokenResolverIgnoringAuthApi() {
        DefaultBearerTokenResolver defaultBearerTokenResolver = new DefaultBearerTokenResolver();
        RequestMatcher authApi = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, AUTH_API);

        return request -> {
            if (authApi.matches(request)) {
                return null;
            }
            return defaultBearerTokenResolver.resolve(request);
        };
    }

    private JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
        authoritiesConverter.setAuthoritiesClaimName(AccessTokenIssuer.ROLE_CLAIM);
        authoritiesConverter.setAuthorityPrefix(ROLE_PREFIX);

        JwtAuthenticationConverter authenticationConverter = new JwtAuthenticationConverter();
        authenticationConverter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
        return authenticationConverter;
    }
}
