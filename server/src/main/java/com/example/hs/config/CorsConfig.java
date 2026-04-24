package com.example.hs.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 跨域配置类
 * 用于配置全局的 CORS（跨源资源共享）策略，允许前端应用访问后端接口
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    /**
     * 添加跨域映射配置
     *
     * @param registry CorsRegistry 对象，用于注册跨域规则
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                // 允许所有来源的跨域请求
                .allowedOriginPatterns("*")
                // 允许的 HTTP 方法
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
                // 允许所有请求头
                .allowedHeaders("*")
                // 暴露给前端的响应头，这里暴露 Authorization 以便前端获取 token
                .exposedHeaders("Authorization")
                // 允许携带凭证（如 Cookie、Authorization header 等）
                .allowCredentials(true)
                // 预检请求的缓存时间，单位为秒，这里设置为 1 小时
                .maxAge(3600);
    }
}
