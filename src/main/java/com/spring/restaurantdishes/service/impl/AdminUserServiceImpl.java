package com.spring.restaurantdishes.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.AuditLogMapper;
import com.spring.restaurantdishes.Mapper.userMapper;
import com.spring.restaurantdishes.config.BCryptConfig;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.AdminUserQueryDTO;
import com.spring.restaurantdishes.model.DTO.AuditLogQueryDTO;
import com.spring.restaurantdishes.model.DTO.CreateAdminUserDTO;
import com.spring.restaurantdishes.model.DTO.UpdateUserStatusDTO;
import com.spring.restaurantdishes.model.DataBase.AuditLog;
import com.spring.restaurantdishes.model.DataBase.User;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.enums.userStatus;
import com.spring.restaurantdishes.model.VO.AdminUserVO;
import com.spring.restaurantdishes.model.VO.AuditLogVO;
import com.spring.restaurantdishes.service.AdminUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.*;

@Service
@Slf4j
public class AdminUserServiceImpl implements AdminUserService {
    private static final String SESSION_KEY_PREFIX = "canteen:session:";

    @Autowired
    private userMapper userMapper;
    @Autowired
    private AuditLogMapper auditLogMapper;
    @Autowired
    private BCryptConfig bCryptConfig;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    /**
     * 14.1 用户分页：QueryWrapper 单表查询，VO 不含 password。
     */
    @Override
    public Result<PageBean<AdminUserVO>> pageUsers(AdminUserQueryDTO request) {
        QueryWrapper wrapper = QueryWrapper.create();
        if (StringUtils.hasText(request.getKeyword())) {
            String kw = request.getKeyword().strip();
            wrapper.and((java.util.function.Consumer<QueryWrapper>) q ->
                    q.where(User::getUsername).like(kw).or(User::getNickname).like(kw));
        }
        if (StringUtils.hasText(request.getRole())) {
            wrapper.and(User::getRole).eq(request.getRole());
        }
        if (StringUtils.hasText(request.getStatus())) {
            wrapper.and(User::getStatus).eq(userStatus.valueOf(request.getStatus()));
        }
        wrapper.orderBy(User::getCreatedAt, false).orderBy(User::getId, false);

        Page<AdminUserVO> page = userMapper.paginateAs(
                request.getPage(), request.getSize(), wrapper, AdminUserVO.class);
        PageBean<AdminUserVO> bean = new PageBean<>();
        bean.setList(page.getRecords());
        bean.setPage(page.getPageNumber());
        bean.setSize(page.getPageSize());
        bean.setTotal(page.getTotalRow());
        bean.setPages(page.getTotalPage());
        return Result.success(bean);
    }

    /**
     * 14.2 创建后台账号：BCrypt 加密，默认 ENABLED；用户名唯一索引兜底 409；密码不进日志与审计。
     */
    @Override
    public Result<Map<String, Long>> createUser(CreateAdminUserDTO request) {
        User user = new User();
        user.setUsername(request.getUsername());
        user.setPassword(bCryptConfig.passwordEncoder().encode(request.getPassword()));
        user.setNickname(request.getNickname());
        user.setRole(request.getRole());
        user.setStatus(userStatus.ENABLED);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            throw new BizException("用户名已存在", 409);
        }
        return Result.success(Map.of("userId", user.getId()));
    }

    /**
     * 14.3 启用/禁用用户：用户状态变更 + 审计日志同事务（15.1）；
     * 禁用提交后删除该用户全部 Redis Session 使其 JWT 立即失效（Redis 异常只记日志不回滚）。
     */
    @Override
    public Result<Void> updateUserStatus(Long targetUserId, UpdateUserStatusDTO request, Long adminId) {
        User target = userMapper.selectOneById(targetUserId);
        if (target == null) {
            throw new BizException("用户不存在", 404);
        }

        boolean disable = "DISABLED".equals(request.getStatus());
        String reason = request.getReason() == null ? "" : request.getReason().strip();
        if (disable && reason.length() < 2) {
            throw new BizException("禁用用户时原因必填，最少2字", 400);
        }
        if (disable && Objects.equals(adminId, targetUserId)) {
            throw new BizException("管理员不能禁用自己", 400);
        }

        String auditAction = disable ? "USER_DISABLE" : "USER_ENABLE";
        String auditReason = disable ? reason : (reason.isEmpty() ? "启用账号" : reason);
        userStatus targetStatus = userStatus.valueOf(request.getStatus());
        userStatus oldStatus = target.getStatus();

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
            // 禁用管理员时锁定当前全部启用管理员行（FOR UPDATE），防并发互禁把最后管理员禁光
            if (disable && target.getRole() != null && "ADMIN".equals(target.getRole())
                    && oldStatus == userStatus.ENABLED) {
                List<Long> enabledAdminIds = userMapper.lockEnabledAdminIds();
                if (enabledAdminIds.size() <= 1) {
                    throw new BizException("系统至少保留一名启用状态的管理员", 409);
                }
            }

            User update = new User();
            update.setStatus(targetStatus);
            int rows = userMapper.updateByQuery(update, QueryWrapper.create()
                    .where(User::getId).eq(targetUserId)
                    .and(User::getStatus).eq(oldStatus));
            if (rows == 0) {
                throw new BizException("用户状态已被其他管理员修改，请刷新重试", 409);
            }

            User admin = userMapper.selectOneById(adminId);
            AuditLog log = new AuditLog();
            log.setOperatorId(adminId);
            log.setOperatorNickname(admin == null ? "" : admin.getNickname());
            log.setAction(auditAction);
            log.setTargetType("USER");
            log.setTargetId(targetUserId);
            log.setReason(auditReason);
            log.setRequestId("");
            auditLogMapper.insert(log);
        });

        // 事务提交后：禁用则删除该用户全部 Redis Session（15.1 / 15.7-9）
        if (disable) {
            deleteUserSessions(targetUserId);
        }
        return Result.successMessage(disable ? "用户已禁用" : "用户已启用");
    }

    /**
     * 14.4 管理员审计日志：单表 QueryWrapper 分页（PG 方言自动）。
     */
    @Override
    public Result<PageBean<AuditLogVO>> pageAuditLogs(AuditLogQueryDTO request) {
        QueryWrapper wrapper = QueryWrapper.create();
        if (request.getOperatorId() != null) {
            wrapper.and(AuditLog::getOperatorId).eq(request.getOperatorId());
        }
        if (StringUtils.hasText(request.getAction())) {
            wrapper.and(AuditLog::getAction).eq(request.getAction().strip());
        }
        if (StringUtils.hasText(request.getTargetType())) {
            wrapper.and(AuditLog::getTargetType).eq(request.getTargetType().strip());
        }
        if (StringUtils.hasText(request.getStartDate())) {
            wrapper.and(AuditLog::getCreatedAt).ge(LocalDate.parse(request.getStartDate().strip()).atStartOfDay());
        }
        if (StringUtils.hasText(request.getEndDate())) {
            wrapper.and(AuditLog::getCreatedAt)
                    .lt(LocalDate.parse(request.getEndDate().strip()).plusDays(1).atStartOfDay());
        }
        wrapper.orderBy(AuditLog::getCreatedAt, false).orderBy(AuditLog::getId, false);

        Page<AuditLogVO> page = auditLogMapper.paginateAs(
                request.getPage(), request.getSize(), wrapper, AuditLogVO.class);
        PageBean<AuditLogVO> bean = new PageBean<>();
        bean.setList(page.getRecords());
        bean.setPage(page.getPageNumber());
        bean.setSize(page.getPageSize());
        bean.setTotal(page.getTotalRow());
        bean.setPages(page.getTotalPage());
        return Result.success(bean);
    }

    /** 按用户维度删除会话；拦截器仍会实时检查账号状态，防止清理失败导致越权。 */
    private void deleteUserSessions(Long targetUserId) {
        String userSessionsKey = "canteen:user-sessions:" + targetUserId;
        try {
            Set<String> sessionIds = stringRedisTemplate.opsForSet().members(userSessionsKey);
            if (sessionIds != null && !sessionIds.isEmpty()) {
                List<String> sessionKeys = sessionIds.stream()
                        .map(jti -> SESSION_KEY_PREFIX + jti)
                        .toList();
                stringRedisTemplate.delete(sessionKeys);
            }
            stringRedisTemplate.delete(userSessionsKey);
        } catch (Exception e) {
            log.error("禁用用户后清理 Redis Session 失败, targetUserId={}", targetUserId, e);
        }
    }
}
