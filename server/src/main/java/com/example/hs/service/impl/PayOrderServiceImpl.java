package com.example.hs.service.impl;

import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.domain.AlipayTradePrecreateModel;
import com.alipay.api.request.AlipayTradePrecreateRequest;
import com.alipay.api.response.AlipayTradePrecreateResponse;
import com.alipay.api.internal.util.AlipaySignature;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.hs.common.ResultCode;
import com.example.hs.config.PayProperties;
import com.example.hs.entity.PayOrder;
import com.example.hs.entity.User;
import com.example.hs.exception.BusinessException;
import com.example.hs.pay.MemberPlanCatalog;
import com.example.hs.pay.MemberPlanCatalog.MemberPlan;
import com.example.hs.repository.PayOrderMapper;
import com.example.hs.repository.UserMapper;
import com.example.hs.service.PayOrderService;
import com.wechat.pay.java.core.RSAAutoCertificateConfig;
import com.wechat.pay.java.core.exception.ServiceException;
import com.wechat.pay.java.core.notification.NotificationParser;
import com.wechat.pay.java.core.notification.RequestParam;
import com.wechat.pay.java.service.payments.model.Transaction;
import com.wechat.pay.java.service.payments.nativepay.NativePayService;
import com.wechat.pay.java.service.payments.nativepay.model.Amount;
import com.wechat.pay.java.service.payments.nativepay.model.PrepayRequest;
import com.wechat.pay.java.service.payments.nativepay.model.PrepayResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneId;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 支付订单服务实现类
 * 支持支付宝和微信支付的创建、查询及回调处理
 */
@Service
@RequiredArgsConstructor
public class PayOrderServiceImpl implements PayOrderService {

    private final PayOrderMapper payOrderMapper;
    private final UserMapper userMapper;
    private final PayProperties payProperties;
    private final ObjectProvider<AlipayClient> alipayClient;
    private final ObjectProvider<NativePayService> wechatNative;
    private final ObjectProvider<RSAAutoCertificateConfig> wechatPayConfig;
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    /**
     * 创建支付订单
     *
     * @param userId 用户ID
     * @param planId 套餐ID
     * @param channel 支付渠道 (ALIPAY/WECHAT)
     * @return 包含订单号、渠道、金额、套餐ID及二维码链接的Map
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> createOrder(Long userId, int planId, String channel) {
        // 获取付费套餐信息，若不存在或免费则抛出异常
        MemberPlan plan = MemberPlanCatalog.requirePaid(planId);
        // 统一转换为大写渠道标识
        String ch = channel.toUpperCase(Locale.ROOT);
        
        // 校验支付渠道配置及客户端可用性
        if ("ALIPAY".equals(ch)) {
            if (!payProperties.getAlipay().isEnabled() || alipayClient.getIfAvailable() == null) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "支付宝未启用");
            }
        } else if ("WECHAT".equals(ch)) {
            if (!payProperties.getWechat().isEnabled() || wechatNative.getIfAvailable() == null) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "微信支付未启用");
            }
        } else {
            throw new BusinessException(ResultCode.PARAM_INVALID, "channel invalid");
        }
        
        // 生成商户订单号
        String outTradeNo = genOutTradeNo();
        // 构建并保存支付订单记录
        PayOrder order = new PayOrder();
        order.setUserId(userId);
        order.setPlanId(plan.id());
        order.setChannel(ch);
        order.setAmountFen(plan.priceFen());
        order.setStatus("PENDING");
        order.setOutTradeNo(outTradeNo);
        payOrderMapper.insert(order);
        
        // 获取回调基础URL
        String base = payProperties.getNotifyBaseUrl() == null ? "" : payProperties.getNotifyBaseUrl().trim();
        // 根据渠道调用第三方支付接口预创建订单，获取二维码链接
        String qr = "ALIPAY".equals(ch) ? alipayPrecreate(outTradeNo, plan, base) : wechatPrecreate(outTradeNo, plan, base);
        
        return Map.of(
                "outTradeNo", outTradeNo,
                "channel", ch,
                "amountFen", plan.priceFen(),
                "planId", plan.id(),
                "qrCode", qr);
    }

    /**
     * 查询单个订单详情
     *
     * @param userId 用户ID
     * @param outTradeNo 商户订单号
     * @return 订单详情Map
     */
    @Override
    public Map<String, Object> getOrder(Long userId, String outTradeNo) {
        PayOrder o = payOrderMapper.selectOne(Wrappers.lambdaQuery(PayOrder.class).eq(PayOrder::getOutTradeNo, outTradeNo));
        // 校验订单存在性及归属权
        if (o == null || !o.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订单不存在");
        }
        return toRow(o);
    }

    /**
     * 查询用户订单列表
     *
     * @param userId 用户ID
     * @param limit 查询数量限制 (1-100)
     * @return 订单列表
     */
    @Override
    public List<Map<String, Object>> listMyOrders(Long userId, int limit) {
        // 限制查询范围在1到100之间
        int lim = Math.min(Math.max(limit, 1), 100);
        List<PayOrder> list = payOrderMapper.selectList(
                Wrappers.lambdaQuery(PayOrder.class)
                        .eq(PayOrder::getUserId, userId)
                        .orderByDesc(PayOrder::getId)
                        .last("LIMIT " + lim));
        return list.stream().map(this::toRow).collect(Collectors.toList());
    }

    /**
     * 处理支付宝异步通知回调
     *
     * @param params 支付宝回调参数
     * @return 处理结果，true表示成功或忽略，false表示签名验证失败
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean handleAlipayNotify(Map<String, String> params) {
        if (!payProperties.getAlipay().isEnabled()) {
            return false;
        }
        // 验证支付宝签名
        try {
            if (!AlipaySignature.rsaCheckV1(
                    params,
                    payProperties.getAlipay().getAlipayPublicKey(),
                    "UTF-8",
                    "RSA2")) {
                return false;
            }
        } catch (AlipayApiException e) {
            return false;
        }
        
        // 检查交易状态，仅处理成功或完结状态
        String status = params.get("trade_status");
        if (!"TRADE_SUCCESS".equals(status) && !"TRADE_FINISHED".equals(status)) {
            return true;
        }
        
        String outNo = params.get("out_trade_no");
        String tradeNo = params.get("trade_no");
        // 更新订单状态及用户会员权益
        return markPaidFromNotify(outNo, tradeNo);
    }

    /**
     * 处理微信支付异步通知回调
     *
     * @param serial 证书序列号
     * @param signature 签名值
     * @param timestamp 时间戳
     * @param nonce 随机字符串
     * @param body 请求体
     * @return 处理结果
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean handleWechatNotify(String serial, String signature, String timestamp, String nonce, String body) {
        if (!payProperties.getWechat().isEnabled()) {
            return false;
        }
        RSAAutoCertificateConfig cfg = wechatPayConfig.getIfAvailable();
        if (cfg == null) {
            return false;
        }
        try {
            // 构建请求参数对象
            RequestParam requestParam = new RequestParam.Builder()
                    .serialNumber(serial)
                    .nonce(nonce)
                    .signature(signature)
                    .timestamp(timestamp)
                    .body(body)
                    .build();
            // 解析并验签通知内容
            NotificationParser parser = new NotificationParser(cfg);
            Transaction t = parser.parse(requestParam, Transaction.class);
            
            // 仅处理支付成功的状态
            if (!"SUCCESS".equals(t.getTradeState())) {
                return true;
            }
            // 更新订单状态及用户会员权益
            return markPaidFromNotify(t.getOutTradeNo(), t.getTransactionId());
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 根据回调信息标记订单为已支付，并更新用户会员计划
     *
     * @param outTradeNo 商户订单号
     * @param thirdTradeNo 第三方支付交易号
     * @return 处理是否成功
     */
    private boolean markPaidFromNotify(String outTradeNo, String thirdTradeNo) {
        if (outTradeNo == null) {
            return false;
        }
        // 查询本地订单
        PayOrder order = payOrderMapper.selectOne(Wrappers.lambdaQuery(PayOrder.class).eq(PayOrder::getOutTradeNo, outTradeNo));
        if (order == null) {
            return false;
        }
        // 幂等性检查：若已支付则直接返回成功
        if ("PAID".equals(order.getStatus())) {
            return true;
        }
        // 状态一致性检查：仅允许从PENDING状态流转
        if (!"PENDING".equals(order.getStatus())) {
            return false;
        }
        
        // 乐观锁更新订单状态
        int u = payOrderMapper.update(
                null,
                Wrappers.lambdaUpdate(PayOrder.class)
                        .set(PayOrder::getStatus, "PAID")
                        .set(PayOrder::getPaidAt, LocalDateTime.now())
                        .set(PayOrder::getThirdTradeNo, thirdTradeNo)
                        .eq(PayOrder::getId, order.getId())
                        .eq(PayOrder::getStatus, "PENDING"));
        
        // 若更新成功（影响行数>0），则同步更新用户会员计划
        if (u == 0) {
            return true;
        }

        User user = userMapper.selectById(order.getUserId());
        LocalDateTime now = LocalDateTime.now(ZONE);
        LocalDateTime base = user != null && user.getPlanExpireAt() != null && user.getPlanExpireAt().isAfter(now)
                ? user.getPlanExpireAt()
                : now;
        LocalDateTime expireAt = base.plusMonths(1);

        userMapper.update(
                null,
                Wrappers.lambdaUpdate(User.class)
                        .set(User::getPlanId, order.getPlanId())
                        .set(User::getPlanExpireAt, expireAt)
                        .eq(User::getId, order.getUserId()));
        return true;
    }

    /**
     * 调用支付宝预创建接口（当面付/扫码付）
     *
     * @param outTradeNo 商户订单号
     * @param plan 会员套餐信息
     * @param notifyBase 回调基础URL
     * @return 二维码链接
     */
    private String alipayPrecreate(String outTradeNo, MemberPlan plan, String notifyBase) {
        AlipayClient client = alipayClient.getIfAvailable();
        String notifyUrl = stripBase(notifyBase) + "/api/pay/notify/alipay";
        
        AlipayTradePrecreateModel model = new AlipayTradePrecreateModel();
        model.setOutTradeNo(outTradeNo);
        // 金额转换为元，保留两位小数
        model.setTotalAmount(String.format(Locale.US, "%.2f", plan.priceFen() / 100.0));
        model.setSubject("会员-" + plan.name());
        
        AlipayTradePrecreateRequest request = new AlipayTradePrecreateRequest();
        request.setBizModel(model);
        request.setNotifyUrl(notifyUrl);
        
        try {
            AlipayTradePrecreateResponse response = client.execute(request);
            if (!response.isSuccess()) {
                String msg = response.getSubMsg() != null ? response.getSubMsg() : response.getMsg();
                throw new BusinessException(ResultCode.BUSINESS_ERROR, msg);
            }
            return response.getQrCode();
        } catch (AlipayApiException e) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, e.getMessage());
        }
    }

    /**
     * 调用微信支付预创建接口（Native支付）
     *
     * @param outTradeNo 商户订单号
     * @param plan 会员套餐信息
     * @param notifyBase 回调基础URL
     * @return 二维码链接
     */
    private String wechatPrecreate(String outTradeNo, MemberPlan plan, String notifyBase) {
        NativePayService svc = wechatNative.getIfAvailable();
        PayProperties.Wechat w = payProperties.getWechat();
        
        Amount amount = new Amount();
        amount.setTotal(plan.priceFen());
        amount.setCurrency("CNY");
        
        PrepayRequest req = new PrepayRequest();
        req.setAppid(w.getAppId());
        req.setMchid(w.getMchId());
        req.setDescription("会员-" + plan.name());
        req.setOutTradeNo(outTradeNo);
        req.setNotifyUrl(stripBase(notifyBase) + "/api/pay/notify/wechat");
        req.setAmount(amount);
        
        try {
            PrepayResponse res = svc.prepay(req);
            return res.getCodeUrl();
        } catch (ServiceException e) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, e.getMessage());
        }
    }

    /**
     * 去除URL末尾的斜杠
     *
     * @param base 基础URL
     * @return 处理后的URL
     */
    private static String stripBase(String base) {
        if (base == null || base.isEmpty()) {
            return "";
        }
        if (base.endsWith("/")) {
            return base.substring(0, base.length() - 1);
        }
        return base;
    }

    /**
     * 生成唯一的商户订单号
     * 格式: HS + 时间戳 + 4位随机数
     *
     * @return 订单号
     */
    private static String genOutTradeNo() {
        return "HS" + System.currentTimeMillis() + ThreadLocalRandom.current().nextInt(1000, 10000);
    }

    /**
     * 将支付订单实体转换为Map结构，用于前端展示
     *
     * @param o 支付订单实体
     * @return 订单信息Map
     */
    private Map<String, Object> toRow(PayOrder o) {
        return Map.of(
                "outTradeNo", o.getOutTradeNo(),
                "channel", o.getChannel(),
                "planId", o.getPlanId(),
                "amountFen", o.getAmountFen(),
                "status", o.getStatus(),
                "thirdTradeNo", o.getThirdTradeNo() == null ? "" : o.getThirdTradeNo(),
                "createdAt", o.getCreatedAt() == null ? "" : o.getCreatedAt().toString(),
                "paidAt", o.getPaidAt() == null ? "" : o.getPaidAt().toString());
    }
}
