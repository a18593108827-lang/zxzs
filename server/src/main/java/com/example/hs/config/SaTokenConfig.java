package com.example.hs.config;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaHttpMethod;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sa-Token 配置类
 * 用于配置拦截器，实现登录鉴权等功能
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    /**
     * 注册 Sa-Token 拦截器
     * @param registry 拦截器注册器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 注册 Sa-Token 拦截器，校验规则为 StpUtil.checkLogin() 登录校验。
        registry.addInterceptor(new SaInterceptor(handler -> {
            // 指定一条 match 规则
            SaRouter.match("/**")    // 拦截所有路径
                    .notMatch(SaHttpMethod.OPTIONS) // 排除 OPTIONS 请求（预检请求）
                    .notMatch("/api/auth/login", "/api/auth/register") // 排除登录和注册接口
                    .notMatch("/api/pay/notify/**") // 排除支付回调接口（由第三方支付平台调用，无用户登录态，需通过签名验证安全性）
                    .check(r -> StpUtil.checkLogin()); // 进行登录校验
        })).addPathPatterns("/**");
    }
}
