package chronos.tech.infrastructure.security;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.util.matcher.RequestMatcher;

import java.nio.charset.StandardCharsets;
import java.util.Set;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private static final String[] ADMINISTRATOR_ONLY = {
            "/usuarios/**", "/usuarios-perfis/**", "/perfis-acesso/**", "/telas/**"
    };
    private static final String[] ADMINISTRATOR_AND_SECRETARY = {"SECRETÁRIO", "ADMINISTRADOR"};
    private static final String[] READ_EVENT_ROLES = {"DIRETOR", "INSTRUTOR", "SECRETÁRIO", "ADMINISTRADOR"};
    private static final String[] INSTRUCTOR_READ_ROLES = {"INSTRUTOR", "SECRETÁRIO", "ADMINISTRADOR"};
    private static final Set<String> WRITE_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");
    private static final RequestMatcher WRITE_REQUESTS = request -> WRITE_METHODS.contains(request.getMethod());

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final LoginRateLimitFilter loginRateLimitFilter;
    private final CustomUserDetailsService userDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                .headers(headers -> headers.frameOptions(frame -> frame.disable()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, exception) -> {
                            response.setStatus(HttpStatus.UNAUTHORIZED.value());
                            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write("{\"status\":401,\"message\":\"Autenticação necessária.\"}");
                        })
                        .accessDeniedHandler((request, response, exception) -> {
                            response.setStatus(HttpStatus.FORBIDDEN.value());
                            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.getWriter().write("{\"status\":403,\"message\":\"Você não tem permissão para esta operação.\"}");
                        }))
                .authorizeHttpRequests(this::configureAuthorization)
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(loginRateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    private void configureAuthorization(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        permitPublicEndpoints(auth);
        restrictAdministrativeEndpoints(auth);
        restrictDomainEndpoints(auth);

        // Fallback: escrita só para Secretaria ou Administração; leitura exige login.
        auth.requestMatchers(WRITE_REQUESTS).hasAnyRole(ADMINISTRATOR_AND_SECRETARY);
        auth.anyRequest().authenticated();
    }

    private void permitPublicEndpoints(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        auth.dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR).permitAll();
        auth.requestMatchers("/auth/login", "/auth/refresh", "/actuator/health").permitAll();
        auth.requestMatchers("/actuator/metrics", "/actuator/metrics/**")
                .hasAnyRole("DIRETOR", "ADMINISTRADOR");
        auth.requestMatchers("/oauth2/google/authorize", "/oauth2/google/callback").permitAll();
        auth.requestMatchers(HttpMethod.POST, "/auth/register").hasRole("ADMINISTRADOR");
        auth.requestMatchers("/h2-console/**").denyAll();
    }

    private void restrictAdministrativeEndpoints(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        auth.requestMatchers(ADMINISTRATOR_ONLY).hasRole("ADMINISTRADOR");
        auth.requestMatchers("/dashboard/**").hasAnyRole("DIRETOR", "ADMINISTRADOR");
        auth.requestMatchers("/pessoas/instrutores").hasAnyRole(INSTRUCTOR_READ_ROLES);
        auth.requestMatchers("/pessoas/**", "/alunos/**", "/enderecos-pessoa/**", "/historicos-academicos/**")
                .hasAnyRole(ADMINISTRATOR_AND_SECRETARY);
    }

    private void restrictDomainEndpoints(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        restrictAttendanceEndpoints(auth);
        restrictEventEndpoints(auth);
        restrictClassEndpoints(auth);
        auth.requestMatchers("/turmas/**", "/matriculas-turma/**", "/gestoes-secretaria/**",
                "/secretarias/**", "/participacoes/**").hasAnyRole(ADMINISTRATOR_AND_SECRETARY);
    }

    private void restrictAttendanceEndpoints(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        auth.requestMatchers(HttpMethod.GET, "/chamadas-aula/aula/**").hasAnyRole(INSTRUCTOR_READ_ROLES);
        auth.requestMatchers(HttpMethod.POST, "/chamadas-aula/em-lote").hasAnyRole(INSTRUCTOR_READ_ROLES);
        auth.requestMatchers("/chamadas-aula/**", "/eventos/*/chamada/**")
                .hasAnyRole(ADMINISTRATOR_AND_SECRETARY);
    }

    private void restrictEventEndpoints(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        auth.requestMatchers(HttpMethod.GET, "/eventos/**").hasAnyRole(READ_EVENT_ROLES);
        auth.requestMatchers("/eventos/**").hasAnyRole(ADMINISTRATOR_AND_SECRETARY);
    }

    private void restrictClassEndpoints(
            AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry auth) {
        auth.requestMatchers(HttpMethod.GET, "/aulas/**").hasAnyRole(INSTRUCTOR_READ_ROLES);
        auth.requestMatchers("/aulas/**").hasAnyRole(ADMINISTRATOR_AND_SECRETARY);
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilterRegistration(
            JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<LoginRateLimitFilter> loginRateLimitFilterRegistration(
            LoginRateLimitFilter filter) {
        FilterRegistrationBean<LoginRateLimitFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
