package com.example.hs.controller;

import com.example.hs.service.PayOrderService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 支付回调控制器
 * 处理支付宝和微信支付的异步通知
 */
@Slf4j
@RestController
@RequestMapping("/api/pay/notify")
@RequiredArgsConstructor
public class PayNotifyController {

    private final PayOrderService payOrderService;

    /**
     * 处理支付宝支付回调通知
     *
     * @param request HTTP请求对象，包含支付宝发送的表单参数
     * @return "success" 表示处理成功，"failure" 表示处理失败
     */
    @PostMapping(value = "/alipay", produces = MediaType.TEXT_PLAIN_VALUE)
    public String alipay(HttpServletRequest request) {
        // 将请求参数转换为Map
        Map<String, String> params = new HashMap<>();
        Collections.list(request.getParameterNames()).forEach(n -> params.put(n, request.getParameter(n)));
        try {
            // 调用服务层处理支付宝通知，根据返回结果响应success或failure
            return payOrderService.handleAlipayNotify(params) ? "success" : "failure";
        } catch (Exception e) {
            log.error("alipay notify", e);
            return "failure";
        }
    }

    /**
     * 处理微信支付回调通知
     *
     * @param serial    微信支付平台证书序列号
     * @param signature 签名值
     * @param timestamp 时间戳
     * @param nonce     随机字符串
     * @param body      请求体内容
     * @return 包含处理结果的ResponseEntity
     */
    @PostMapping("/wechat")
    public ResponseEntity<Map<String, String>> wechat(
            @RequestHeader("Wechatpay-Serial") String serial,
            @RequestHeader("Wechatpay-Signature") String signature,
            @RequestHeader("Wechatpay-Timestamp") String timestamp,
            @RequestHeader("Wechatpay-Nonce") String nonce,
            @RequestBody String body) {
        try {
            // 调用服务层处理微信支付通知
            boolean ok = payOrderService.handleWechatNotify(serial, signature, timestamp, nonce, body);
            if (ok) {
                // 处理成功，返回SUCCESS状态
                return ResponseEntity.ok(Map.of("code", "SUCCESS", "message", "成功"));
            }
            // 处理失败，返回FAIL状态
            return ResponseEntity.status(500).body(Map.of("code", "FAIL", "message", "error"));
        } catch (Exception e) {
            log.error("wechat notify", e);
            // 发生异常，返回FAIL状态
            return ResponseEntity.status(500).body(Map.of("code", "FAIL", "message", "error"));
        }
    }
}
