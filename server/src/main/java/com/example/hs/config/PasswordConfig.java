package com.example.hs.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码配置类
 * 用于配置密码编码器，使用 BCrypt 算法进行密码加密
 */
@Configuration
public class PasswordConfig {

    /**
     * 创建密码编码器 Bean
     * 使用 BCrypt 强哈希函数对密码进行加密
     *
     * @return PasswordEncoder 实例
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
