package com.example.hs.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 支付配置属性类
 * 用于绑定 application.yml 中 pay 前缀的配置项
 */
@Data
@ConfigurationProperties(prefix = "pay")
public class PayProperties {

    /**
     * 支付回调基础URL
     */
    private String notifyBaseUrl = "";

    /**
     * 支付宝配置
     */
    private Alipay alipay = new Alipay();

    /**
     * 微信支付配置
     */
    private Wechat wechat = new Wechat();

    /**
     * 支付宝相关配置
     */
    @Data
    public static class Alipay {
        /**
         * 是否启用支付宝支付
         */
        private boolean enabled;

        /**
         * 支付宝应用ID
         */
        private String appId = "";

        /**
         * 支付宝网关地址
         */
        private String gateway = "https://openapi.alipay.com/gateway.do";

        /**
         * 商户私钥
         */
        private String merchantPrivateKey = "";

        /**
         * 支付宝公钥
         */
        private String alipayPublicKey = "";
    }

    /**
     * 微信支付相关配置
     */
    @Data
    public static class Wechat {
        /**
         * 是否启用微信支付
         */
        private boolean enabled;

        /**
         * 微信应用ID
         */
        private String appId = "";

        /**
         * 微信商户号
         */
        private String mchId = "";

        /**
         * 商户证书序列号
         */
        private String merchantSerialNo = "";

        /**
         * APIv3密钥
         */
        private String apiV3Key = "";

        /**
         * 商户私钥文件路径
         */
        private String privateKeyPath = "";
    }
}
