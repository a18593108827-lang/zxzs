package com.example.hs.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.hs.common.Result;
import com.example.hs.common.ResultCode;
import com.example.hs.dto.request.AdminUpdateUserPlanRequest;
import com.example.hs.dto.request.AdminUpdateUserStatusRequest;
import com.example.hs.entity.KbDataset;
import com.example.hs.entity.KbFile;
import com.example.hs.entity.KbFolder;
import com.example.hs.entity.PayOrder;
import com.example.hs.entity.User;
import com.example.hs.exception.BusinessException;
import com.example.hs.pay.MemberPlanCatalog;
import com.example.hs.repository.KbDatasetMapper;
import com.example.hs.repository.KbFileMapper;
import com.example.hs.repository.KbFolderMapper;
import com.example.hs.repository.ChatMessageMapper;
import com.example.hs.repository.PayOrderMapper;
import com.example.hs.repository.UserMapper;
import com.example.hs.service.QuotaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@SaCheckRole("admin")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserMapper userMapper;
    private final PayOrderMapper payOrderMapper;
    private final ChatMessageMapper chatMessageMapper;
    private final KbFolderMapper kbFolderMapper;
    private final KbDatasetMapper kbDatasetMapper;
    private final KbFileMapper kbFileMapper;
    private final QuotaService quotaService;
    private final PasswordEncoder passwordEncoder;

    @GetMapping("/overview")
    public Result<Map<String, Object>> overview() {
        return Result.success(buildOverview());
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        LocalDateTime start = LocalDate.now().atStartOfDay();

        long userCount = userMapper.selectCount(Wrappers.lambdaQuery(User.class));

        long todayOrders = payOrderMapper.selectCount(Wrappers.lambdaQuery(PayOrder.class).ge(PayOrder::getCreatedAt, start));

        Integer todayRevenueFen = payOrderMapper.selectObjs(
                        new QueryWrapper<PayOrder>()
                                .select("COALESCE(SUM(amount_fen),0)")
                                .eq("status", "PAID")
                                .ge("paid_at", start))
                .stream()
                .filter(Objects::nonNull)
                .map(o -> ((Number) o).intValue())
                .findFirst()
                .orElse(0);

        long todayChatCount = chatMessageMapper.selectCount(
                Wrappers.lambdaQuery(com.example.hs.entity.ChatMessage.class)
                        .eq(com.example.hs.entity.ChatMessage::getRole, "user")
                        .ge(com.example.hs.entity.ChatMessage::getCreatedAt, start)
        );

        long kbDatasetCount = kbDatasetMapper.selectCount(Wrappers.lambdaQuery(KbDataset.class).eq(KbDataset::getDeleted, 0));
        long kbFileCount = kbFileMapper.selectCount(Wrappers.lambdaQuery(KbFile.class).eq(KbFile::getDeleted, 0));

        return Result.success(Map.of(
                "userCount", userCount,
                "todayOrders", todayOrders,
                "todayRevenueFen", todayRevenueFen,
                "todayChatCount", todayChatCount,
                "kbDatasetCount", kbDatasetCount,
                "kbFileCount", kbFileCount
        ));
    }

    private Map<String, Object> buildOverview() {
        long users = userMapper.selectCount(Wrappers.lambdaQuery(User.class));
        long usersEnabled = userMapper.selectCount(Wrappers.lambdaQuery(User.class).eq(User::getStatus, 1));
        long usersPaid = userMapper.selectCount(Wrappers.lambdaQuery(User.class).gt(User::getPlanId, 0));

        long orders = payOrderMapper.selectCount(Wrappers.lambdaQuery(PayOrder.class));
        long ordersPaid = payOrderMapper.selectCount(Wrappers.lambdaQuery(PayOrder.class).eq(PayOrder::getStatus, "PAID"));
        long ordersPending = payOrderMapper.selectCount(Wrappers.lambdaQuery(PayOrder.class).eq(PayOrder::getStatus, "PENDING"));

        Map<String, Object> data = new HashMap<>();
        data.put("users", Map.of("total", users, "enabled", usersEnabled, "paid", usersPaid));
        data.put("orders", Map.of("total", orders, "paid", ordersPaid, "pending", ordersPending));
        data.put("kb", buildKbStats());
        data.put("quotaToday", quotaService.todaySummary());
        return data;
    }

    private Map<String, Object> buildKbStats() {
        long folders = kbFolderMapper.selectCount(Wrappers.lambdaQuery(KbFolder.class).eq(KbFolder::getDeleted, 0));
        long datasets = kbDatasetMapper.selectCount(Wrappers.lambdaQuery(KbDataset.class).eq(KbDataset::getDeleted, 0));
        long files = kbFileMapper.selectCount(Wrappers.lambdaQuery(KbFile.class).eq(KbFile::getDeleted, 0));
        return Map.of("folders", folders, "datasets", datasets, "files", files);
    }

    @GetMapping("/users")
    public Result<Map<String, Object>> users(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int lim = Math.min(Math.max(size, 1), 200);
        long p = Math.max(page, 1);
        long off = (p - 1) * lim;

        var base = Wrappers.lambdaQuery(User.class).orderByDesc(User::getId);

        if (StringUtils.hasText(keyword)) {
            base.and(w -> w.like(User::getUsername, keyword).or().like(User::getNickname, keyword));
        }
        if (StringUtils.hasText(role)) {
            base.eq(User::getRole, role);
        }
        if (status != null) {
            base.eq(User::getStatus, status);
        }

        Long total = userMapper.selectCount(base);
        List<User> list = userMapper.selectList(base.last("LIMIT " + lim + " OFFSET " + off));
        List<Map<String, Object>> records = list.stream().map(u -> Map.<String, Object>of(
                "id", u.getId(),
                "username", u.getUsername(),
                "nickname", u.getNickname() == null ? "" : u.getNickname(),
                "role", u.getRole(),
                "status", u.getStatus(),
                "planId", u.getPlanId(),
                "createdAt", u.getCreatedAt() == null ? "" : u.getCreatedAt().toString()
        )).collect(Collectors.toList());
        return Result.success(Map.of("total", total == null ? 0 : total, "records", records));
    }

    public record AdminUpdateUserRequest(Integer status, String role) {}

    @PutMapping("/users/{id}")
    public Result<Void> updateUser(@PathVariable Long id, @RequestBody AdminUpdateUserRequest req) {
        User u = userMapper.selectById(id);
        if (u == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        if ("admin".equals(u.getRole())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "不可修改管理员");
        }

        var up = Wrappers.lambdaUpdate(User.class).eq(User::getId, id);

        if (req.status != null) {
            if (req.status != 0 && req.status != 1) {
                throw new BusinessException(ResultCode.PARAM_INVALID, "status invalid");
            }
            up.set(User::getStatus, req.status);
        }
        if (StringUtils.hasText(req.role)) {
            if (!"user".equals(req.role) && !"admin".equals(req.role)) {
                throw new BusinessException(ResultCode.PARAM_INVALID, "role invalid");
            }
            up.set(User::getRole, req.role);
        }

        userMapper.update(null, up);
        return Result.success();
    }

    public record AdminResetPwdRequest(String pwd) {}

    @PostMapping("/users/{id}/reset-pwd")
    public Result<Void> resetPwd(@PathVariable Long id, @RequestBody AdminResetPwdRequest req) {
        User u = userMapper.selectById(id);
        if (u == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        if (req == null || req.pwd == null || req.pwd.length() < 6 || req.pwd.length() > 32) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "pwd invalid");
        }
        userMapper.update(null, Wrappers.lambdaUpdate(User.class)
                .set(User::getPassword, passwordEncoder.encode(req.pwd))
                .eq(User::getId, id));
        return Result.success();
    }

    @PatchMapping("/users/{id}/status")
    public Result<Void> updateUserStatus(@PathVariable Long id, @RequestBody @Valid AdminUpdateUserStatusRequest req) {
        User u = userMapper.selectById(id);
        if (u == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        Integer s = req.getStatus();
        if (s == null || (s != 0 && s != 1)) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "status invalid");
        }
        userMapper.update(null, Wrappers.lambdaUpdate(User.class).set(User::getStatus, s).eq(User::getId, id));
        return Result.success();
    }

    @PatchMapping("/users/{id}/plan")
    public Result<Void> updateUserPlan(@PathVariable Long id, @RequestBody @Valid AdminUpdateUserPlanRequest req) {
        User u = userMapper.selectById(id);
        if (u == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在");
        }
        Integer planId = req.getPlanId();
        if (planId == null || planId < 0 || planId > 3) {
            throw new BusinessException(ResultCode.PARAM_INVALID, "planId invalid");
        }
        userMapper.update(null, Wrappers.lambdaUpdate(User.class).set(User::getPlanId, planId).eq(User::getId, id));
        return Result.success();
    }

    @GetMapping("/quota/today")
    public Result<Map<String, Object>> quotaToday(@RequestParam Long userId) {
        return Result.success(quotaService.today(userId));
    }

    @GetMapping("/orders")
    public Result<Map<String, Object>> orders(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int lim = Math.min(Math.max(size, 1), 200);
        long p = Math.max(page, 1);
        long off = (p - 1) * lim;

        var base = Wrappers.lambdaQuery(PayOrder.class).orderByDesc(PayOrder::getId);
        if (StringUtils.hasText(status)) {
            base.eq(PayOrder::getStatus, mapOrderStatusIn(status));
        }

        Long total = payOrderMapper.selectCount(base);
        List<PayOrder> list = payOrderMapper.selectList(base.last("LIMIT " + lim + " OFFSET " + off));

        Set<Long> userIds = list.stream().map(PayOrder::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> usernameById = userIds.isEmpty()
                ? Map.of()
                : userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(User::getId, User::getUsername, (a, b) -> a));

        List<Map<String, Object>> records = list.stream().map(o -> Map.<String, Object>of(
                "outTradeNo", o.getOutTradeNo(),
                "username", usernameById.getOrDefault(o.getUserId(), ""),
                "planName", planName(o.getPlanId()),
                "amountFen", o.getAmountFen() == null ? 0 : o.getAmountFen(),
                "channel", mapOrderChannelOut(o.getChannel()),
                "status", mapOrderStatusOut(o.getStatus()),
                "createdAt", o.getCreatedAt() == null ? "" : o.getCreatedAt().toString(),
                "paidAt", o.getPaidAt() == null ? "" : o.getPaidAt().toString()
        )).collect(Collectors.toList());

        return Result.success(Map.of("total", total == null ? 0 : total, "records", records));
    }

    @GetMapping("/quota")
    public Result<Map<String, Object>> quotaOverview(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String ymd
    ) {
        int lim = Math.min(Math.max(size, 1), 200);
        long p = Math.max(page, 1);
        long off = (p - 1) * lim;

        Long total = userMapper.selectCount(Wrappers.lambdaQuery(User.class));
        List<User> users = userMapper.selectList(Wrappers.lambdaQuery(User.class).orderByDesc(User::getId).last("LIMIT " + lim + " OFFSET " + off));

        String today = LocalDate.now().format(DateTimeFormatter.ISO_DATE);
        boolean isToday = !StringUtils.hasText(ymd) || today.equals(ymd);

        List<Map<String, Object>> records = users.stream().map(u -> {
            Map<String, Object> t = isToday ? quotaService.today(u.getId()) : Map.of("ymd", ymd, "total", MemberPlanCatalog.dailyQuota(u.getPlanId() == null ? 0 : u.getPlanId()), "used", 0, "remain", 0);
            String ymdOut = isToday ? ymdDash(t.get("ymd") == null ? "" : t.get("ymd").toString()) : (ymd == null ? today : ymd);
            int quotaTotal = ((Number) t.getOrDefault("total", 0)).intValue();
            int quotaUsed = ((Number) t.getOrDefault("used", 0)).intValue();
            return Map.<String, Object>of(
                    "username", u.getUsername(),
                    "ymd", ymdOut,
                    "quotaTotal", quotaTotal,
                    "quotaUsed", quotaUsed,
                    "planName", planName(u.getPlanId())
            );
        }).collect(Collectors.toList());

        return Result.success(Map.of("total", total == null ? 0 : total, "records", records));
    }

    @GetMapping("/kb")
    public Result<Map<String, Object>> kbOverview(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "10") int size
    ) {
        int lim = Math.min(Math.max(size, 1), 200);
        long p = Math.max(page, 1);
        long off = (p - 1) * lim;

        var base = Wrappers.lambdaQuery(KbDataset.class).eq(KbDataset::getDeleted, 0).orderByDesc(KbDataset::getId);
        Long total = kbDatasetMapper.selectCount(base);
        List<KbDataset> datasets = kbDatasetMapper.selectList(base.last("LIMIT " + lim + " OFFSET " + off));

        Set<Long> userIds = datasets.stream().map(KbDataset::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> folderIds = datasets.stream().map(KbDataset::getFolderId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> datasetIds = datasets.stream().map(KbDataset::getId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<Long, User> userById = userIds.isEmpty() ? Map.of() : userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        Map<Long, KbFolder> folderById = folderIds.isEmpty() ? Map.of() : kbFolderMapper.selectBatchIds(folderIds).stream().collect(Collectors.toMap(KbFolder::getId, Function.identity(), (a, b) -> a));

        Map<Long, List<KbFile>> filesByDataset = datasetIds.isEmpty()
                ? Map.of()
                : kbFileMapper.selectList(Wrappers.lambdaQuery(KbFile.class).in(KbFile::getDatasetId, datasetIds).eq(KbFile::getDeleted, 0))
                .stream()
                .collect(Collectors.groupingBy(KbFile::getDatasetId));

        List<Map<String, Object>> records = datasets.stream().map(ds -> {
            User u = userById.get(ds.getUserId());
            KbFolder f = folderById.get(ds.getFolderId());
            List<KbFile> fl = filesByDataset.getOrDefault(ds.getId(), List.of());
            long totalSize = fl.stream().map(KbFile::getSize).filter(Objects::nonNull).mapToLong(Long::longValue).sum();
            return Map.<String, Object>of(
                    "username", u == null ? "" : u.getUsername(),
                    "folderName", f == null ? "" : f.getName(),
                    "datasetName", ds.getName() == null ? "" : ds.getName(),
                    "fileCount", fl.size(),
                    "totalSize", totalSize,
                    "createdAt", ds.getCreatedAt() == null ? "" : ds.getCreatedAt().toString()
            );
        }).collect(Collectors.toList());

        return Result.success(Map.of("total", total == null ? 0 : total, "records", records));
    }

    private static String mapOrderStatusIn(String s) {
        String x = s.trim().toLowerCase();
        return switch (x) {
            case "pending" -> "PENDING";
            case "paid" -> "PAID";
            case "cancelled", "refunded" -> "CLOSED";
            default -> s;
        };
    }

    private static String mapOrderStatusOut(String s) {
        if (s == null) return "pending";
        return switch (s.toUpperCase()) {
            case "PAID" -> "paid";
            case "CLOSED" -> "cancelled";
            default -> "pending";
        };
    }

    private static String mapOrderChannelOut(String c) {
        if (c == null) return "alipay";
        return switch (c.toUpperCase()) {
            case "WECHAT" -> "wechat";
            default -> "alipay";
        };
    }

    private static String planName(Integer planId) {
        int id = planId == null ? 0 : planId;
        return switch (id) {
            case 1 -> "入门";
            case 2 -> "进阶";
            case 3 -> "专业";
            default -> "免费";
        };
    }

    private static String ymdDash(String ymdBasic) {
        if (ymdBasic == null) return "";
        String s = ymdBasic.trim();
        if (s.length() == 8 && s.chars().allMatch(Character::isDigit)) {
            return s.substring(0, 4) + "-" + s.substring(4, 6) + "-" + s.substring(6, 8);
        }
        return s;
    }
}

