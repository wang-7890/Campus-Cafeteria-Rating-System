package com.spring.restaurantdishes.service.impl;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.DishMapper;
import com.spring.restaurantdishes.Mapper.AuditLogMapper;
import com.spring.restaurantdishes.Mapper.NotificationMapper;
import com.spring.restaurantdishes.Mapper.ReviewMapper;
import com.spring.restaurantdishes.Mapper.TicketLogMapper;
import com.spring.restaurantdishes.Mapper.TicketMapper;
import com.spring.restaurantdishes.Mapper.WindowStaffMapper;
import com.spring.restaurantdishes.Mapper.userMapper;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.CloseTicketDTO;
import com.spring.restaurantdishes.model.DTO.CreateTicketDTO;
import com.spring.restaurantdishes.model.DTO.GetTicketsDTO;
import com.spring.restaurantdishes.model.DTO.StudentVerifyDTO;
import com.spring.restaurantdishes.model.DTO.TicketReplyDTO;
import com.spring.restaurantdishes.model.DataBase.Dish;
import com.spring.restaurantdishes.model.DataBase.AuditLog;
import com.spring.restaurantdishes.model.DataBase.User;
import com.spring.restaurantdishes.model.DataBase.Notification;
import com.spring.restaurantdishes.model.DataBase.Review;
import com.spring.restaurantdishes.model.DataBase.Ticket;
import com.spring.restaurantdishes.model.DataBase.TicketLog;
import com.spring.restaurantdishes.model.DataBase.WindowStaff;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.TicketItem;
import com.spring.restaurantdishes.model.VO.TicketLogItem;
import com.spring.restaurantdishes.model.enums.workStatus;
import com.spring.restaurantdishes.service.TicketService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

@Slf4j
@Service
public class TicketServiceImpl implements TicketService {
    @Autowired
    private TicketMapper ticketMapper;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private ReviewMapper reviewMapper;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;
    @Autowired
    private WindowStaffMapper windowStaffMapper;
    @Autowired
    private TicketLogMapper ticketLogMapper;
    @Autowired
    private NotificationMapper notificationMapper;
    @Autowired
    private AuditLogMapper auditLogMapper;
    @Autowired
    private userMapper userMapper;
    @Autowired
    private com.spring.restaurantdishes.service.KnowledgeAsyncService knowledgeAsyncService;

    @Override
    public Result<Map<String, Object>> createTicket(CreateTicketDTO request, Long userId) {
        String clientRequestId = request.getClientRequestId();
        if (!StringUtils.hasText(clientRequestId)) {
            return doCreate(request, userId);
        }

        String lockKey = "canteen:lock:ticket:" + userId + ":" + clientRequestId;
        Boolean acquired = null;
        try {
            acquired = stringRedisTemplate.opsForValue().setIfAbsent(lockKey, "1", Duration.ofSeconds(30));
        } catch (Exception e) {
            log.warn("Redis 不可用，降级走数据库查重幂等", e);
        }
        if (Boolean.FALSE.equals(acquired)) {
            Ticket existing = findByClientReqId(userId, clientRequestId);
            if (existing != null) {
                return Result.success(toTicketResult(existing));   // 前一个人已提交完 → 返回首次结果
            }
            throw new BizException("请求正在处理中，请勿重复提交", 409);
        }
        try {
            return doCreate(request, userId);
        } finally {
            try {
                stringRedisTemplate.delete(lockKey);
            } catch (Exception ignore) {

            }
        }

    }

    @Override
    public Result<PageBean<TicketItem>> getAllTickets(String role, GetTicketsDTO request, Long userId) {
        int pageNum = request.getPage();
        int size = request.getSize();

        QueryWrapper queryWrapper = QueryWrapper.create();

        switch (role) {
            case "USER" -> queryWrapper.and(Ticket::getCreatorId).eq(userId);
            case "CANTEEN" -> {
                List<Long> windowsIds = windowStaffMapper.windowsIds(userId);
                if (windowsIds.isEmpty()) {
                    return Result.success(emptyPageBean(pageNum, size));
                }
                queryWrapper.and(Ticket::getWindowId).in(windowsIds);
            }
            case "ADMIN" -> { /* 管理员不加范围条件 */ }
            default -> throw new BizException("无权限", 403);
        }

        if (StringUtils.hasText(request.getKeyword())) {
            String kw = request.getKeyword().strip();
            queryWrapper.and((Consumer<QueryWrapper>) q ->
                    q.where(Ticket::getTitle).like(kw).or(Ticket::getTicketNo).like(kw));
        }
        if (StringUtils.hasText(request.getStatus())) {
            queryWrapper.and(Ticket::getStatus).eq(request.getStatus());
        }
        if (StringUtils.hasText(request.getCategory())) {
            queryWrapper.and(Ticket::getCategory).eq(request.getCategory());
        }
        if (StringUtils.hasText(request.getStartDate())) {
            queryWrapper.and(Ticket::getCreatedAt).ge(LocalDate.parse(request.getStartDate().strip()).atStartOfDay());
        }
        if (StringUtils.hasText(request.getEndDate())) {
            queryWrapper.and(Ticket::getCreatedAt).lt(LocalDate.parse(request.getEndDate().strip()).plusDays(1).atStartOfDay());
        }

        queryWrapper.orderBy(Ticket::getCreatedAt, false).orderBy(Ticket::getId, false);
        Page<TicketItem> page = ticketMapper.paginateAs(pageNum, size, queryWrapper, TicketItem.class);
        PageBean<TicketItem> ticketItemPageBean = new PageBean<>();
        ticketItemPageBean.setList(page.getRecords());
        ticketItemPageBean.setPage(page.getPageNumber());
        ticketItemPageBean.setSize(page.getPageSize());
        ticketItemPageBean.setTotal(page.getTotalRow());
        ticketItemPageBean.setPages(page.getTotalPage());

        return Result.success(ticketItemPageBean);
    }

    private Ticket findByClientReqId(Long userId, String clientReqId) {
        return ticketMapper.selectOneByQuery(QueryWrapper.create()
                .where(Ticket::getCreatorId).eq(userId)
                .and(Ticket::getClientRequestId).eq(clientReqId)
                .limit(1));
    }

    private Map<String, Object> toTicketResult(Ticket t) {
        return Map.of("ticketId", t.getId(), "ticketNo", t.getTicketNo(), "status", t.getStatus().name());
    }


    private Result<Map<String, Object>> doCreate(CreateTicketDTO request, Long userId) {
        // 0. 幂等复查（外层 Redis 锁保护下；若降级无锁，顺序重复请求也在此被拦下）：已有则直接返回首次结果
        String clientReqId = StringUtils.hasText(request.getClientRequestId())
                ? request.getClientRequestId().strip() : null;
        if (clientReqId != null) {
            Ticket existing = findByClientReqId(userId, clientReqId);
            if (existing != null) {
                return Result.success(toTicketResult(existing));
            }
        }

        // 1. 前置校验（只读，放事务外）：菜品存在且绑定窗口；关联评价归属；上下架限制
        Dish dish = dishMapper.selectOneById(request.getDishId());
        if (dish == null || dish.getWindowId() == null) {
            throw new BizException("菜品未绑定窗口或不存在，暂不能在线受理", 409);
        }
        Long reviewId = request.getReviewId();
        if (reviewId != null) {
            Review review = reviewMapper.selectOneById(reviewId);
            if (review == null
                    || !Objects.equals(review.getDishId(), dish.getId())
                    || !Objects.equals(review.getUserId(), userId)) {
                // 统一模糊文案：不回显评价内容，也不暴露"属于别人"这一信息
                throw new BizException("关联评价无效", 400);
            }
        }
        if (!Integer.valueOf(1).equals(dish.getStatus()) && reviewId == null) {
            throw new BizException("菜品已下架，需关联本人历史评价后才能提交工单", 409);
        }

        // 2. 每次 attempt 使用独立小事务；工单号冲突才重试，幂等键冲突返回首次结果。
        String category = request.getCategory().strip();
        String title = request.getTitle().strip();
        String description = request.getDescription().strip();
        Ticket saved = null;
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
                saved = transactionTemplate.execute(status -> {
                    // 与删除评价共用菜品锁，消除工单引用和评价删除之间的竞态。
                    dishMapper.selectOneByQueryAs(QueryWrapper.create()
                            .where(Dish::getId).eq(dish.getId()).forUpdate(), Dish.class);
                    if (reviewId != null) {
                        Review currentReview = reviewMapper.selectOneById(reviewId);
                        if (currentReview == null || !Objects.equals(currentReview.getUserId(), userId)) {
                            throw new BizException("关联评价无效", 400);
                        }
                    }
                    Ticket ticket = new Ticket();
                    ticket.setTicketNo(nextTicketNo());
                    ticket.setDishId(dish.getId());
                    ticket.setReviewId(reviewId);
                    ticket.setCategory(category);
                    ticket.setTitle(title);
                    ticket.setDescription(description);
                    ticket.setStatus(workStatus.PENDING);
                    ticket.setCreatorId(userId);
                    ticket.setWindowId(dish.getWindowId());
                    ticket.setClientRequestId(clientReqId);
                    ticket.setVersion(0);
                    ticketMapper.insert(ticket);

                    TicketLog logEntry = new TicketLog();
                    logEntry.setTicketId(ticket.getId());
                    logEntry.setFromStatus(null);
                    logEntry.setToStatus(workStatus.PENDING.name());
                    logEntry.setOperatorId(userId);
                    logEntry.setOperatorRole("USER");
                    logEntry.setComment("用户创建工单");
                    ticketLogMapper.insert(logEntry);
                    return ticket;
                });
                break;
            } catch (DuplicateKeyException e) {
                if (hasConstraint(e, "uk_ticket_creator_request")) {
                    Ticket existing = findByClientReqId(userId, clientReqId);
                    if (existing != null) {
                        return Result.success(toTicketResult(existing));
                    }
                    throw new BizException("重复请求处理失败，请稍后重试", 409);
                }
                if (!hasConstraint(e, "uk_ticket_no") && !hasConstraint(e, "ticket_ticket_no_key")) {
                    throw e;
                }
                log.warn("工单号并发冲突，准备第 {} 次重试", attempt + 2);
            }
        }
        if (saved == null) {
            throw new BizException("工单创建繁忙，请稍后重试", 409);
        }

        // 3. 事务已提交：通知负责窗口工作人员（通知失败绝不回滚工单，只记日志）
        notifyWindowStaff(dish.getWindowId(), saved.getId(), "有新工单待受理", "工单 " + saved.getTicketNo() + "：" + title);

        return Result.success(toTicketResult(saved));
    }

    private void notifyWindowStaff(Long windowId, Long ticketId, String title, String content) {
        if (windowId == null) {
            return;
        }
        try {
            List<WindowStaff> staffList = windowStaffMapper.selectListByQuery(
                    QueryWrapper.create().where(WindowStaff::getWindowId).eq(windowId));
            for (WindowStaff staff : staffList) {
                sendTicketNotice(staff.getUserId(), ticketId, title, content);
            }
        } catch (Exception e) {
            log.warn("通知窗口工作人员失败, windowId={}, ticketId={}", windowId, ticketId, e);
        }
    }

    private boolean hasConstraint(Throwable error, String constraintName) {
        Throwable current = error;
        while (current != null) {
            String message = current.getMessage();
            if (message != null && message.contains(constraintName)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private String nextTicketNo() {
        String prefix = "T" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        // 查今天已有最大编号（字符串字典序对 0001~9999 补零数字和日期前缀等价于数值序）
        Ticket latest = ticketMapper.selectOneByQuery(
                QueryWrapper.create()
                        .where(Ticket::getTicketNo).like(prefix + "%")   // LIKE 前缀可用索引
                        .orderBy(Ticket::getTicketNo, false)
                        .limit(1));
        int seq = 1;
        if (latest != null) {
            String lastNo = latest.getTicketNo();
            seq = Integer.parseInt(lastNo.substring(prefix.length())) + 1;
        }
        return prefix + String.format("%04d", seq);
    }

    /**
     * 11.4 查询工单详情：仅创建人、负责窗口授权工作人员、管理员可查。
     * 全项目统一：资源不存在 404，越权 403。
     */
    @Override
    public Result<TicketItem> getTicketDetail(Long ticketId, Long userId, String role) {
        checkTicketAccess(ticketId, userId, role);
        TicketItem item = ticketMapper.selectTicketDetail(ticketId);
        return Result.success(item);
    }

    @Override
    public Result<Void> acceptTicket(String reply, Long version, Long userId, String role, Long ticketId) {
        Ticket ticket = ticketMapper.selectOneById(ticketId);
        if (ticket == null) {
            throw new BizException("工单不存在", 404);
        }
        if (ticket.getStatus() != workStatus.PENDING) {
            throw new BizException("当前工单状态不允许受理", 409);
        }
        switch (role) {
            case "USER" -> throw new BizException("无权限", 403);
            case "CANTEEN" -> {
                long authorized = windowStaffMapper.selectCountByQuery(QueryWrapper.create().where(WindowStaff::getUserId)
                        .eq(userId).and(WindowStaff::getWindowId).eq(ticket.getWindowId()));
                if (authorized == 0) {
                    throw new BizException("该工单无权限接受", 403);
                }
                canteenAccept(ticketId, version, reply, ticket, userId);
            }
            case "ADMIN" -> adminAccept(ticketId, version, reply, ticket, userId);
            default -> throw new BizException("无权限或权限不正常", 403);
        }
        return Result.successMessage("受理成功");
    }

    private void adminAccept(Long ticketId, Long version, String reply, Ticket ticket, Long userId) {
        String content = reply.strip();
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.execute(status -> {
            // 管理员受理：保留原 assigneeId 不变，仅置状态/受理说明 + 乐观锁版本自增
            int rows = ticketMapper.adminAcceptTicket(ticketId, version, content);
            if (rows == 0) {
                throw new BizException("工单已被受理或版本已更新，请刷新后重试", 409);
            }
            insertAcceptLog(ticketId, "ADMIN", userId, content);
            return null;
        });
        sendTicketNotice(ticket.getCreatorId(), ticketId, "已受理", content);
    }

    private void canteenAccept(Long ticketId, Long version, String reply, Ticket ticket, Long userId) {
        String content = reply.strip();
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.execute(status -> {
            int rows = ticketMapper.acceptTicket(ticketId, version, content, userId);
            if (rows == 0) {
                throw new BizException("工单已被受理或版本已更新，请刷新后重试", 409);
            }
            insertAcceptLog(ticketId, "CANTEEN", userId, content);
            return null;
        });
        sendTicketNotice(ticket.getCreatorId(), ticketId, "已受理", content);
    }

    /**
     * 11.6 更新处理进展：允许 ACCEPTED→PROCESSING 或 PROCESSING→PROCESSING；
     * 同窗口其他工作人员（含原处理人为 null 时接手）视为接管：更新 assigneeId 并在日志说明。
     */
    @Override
    public Result<Void> updateProgress(TicketReplyDTO request, Long ticketId, Long userId, String role) {
        Ticket ticket = ticketMapper.selectOneById(ticketId);
        if (ticket == null) {
            throw new BizException("工单不存在", 404);
        }
        workStatus fromStatus = ticket.getStatus();
        if (fromStatus != workStatus.ACCEPTED && fromStatus != workStatus.PROCESSING) {
            throw new BizException("当前工单状态不允许更新进展", 409);
        }
        if (canHandleTicket(ticket, userId, role)) {
            throw new BizException("无权处理该工单", 403);
        }

        String content = request.getReply().strip();
        // 食堂工作人员非当前处理人更新进展 = 接管（含原处理人为 null 时接手），更新 assigneeId 为本人
        boolean takeover = !Objects.equals(ticket.getAssigneeId(), userId) && "CANTEEN".equals(role);
        Long assigneeId = takeover ? userId : ticket.getAssigneeId();
        String logComment = takeover ? "【接管】" + content : content;

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
            int rows = ticketMapper.progressTicket(ticketId, request.getVersion(), content, assigneeId);
            if (rows == 0) {
                throw new BizException("工单状态已变化或版本已更新，请刷新后重试", 409);
            }
            insertStatusLog(ticketId, fromStatus.name(), workStatus.PROCESSING.name(), userId, role, logComment);
        });

        sendTicketNotice(ticket.getCreatorId(), ticketId, "处理进展更新", content);
        return Result.successMessage("进展更新成功");
    }

    /**
     * 11.7 提交整改结果：仅允许 PROCESSING→PENDING_REVIEW，不改动处理人，提交后通知创建人复核。
     */
    @Override
    public Result<Void> submitReview(TicketReplyDTO request, Long ticketId, Long userId, String role) {
        Ticket ticket = ticketMapper.selectOneById(ticketId);
        if (ticket == null) {
            throw new BizException("工单不存在", 404);
        }
        if (ticket.getStatus() != workStatus.PROCESSING) {
            throw new BizException("当前工单状态不允许提交整改结果", 409);
        }
        if (canHandleTicket(ticket, userId, role)) {
            throw new BizException("无权处理该工单", 403);
        }

        String content = request.getReply().strip();
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
            int rows = ticketMapper.submitReviewTicket(ticketId, request.getVersion(), content);
            if (rows == 0) {
                throw new BizException("工单状态已变化或版本已更新，请刷新后重试", 409);
            }
            insertStatusLog(ticketId, workStatus.PROCESSING.name(), workStatus.PENDING_REVIEW.name(),
                    userId, role, content);
        });

        sendTicketNotice(ticket.getCreatorId(), ticketId, "整改结果已提交，请复核", content);
        return Result.successMessage("提交成功");
    }

    @Override
    public Result<Void> verifyTicket(Long userId, StudentVerifyDTO request, Long ticketId) {
        // 按"工单存在 → 是否本人（排除管理员/工作人员代复核）→ 是否 PENDING_REVIEW（防重复复核 409）"顺序判定
        Ticket ticket = ticketMapper.selectOneById(ticketId);
        if (ticket == null) {
            throw new BizException("工单不存在", 404);
        }
        if (!Objects.equals(ticket.getCreatorId(), userId)) {
            throw new BizException("仅工单创建人可以复核", 403);
        }
        if (ticket.getStatus() != workStatus.PENDING_REVIEW) {
            throw new BizException("仅待复核状态的工单可复核，请勿重复操作", 409);
        }

        String result = request.getResult();
        switch (result) {
            case "PASS" -> passResult(request.getVersion(), request.getComment(), ticket, userId);
            case "RETURN" -> returnResult(request.getVersion(), request.getComment(), ticket, userId);
            default -> throw new BizException("复核结果只支持PASS或RETURN", 400);
        }
        return Result.successMessage("PASS".equals(result) ? "复核通过" : "已退回整改");
    }

    private void returnResult(Long version, String comment, Ticket ticket, Long userId) {
        // RETURN 时 comment 必填最少 2 字（strip 后判断，DTO @Size(min=2) 挡不住纯空格）
        String text = comment == null ? "" : comment.strip();
        if (text.length() < 2) {
            throw new BizException("退回整改时复核说明必填，最少2字", 400);
        }
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
            int rows = ticketMapper.returnTicket(ticket.getId(), version);
            if (rows == 0) {
                throw new BizException("工单状态已变化或版本冲突", 409);
            }
            insertStatusLog(ticket.getId(), workStatus.PENDING_REVIEW.name(), workStatus.PROCESSING.name(),
                    userId, "USER", text);
        });
        // 文档 11.8：RETURN 通知"处理人"继续整改（不是通知创建人）
        if (ticket.getAssigneeId() != null) {
            sendTicketNotice(ticket.getAssigneeId(), ticket.getId(), "复核被退回，请继续整改", text);
        } else {
            notifyWindowStaff(ticket.getWindowId(), ticket.getId(), "工单复核被退回，请窗口继续整改", text);
        }
    }

    private void passResult(Long version, String comment, Ticket ticket, Long userId) {
        String text = (comment == null || comment.isBlank()) ? "复核通过" : comment.strip();
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
            int rows = ticketMapper.passTicket(ticket.getId(), version);
            if (rows == 0) {
                throw new BizException("工单状态已变化或版本冲突", 409);
            }
            insertStatusLog(ticket.getId(), workStatus.PENDING_REVIEW.name(), workStatus.COMPLETED.name(),
                    userId, "USER", text);
        });
        knowledgeAsyncService.syncTicketAfterCommit(ticket.getId());
        // 通知处理人复核已通过（工单完结）
        sendTicketNotice(ticket.getAssigneeId(), ticket.getId(), "复核通过，工单已完成", text);
    }

    /**
     * 11.9 管理员强制关闭：非终态→CLOSED，状态日志 + 审计日志同事务；提交后通知创建人和负责窗口。
     */
    @Override
    public Result<Void> closeTicket(Long ticketId, CloseTicketDTO request, Long adminId) {
        Ticket ticket = ticketMapper.selectOneById(ticketId);
        if (ticket == null) {
            throw new BizException("工单不存在", 404);
        }
        if (ticket.getStatus() == workStatus.COMPLETED || ticket.getStatus() == workStatus.CLOSED) {
            throw new BizException("工单已处于终态，不能继续关闭", 409);
        }
        String reason = request.getReason().strip();
        String fromStatus = ticket.getStatus().name();

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
            int rows = ticketMapper.closeTicket(ticketId, request.getVersion(), reason);
            if (rows == 0) {
                throw new BizException("工单状态已变化或版本冲突", 409);
            }
            insertStatusLog(ticketId, fromStatus, workStatus.CLOSED.name(), adminId, "ADMIN", reason);

            User admin = userMapper.selectOneById(adminId);
            AuditLog auditLog = new AuditLog();
            auditLog.setOperatorId(adminId);
            auditLog.setOperatorNickname(admin == null ? "" : admin.getNickname());
            auditLog.setAction("TICKET_CLOSE");
            auditLog.setTargetType("TICKET");
            auditLog.setTargetId(ticketId);
            auditLog.setReason(reason);
            auditLog.setRequestId("");
            auditLogMapper.insert(auditLog);
        });

        knowledgeAsyncService.syncTicketAfterCommit(ticketId);
        // 提交后通知：创建人 + 负责窗口工作人员（失败只记日志）
        sendTicketNotice(ticket.getCreatorId(), ticketId, "工单已被管理员关闭", reason);
        notifyWindowStaff(ticket.getWindowId(), ticketId, "工单已被管理员关闭：" + ticket.getTicketNo(), reason);
        return Result.successMessage("工单已关闭");
    }

    /**
     * 11.10 查询工单状态日志：权限与工单详情一致，按创建时间升序返回。
     */
    @Override
    public Result<List<TicketLogItem>> listTicketLogs(Long ticketId, Long userId, String role) {
        checkTicketAccess(ticketId, userId, role);
        return Result.success(ticketLogMapper.selectTicketLogs(ticketId));
    }

    private void checkTicketAccess(Long ticketId, Long userId, String role) {
        Ticket t = ticketMapper.selectOneById(ticketId);
        if (t == null) {
            throw new BizException("工单不存在", 404);
        }
        boolean allowed = switch (role) {
            case "ADMIN" -> true;
            case "USER" -> Objects.equals(t.getCreatorId(), userId);
            case "CANTEEN" -> t.getWindowId() != null && windowStaffMapper.selectCountByQuery(
                    QueryWrapper.create()
                            .where(WindowStaff::getUserId).eq(userId)
                            .and(WindowStaff::getWindowId).eq(t.getWindowId())) > 0;
            default -> false;
        };
        if (!allowed) {
            throw new BizException("无权查看该工单", 403);
        }
    }

    /**
     * 11.6/11.7 权限：当前处理人、同窗口授权工作人员或 ADMIN。
     */
    private boolean canHandleTicket(Ticket ticket, Long userId, String role) {
        if ("ADMIN".equals(role)) {
            return true;
        }
        if (Objects.equals(ticket.getAssigneeId(), userId)) {
            return true;
        }
        if (ticket.getWindowId() != null) {
            return windowStaffMapper.selectCountByQuery(QueryWrapper.create()
                    .where(WindowStaff::getUserId).eq(userId)
                    .and(WindowStaff::getWindowId).eq(ticket.getWindowId())) > 0;
        }
        return false;
    }

    private void insertStatusLog(Long ticketId, String fromStatus, String toStatus,
                                 Long operatorId, String operatorRole, String comment) {
        TicketLog logEntry = new TicketLog();
        logEntry.setTicketId(ticketId);
        logEntry.setFromStatus(fromStatus);
        logEntry.setToStatus(toStatus);
        logEntry.setOperatorId(operatorId);
        logEntry.setOperatorRole(operatorRole);
        logEntry.setComment(comment);
        ticketLogMapper.insert(logEntry);
    }

    private void insertAcceptLog(Long ticketId, String operatorRole, Long operatorId, String reply) {
        TicketLog logEntry = new TicketLog();
        logEntry.setTicketId(ticketId);
        logEntry.setFromStatus(workStatus.PENDING.name());
        logEntry.setToStatus(workStatus.ACCEPTED.name());
        logEntry.setOperatorId(operatorId);
        logEntry.setOperatorRole(operatorRole);
        logEntry.setComment(reply);
        ticketLogMapper.insert(logEntry);
    }

    private void sendTicketNotice(Long recipientId, Long ticketId, String statusText, String reply) {
        if (recipientId == null) {
            return;
        }
        try {
            Notification notice = new Notification();
            notice.setRecipientId(recipientId);
            notice.setType("TICKET_STATUS");             // 实体注释规定的类型之一：工单状态通知
            notice.setTitle("你的工单有新进展：" + statusText);
            notice.setContent("处理说明：" + reply);       // 受理说明/进展说明，给本人看没敏感问题
            notice.setBizType("TICKET");                 // 前端点击通知跳转工单详情用
            notice.setBizId(ticketId);
            // readAt 不 set，保持 null = 未读；createdAt 由数据库默认填充
            notificationMapper.insert(notice);
        } catch (Exception e) {
            log.warn("发送工单通知失败, recipientId={}, ticketId={}", recipientId, ticketId, e);
        }
    }

    private PageBean<TicketItem> emptyPageBean(Integer pageNum, Integer pageSize) {
        PageBean<TicketItem> pageBean = new PageBean<>();
        pageBean.setPage(pageNum);
        pageBean.setList(List.of());
        pageBean.setSize(pageSize);
        pageBean.setTotal(0L);
        pageBean.setPages(0);
        return pageBean;
    }

}