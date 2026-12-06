package br.autech.springrestapi.config;

import br.autech.springrestapi.service.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final TokenService tokenService;

    @Value("${portal.cors.origin:}")
    private String portalCorsOrigin;

    @Value("${api.chaves:}")
    private String apiChaves;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
                .cors()
                .and()
                .csrf().disable()
                .sessionManagement().sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .and()
                .exceptionHandling().authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED))
                .and()
                .addFilterBefore(new TokenFilter(tokenService), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new ApiKeyFilter(apiChaves), UsernamePasswordAuthenticationFilter.class)
                .authorizeRequests()
                .antMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .antMatchers(HttpMethod.GET, "/cliente/nuvem").hasAuthority(ApiKeyFilter.API_EXTERNA)
                .antMatchers("/cliente/*/nuvem/**").authenticated()
                .antMatchers("/email/**").hasAuthority(ApiKeyFilter.API_EXTERNA)
                .antMatchers("/downloads/**").hasAuthority(TokenFilter.PUBLICAR_DOWNLOADS)
                .antMatchers("/execucoes-tarefa/**", "/logs/**").hasAuthority(TokenFilter.VER_EXECUCOES)
                // mvcMatchers: cobre também "/pagamento/recebidos/", que o Spring MVC aceita e o antMatchers deixaria passar.
                .mvcMatchers(HttpMethod.GET, "/pagamento/recebidos").hasAuthority(TokenFilter.COLABORADOR)
                .anyRequest().permitAll();

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        List<String> origens = new ArrayList<>(Arrays.asList(
                "http://localhost:4200",
                "https://autech.net.br",
                "https://*.autech.net.br"
        ));
        if (portalCorsOrigin != null && !portalCorsOrigin.isBlank()) {
            for (String o : portalCorsOrigin.split(",")) {
                String trim = o.trim();
                if (!trim.isEmpty() && !origens.contains(trim)) origens.add(trim);
            }
        }

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(origens);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        return source;
    }
}
