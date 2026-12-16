package com.benefitj.spring.security.jwt;

import com.benefitj.spring.security.AbstractWebSecurityConfigurerAdapter;
import com.benefitj.spring.security.EnableHttpSecurityCustomizerConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.Arrays;

/**
 * JWT 配置
 *
 * Spring Security 6：WebSecurityConfigurerAdapter 已移除，改用 SecurityFilterChain Bean。
 */
@ConditionalOnWebApplication
@EnableHttpSecurityCustomizerConfiguration
@EnableConfigurationProperties
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
@Configuration
public class JwtSecurityConfigurerAdapter extends AbstractWebSecurityConfigurerAdapter {

  @Autowired(required = false)
  private JwtAuthenticationProvider authenticationProvider;

  /**
   * 跨域
   */
  @ConditionalOnMissingBean
  @Bean
  public CorsFilter corsFilter() {
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowCredentials(true);
    config.addAllowedOriginPattern("*");
    config.addAllowedHeader("*");
    config.setMaxAge(36000L);
    config.setAllowedMethods(Arrays.asList("GET", "HEAD", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", config);
    return new CorsFilter(source);
  }

  /**
   * token认证的过滤器
   */
  @ConditionalOnMissingBean
  @Bean
  public JwtTokenAuthenticationProcessingFilter jwtTokenAuthenticationProcessingFilter() {
    return new JwtTokenAuthenticationProcessingFilter();
  }

  /**
   * token认证失败的处理
   */
  @ConditionalOnMissingBean
  @Bean
  public JwtAuthenticationFailureHandler jwtAuthenticationFailureHandler() {
    return new JwtAuthenticationFailureHandler();
  }

  /**
   * token认证
   */
  @ConditionalOnMissingBean
  @Bean
  public JwtAuthenticationProvider jwtAuthenticationProvider(@Lazy JwtUserDetailsService userDetailsService) {
    return new JwtAuthenticationProvider(userDetailsService);
  }

  /**
   * AuthenticationManager（替代旧版 authenticationManagerBean()）
   */
  @ConditionalOnMissingBean
  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
    return configuration.getAuthenticationManager();
  }

  /**
   * Security 过滤链（替代旧版 configure(HttpSecurity)）
   */
  @ConditionalOnMissingBean
  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    return buildFilterChain(http);
  }

  @Override
  protected void configure0(HttpSecurity http) throws Exception {
    http
        // 由于使用的是JWT，这里不需要csrf
        .csrf(csrf -> csrf.disable())
        // 基于token，所以不需要session
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // 注册自定义认证 Provider
        .authenticationProvider(authenticationProvider)
        .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
        // 禁用缓存
        .headers(headers -> headers.cacheControl(cache -> cache.disable()));
    // 配置filter
    loadFilters(http);
  }

  /**
   * 配置filter
   */
  public void loadFilters(HttpSecurity httpSecurity) {
    httpSecurity.addFilterBefore(jwtTokenAuthenticationProcessingFilter(), UsernamePasswordAuthenticationFilter.class);
    httpSecurity.addFilterBefore(corsFilter(), JwtTokenAuthenticationProcessingFilter.class);
  }

}
