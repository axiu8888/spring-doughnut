package com.benefitj.spring.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 抽象的 SecurityFilterChain 配置基类。
 *
 * Spring Security 6 移除了 WebSecurityConfigurerAdapter，改为暴露一个
 * SecurityFilterChain Bean。本基类保留原有的「processor + configure0」扩展点，
 * 子类只需实现 {@link #configure0(HttpSecurity)} 并通过
 * {@link #buildFilterChain(HttpSecurity)} 构造 SecurityFilterChain。
 */
public abstract class AbstractWebSecurityConfigurerAdapter {

  @Autowired
  private HttpSecurityConfigurerAdapterProcessor processor;

  /**
   * 构造 SecurityFilterChain：先执行自定义 processor，再执行子类配置
   */
  protected final SecurityFilterChain buildFilterChain(HttpSecurity http) throws Exception {
    processor.process(http);
    configure0(http);
    return http.build();
  }

  /**
   * 子类实现具体的 HttpSecurity 配置
   */
  protected void configure0(HttpSecurity http) throws Exception {
  }

}
