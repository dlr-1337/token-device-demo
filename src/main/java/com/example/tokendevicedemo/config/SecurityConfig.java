package com.example.tokendevicedemo.config;

import com.example.tokendevicedemo.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtAuthenticationFilter) throws Exception {
        return http
                // API stateless didatica: sem sessao e sem formulario CSRF.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Rotas publicas: tela, enrollment e validacao TOTP inicial.
                        .requestMatchers(
                                "/",
                                "/index.html",
                                "/totp",
                                "/totp.html",
                                "/totp.js",
                                "/styles.css",
                                "/app.js",
                                "/api/devices/enroll",
                                "/api/auth/verify-totp",
                                "/api/demo/status"
                        ).permitAll()
                        // Daqui para frente, a requisicao precisa trazer JWT Bearer valido.
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint((request, response, ex) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("""
                            {"status":401,"error":"JWT ausente, invalido ou expirado.","message":"Envie Authorization: Bearer <jwt>."}
                            """);
                }))
                // O filtro proprio valida JWT antes dos filtros padrao de login por usuario/senha.
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
