package com.example.hs.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import org.apache.ibatis.reflection.MetaObject;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 配置类
 * 主要功能：
 * 1. 添加分页插件，支持 MySQL 数据库分页查询
 * 2. 自动填充处理器：
 *    - 新增记录时自动填充 createdAt（创建时间）和 updatedAt（修改时间）
 *    - 修改记录时自动填充 updatedAt（修改时间）
 */
@Configuration
@MapperScan("com.example.hs.repository")
public class MybatisPlusConfig {

    /**
     * 配置 MyBatis-Plus 拦截器
     * 添加 MySQL 分页插件
     *
     * @return MybatisPlusInterceptor 拦截器实例
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 添加 MySQL 数据库的分页拦截器
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }

    /**
     * 自动填充处理器
     * 用于在插入和更新操作时自动填充 createdAt 和 updatedAt 字段
     */
    @Component
    public static class AutoFillHandler implements MetaObjectHandler {

        /**
         * 插入时的自动填充处理
         * 自动填充 createdAt 和 updatedAt 为当前时间
         *
         * @param metaObject 元对象
         */
        @Override
        public void insertFill(MetaObject metaObject) {
            LocalDateTime now = LocalDateTime.now();
            // 严格模式下填充创建时间
            strictInsertFill(metaObject, "createdAt", LocalDateTime.class, now);
            // 严格模式下填充更新时间
            strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, now);
        }

        /**
         * 更新时的自动填充处理
         * 自动填充 updatedAt 为当前时间
         *
         * @param metaObject 元对象
         */
        @Override
        public void updateFill(MetaObject metaObject) {
            // 严格模式下填充更新时间
            strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, LocalDateTime.now());
        }
    }
}
