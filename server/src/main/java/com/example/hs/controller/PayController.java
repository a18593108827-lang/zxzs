package com.example.hs.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.stp.StpUtil;
import com.example.hs.common.Result;
import com.example.hs.dto.request.CreatePayOrderRequest;
import com.example.hs.pay.MemberPlanCatalog;
import com.example.hs.service.PayOrderService;
import com.example.hs.service.QuotaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 支付相关接口控制器
 */
@RestController
@RequestMapping("/api/pay")
@RequiredArgsConstructor
@SaCheckLogin
public class PayController {

    private final QuotaService quotaService;
    private final PayOrderService payOrderService;

    /**
     * 获取今日配额使用情况
     *
     * @return 今日配额信息
     */
    @GetMapping("/quota/today")
    public Result<Map<String, Object>> today() {
        Long userId = Long.parseLong(StpUtil.getLoginId().toString());
        return Result.success(quotaService.today(userId));
    }

    /**
     * 获取会员套餐列表
     *
     * @return 会员套餐列表
     */
    @GetMapping("/plans")
    public Result<List<Map<String, Object>>> plans() {
        return Result.success(MemberPlanCatalog.plansPublic());
    }

    /**
     * 创建支付订单
     *
     * @param req 创建订单请求参数
     * @return 订单信息
     */
    @PostMapping("/orders")
    public Result<Map<String, Object>> createOrder(@Valid @RequestBody CreatePayOrderRequest req) {
        Long userId = Long.parseLong(StpUtil.getLoginId().toString());
        return Result.success(payOrderService.createOrder(userId, req.getPlanId(), req.getChannel()));
    }

    /**
     * 获取订单详情
     *
     * @param outTradeNo 外部交易号
     * @return 订单详情
     */
    @GetMapping("/orders/{outTradeNo}")
    public Result<Map<String, Object>> orderDetail(@PathVariable String outTradeNo) {
        Long userId = Long.parseLong(StpUtil.getLoginId().toString());
        return Result.success(payOrderService.getOrder(userId, outTradeNo));
    }

    /**
     * 获取我的订单列表
     *
     * @param limit 查询数量限制，默认50
     * @return 订单列表
     */
    @GetMapping("/orders/mine")
    public Result<List<Map<String, Object>>> myOrders(@RequestParam(defaultValue = "50") int limit) {
        Long userId = Long.parseLong(StpUtil.getLoginId().toString());
        return Result.success(payOrderService.listMyOrders(userId, limit));
    }
}
