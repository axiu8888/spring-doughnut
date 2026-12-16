package com.benefitj.spring.swagger;

import com.benefitj.core.CatchUtils;
import com.benefitj.core.EventLoop;
import com.benefitj.core.NetworkUtils;
import com.benefitj.core.Utils;
import com.benefitj.spring.ctx.EnableSpringCtxInit;
import com.benefitj.spring.ctx.SpringCtxHolder;
import com.benefitj.spring.listener.EnableAppStateListener;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 接口文档配置（Spring Boot 3 起基于 springdoc-openapi / OpenAPI 3）
 */
@ConditionalOnWebApplication
@EnableSpringCtxInit
@EnableAppStateListener
@Configuration
@Slf4j
public class SwaggerConfiguration {

  @Value("#{@environment['springfox.documentation.swagger.security.name'] ?: 'Authorization'}")
  private String name;

  @Value("#{@environment['app.start-print.delay'] ?: 3000L}")
  private Long delay;

  @ConditionalOnMissingBean
  @Bean
  public SwaggerApiInfo swaggerApiInfo() {
    return new SwaggerApiInfo();
  }

  /**
   * OpenAPI 定义（替代 springfox 的 Docket/ApiInfo）
   */
  @ConditionalOnMissingBean
  @Bean
  public OpenAPI openAPI(SwaggerApiInfo info) {
    SwaggerApiInfo.Contact c = info.getContact();
    Contact contact = new Contact()
        .name(c.getName())
        .url(c.getUrl())
        .email(c.getEmail());
    Info apiInfo = new Info()
        .title(info.getTitle())
        .description(info.getDescription())
        .termsOfService(info.getTermsOfServiceUrl())
        .contact(contact)
        .version(info.getVersion())
        .license(new License().name(info.getLicense()).url(info.getLicenseUrl()));

    OpenAPI openAPI = new OpenAPI().info(apiInfo);

    // 是否启用请求头授权（对应旧版 springfox.documentation.swagger.security.nameEnable）
    boolean securityEnabled = Boolean.parseBoolean(
        SpringCtxHolder.getEnvProperty("springfox.documentation.swagger.security.nameEnable", "false"));
    if (securityEnabled && StringUtils.isNotBlank(name)) {
      openAPI.setComponents(new Components().addSecuritySchemes(
          name, new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name(name)));
      openAPI.addSecurityItem(new SecurityRequirement().addList(name));
    }
    return openAPI;
  }

  /***
   * oauth2配置
   * 需要增加swagger授权回调地址
   * http://localhost:8888/webjars/swagger-ui/o2c.html
   */
  @ConditionalOnProperty(prefix = "springfox.documentation.swagger.security", name = "nameEnable", matchIfMissing = false)
  @ConditionalOnMissingBean(name = "securityScheme")
  @Bean
  public SecurityScheme securityScheme() {
    return new SecurityScheme().type(SecurityScheme.Type.APIKEY).in(SecurityScheme.In.HEADER).name(name);
  }

  @EventListener(ApplicationReadyEvent.class)
  public void onAppStart() {
    EventLoop.asyncIO(() -> CatchUtils.tryThrow(() -> {
      List<String> ips = NetworkUtils.getInetAddressAll()
          .stream()
          .filter(ia -> !ia.isAnyLocalAddress())
          .filter(ia -> !ia.isLoopbackAddress())
          .filter(ia -> !ia.isLinkLocalAddress())
          .filter(ia -> !ia.isMCNodeLocal())
          .filter(ia -> ia instanceof Inet4Address)
          .map(InetAddress::getHostAddress)
          .sorted((o1, o2) -> {
            if (o1.startsWith("192")) {
              return o2.startsWith("192")
                  ? o1.split("\\.")[3].compareTo(o2.split("\\.")[3])
                  : -1;
            }
            return -o1.compareTo(o2);
          })
          .collect(Collectors.toList());
      log.info("ips ==>: {}", ips);
      String ip = ips.get(0);//InetAddress.getLocalHost().getHostAddress();
      String port = SpringCtxHolder.getServerPort();
      String ctxPath = SpringCtxHolder.getServerContextPath();
      String path = Utils.isEndWiths(ctxPath, "/") ? ctxPath.substring(0, ctxPath.length() - 1) : ctxPath;
      String swaggerBaseUrl = SpringCtxHolder.getEnvProperty("springdoc.swagger-ui.path", "");
      swaggerBaseUrl = Utils.withs(swaggerBaseUrl, "/", "/");
      String address = ip + ":" + port + path;
      log.info("\n---------------------------------------------------------------------------------\n\t" +
          "[ " + SpringCtxHolder.getAppName() + " ] is running! Access URLs:\n\t" +
          "ips: \t\t\t[" + StringUtils.join(ips, ", ") + "]\n\t" +
          "Local: \t\t\thttp://localhost:" + port + path + "\n\t" +
          "External: \t\thttp://" + address + "\n\t" +
          "Swagger文档: \thttp://" + address + swaggerBaseUrl + "swagger-ui/index.html\n\t" +
          "knife4j文档: \thttp://" + address + "/doc.html\n" +
          "---------------------------------------------------------------------------------");
    }), delay);
  }

}
