package com.example.hs.pay;

import com.example.hs.common.ResultCode;
import com.example.hs.exception.BusinessException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 会员套餐目录
 * 提供会员套餐的定义、查询及校验功能。
 */
public final class MemberPlanCatalog {

    /**
     * 会员套餐记录
     *
     * @param id          套餐ID
     * @param name        套餐名称
     * @param priceFen    价格（单位：分）
     * @param dailyQuota  每日配额
     */
    public record MemberPlan(int id, String name, int priceFen, int dailyQuota) {}

    /**
     * 按ID索引的套餐映射表
     * 包含免费、入门、进阶、专业四种套餐。
     */
    private static final Map<Integer, MemberPlan> BY_ID = Map.of(
            0, new MemberPlan(0, "免费", 0, 2),
            1, new MemberPlan(1, "入门", 1500, 200),
            2, new MemberPlan(2, "进阶", 2500, 500),
            3, new MemberPlan(3, "专业", 5000, 2000)
    );

    /**
     * 私有构造函数，防止实例化
     */
    private MemberPlanCatalog() {}

    /**
     * 获取并校验付费套餐
     * 如果套餐ID不存在、为免费套餐或价格无效，则抛出业务异常。
     *
     * @param planId 套餐ID
     * @return 有效的付费套餐对象
     * @throws BusinessException 当套餐无效时抛出
     */
    public static MemberPlan requirePaid(int planId) {
        MemberPlan p = BY_ID.get(planId);
        if (p == null || p.id() == 0 || p.priceFen() <= 0) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "套餐无效");
        }
        return p;
    }

    /**
     * 获取指定套餐的每日配额
     * 如果套餐ID不存在，默认返回免费套餐的配额（2）。
     *
     * @param planId 套餐ID
     * @return 每日配额数量
     */
    public static int dailyQuota(int planId) {
        MemberPlan p = BY_ID.get(planId);
        return p == null ? 2 : p.dailyQuota();
    }

    /**
     * 获取所有公开的套餐列表
     * 返回按ID排序的套餐信息，包含ID、名称、价格和每日配额。
     *
     * @return 套餐信息列表
     */
    public static List<Map<String, Object>> plansPublic() {
        return BY_ID.values().stream()
                .sorted(Comparator.comparingInt(MemberPlan::id))
                .map(p -> Map.<String, Object>of(
                        "id", p.id(),
                        "name", p.name(),
                        "priceFen", p.priceFen(),
                        "dailyQuota", p.dailyQuota()))
                .collect(Collectors.toList());
    }
}
