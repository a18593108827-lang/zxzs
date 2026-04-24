package com.example.hs.service;

import java.util.List;
import java.util.Map;

public interface PayOrderService {

    Map<String, Object> createOrder(Long userId, int planId, String channel);

    Map<String, Object> getOrder(Long userId, String outTradeNo);

    List<Map<String, Object>> listMyOrders(Long userId, int limit);

    boolean handleAlipayNotify(Map<String, String> params);

    boolean handleWechatNotify(String serial, String signature, String timestamp, String nonce, String body);
}
