package com.cadence.app.config;

import com.cadence.app.users.DatabaseUserDetailsService;
import com.cadence.app.users.UserRepository;
import com.cadence.app.devices.DeviceSessionService;
import com.cadence.app.devices.DeviceSessionFilter;
import com.cadence.app.security.MfaService;
import com.cadence.app.security.MfaEnforcementFilter;
import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration @EnableMethodSecurity
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder(12);}
    @Bean AuthenticationManager authenticationManager(DatabaseUserDetailsService users,PasswordEncoder encoder){
        DaoAuthenticationProvider provider=new DaoAuthenticationProvider(users);provider.setPasswordEncoder(encoder);return new ProviderManager(provider);
    }
    @Bean SecurityContextRepository securityContextRepository(){return new HttpSessionSecurityContextRepository();}
    @Bean SecurityFilterChain apiSecurity(HttpSecurity http,SecurityContextRepository contexts,DeviceSessionService devices,UserRepository users,MfaService mfa,@Value("${app.security.privileged-mfa-required:false}") boolean privilegedMfaRequired) throws Exception {
        CookieCsrfTokenRepository csrf=CookieCsrfTokenRepository.withHttpOnlyFalse();csrf.setCookiePath("/");
        return http
            .csrf(c->c.csrfTokenRepository(csrf).csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()).ignoringRequestMatchers("/api/webhooks/**"))
            .cors(Customizer.withDefaults())
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .exceptionHandling(e->e.authenticationEntryPoint((request,response,ex)->response.sendError(401)).accessDeniedHandler((request,response,ex)->response.sendError(403)))
            .securityContext(c->c.securityContextRepository(contexts))
            .sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED).sessionFixation(f->f.changeSessionId()))
            .headers(h->h.frameOptions(f->f.deny()).contentTypeOptions(o->{}).referrerPolicy(r->r.policy(org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN)))
            .authorizeHttpRequests(a->a
                .requestMatchers("/api/health","/actuator/health","/api/auth/csrf","/api/auth/register","/api/auth/login","/api/auth/login/mfa","/api/auth/login/mfa/recovery/**","/api/auth/passkeys/login/**","/api/auth/verify-email","/api/auth/resend-verification","/api/auth/forgot-password","/api/auth/reset-password","/api/auth/device-reset","/api/billing/catalog","/api/webhooks/**").permitAll()
                .requestMatchers(HttpMethod.OPTIONS,"/**").permitAll()
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/support/**").hasAnyRole("SUPPORT","ADMIN")
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            .addFilterAfter(new DeviceSessionFilter(devices,users), AnonymousAuthenticationFilter.class)
            .addFilterAfter(new MfaEnforcementFilter(mfa,privilegedMfaRequired), DeviceSessionFilter.class)
            .build();
    }
    @Bean CorsConfigurationSource corsConfigurationSource(@Value("${app.allowed-origins:http://localhost:8080}") String origins){
        CorsConfiguration config=new CorsConfiguration();config.setAllowedOrigins(Arrays.stream(origins.split(",")).map(String::trim).filter(s->!s.isBlank()).toList());
        config.setAllowedMethods(Arrays.asList("GET","POST","PUT","PATCH","DELETE","OPTIONS"));config.setAllowedHeaders(Arrays.asList("Content-Type","X-XSRF-TOKEN","X-Requested-With"));config.setAllowCredentials(true);config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source=new UrlBasedCorsConfigurationSource();source.registerCorsConfiguration("/**",config);return source;
    }
}
