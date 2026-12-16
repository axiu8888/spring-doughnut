package com.benefitj.spring.security.url;


import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AuthorizeHttpRequestsConfigurer;

/**
 * 自定义URL权限配置
 *
 * Spring Security 6 起 antMatchers/mvcMatchers 统一为 requestMatchers，
 * 配置入口由 authorizeRequests 变为 authorizeHttpRequests。
 */
public interface UrlRegistryConfigurerCustomizer
    extends Customizer<AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry> {

  /**
   * URL认证处理
   */
  @Override
  void customize(AuthorizeHttpRequestsConfigurer<HttpSecurity>.AuthorizationManagerRequestMatcherRegistry registry);

}
