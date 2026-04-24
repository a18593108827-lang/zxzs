package com.example.hs.config;

import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.wechat.pay.java.core.RSAAutoCertificateConfig;
import com.wechat.pay.java.service.payments.nativepay.NativePayService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 支付渠道配置类
 * 用于配置支付宝和微信支付的Bean实例
 */
@Configuration
public class PayChannelConfiguration {

    /**
     * 创建支付宝客户端Bean
     * 仅在配置项 pay.alipay.enabled=true 时生效
     *
     * @param payProperties 支付属性配置
     * @return AlipayClient 支付宝客户端实例
     */
    @Bean
    @ConditionalOnProperty(prefix = "pay.alipay", name = "enabled", havingValue = "true")
    public AlipayClient alipayClient(PayProperties payProperties) {
        PayProperties.Alipay a = payProperties.getAlipay();
        return new DefaultAlipayClient(
                a.getGateway(),
                a.getAppId(),
                a.getMerchantPrivateKey(),
                "json",
                "UTF-8",
                a.getAlipayPublicKey(),
                "RSA2");
    }

    /**
     * 创建微信支付自动更新证书配置Bean
     * 仅在配置项 pay.wechat.enabled=true 时生效
     *
     * @param payProperties 支付属性配置
     * @return RSAAutoCertificateConfig 微信支付证书配置实例
     */
    @Bean
    @ConditionalOnProperty(prefix = "pay.wechat", name = "enabled", havingValue = "true")
    public RSAAutoCertificateConfig wechatPayConfig(PayProperties payProperties) {
        PayProperties.Wechat w = payProperties.getWechat();
        return new RSAAutoCertificateConfig.Builder()
                .merchantId(w.getMchId())
                .privateKeyFromPath(w.getPrivateKeyPath())
                .merchantSerialNumber(w.getMerchantSerialNo())
                .apiV3Key(w.getApiV3Key())
                .build();
    }

    /**
     * 创建微信支付Native支付服务Bean
     * 仅在配置项 pay.wechat.enabled=true 时生效
     *
     * @param wechatPayConfig 微信支付证书配置
     * @return NativePayService Native支付服务实例
     */
    @Bean
    @ConditionalOnProperty(prefix = "pay.wechat", name = "enabled", havingValue = "true")
    public NativePayService nativePayService(RSAAutoCertificateConfig wechatPayConfig) {
        return new NativePayService.Builder().config(wechatPayConfig).build();
    }
}
