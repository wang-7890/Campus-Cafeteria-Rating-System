package com.spring.restaurantdishes.service.impl;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.DishMapper;
import com.spring.restaurantdishes.Mapper.NotificationMapper;
import com.spring.restaurantdishes.Mapper.ReviewMapper;
import com.spring.restaurantdishes.Mapper.TicketLogMapper;
import com.spring.restaurantdishes.Mapper.TicketMapper;
import com.spring.restaurantdishes.Mapper.WindowStaffMapper;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.CreateTicketDTO;
import com.spring.restaurantdishes.model.DTO.GetTicketsDTO;
import com.spring.restaurantdishes.model.DataBase.Dish;
import com.spring.restaurantdishes.model.DataBase.Notification;
import com.spring.restaurantdishes.model.DataBase.Review;
import com.spring.restaurantdishes.model.DataBase.Ticket;
import com.spring.restaurantdishes.model.DataBase.TicketLog;
import com.spring.restaurantdishes.model.DataBase.WindowStaff;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.TicketItem;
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

        // 2. 事务只包写入（ticket + 初始 ticket_log），每次 attempt 独立小事务，撞 ticket_no 唯一索引就重查号重试
        String category = request.getCategory().strip();
        String title = request.getTitle().strip();
        String description = request.getDescription().strip();
        Ticket saved = null;
        for (int attempt = 0; attempt < 5; attempt++) {
            try {
                TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
                saved = transactionTemplate.execute(status -> {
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

                    // 初始状态日志：fromStatus 为 NULL，toStatus 为 PENDING（同事务）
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
                break;   // 插入成功，跳出重试循环
            } catch (DuplicateKeyException e) {
                // 撞 uk_ticket_no（前面有幂等锁/复查，不是 client_request_id 冲突）→ 下一轮重新取号
                log.warn("工单号并发冲突，准备第 {} 次重试", attempt + 2);
            }
        }
        if (saved == null) {
            throw new BizException("工单创建繁忙，请稍后重试", 409);
        }

        // 3. 事务已提交：通知负责窗口工作人员（通知失败绝不回滚工单，只记日志）
        notifyWindowStaff(dish.getWindowId(), saved.getId(), saved.getTicketNo(), title);

        return Result.success(toTicketResult(saved));
    }

    private void notifyWindowStaff(Long windowId, Long ticketId, String ticketNo, String title) {
        try {
            List<WindowStaff> staffList = windowStaffMapper.selectListByQuery(
                    QueryWrapper.create().where(WindowStaff::getWindowId).eq(windowId));
            for (WindowStaff staff : staffList) {
                Notification notice = new Notification();
                notice.setRecipientId(staff.getUserId());
                notice.setType("TICKET_STATUS");
                notice.setTitle("有新工单待受理");
                notice.setContent("工单 " + ticketNo + "：" + title);
                notice.setBizType("TICKET");
                notice.setBizId(ticketId);
                notificationMapper.insert(notice);
            }
        } catch (Exception e) {
            log.warn("工单创建后通知窗口工作人员失败, ticketId={}", ticketId, e);
        }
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
        TicketItem item = ticketMapper.selectTicketDetail(ticketId);
        if (item == null) {
            throw new BizException("工单不存在", 404);
        }
        boolean allowed = switch (role) {
            case "ADMIN" -> true;
            case "USER" -> Objects.equals(item.getCreatorId(), userId);
            case "CANTEEN" -> item.getWindowId() != null && windowStaffMapper.selectCountByQuery(
                    QueryWrapper.create()
                            .where(WindowStaff::getUserId).eq(userId)
                            .and(WindowStaff::getWindowId).eq(item.getWindowId())) > 0;
            default -> false;
        };
        if (!allowed) {
            throw new BizException("无权查看该工单", 403);
        }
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
        notifyTicketCreator(ticket.getCreatorId(), ticketId, "已受理", content);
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
        notifyTicketCreator(ticket.getCreatorId(), ticketId, "已受理", content);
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

    private void notifyTicketCreator(Long creatorId, Long ticketId, String statusText, String reply) {
        try {
            Notification notice = new Notification();
            notice.setRecipientId(creatorId);            // 接收人 = 工单创建人（ticket.getCreatorId()）
            notice.setType("TICKET_STATUS");             // 实体注释规定的类型之一：工单状态通知
            notice.setTitle("你的工单有新进展：" + statusText);
            notice.setContent("处理说明：" + reply);       // 受理说明/进展说明，给本人看没敏感问题
            notice.setBizType("TICKET");                 // 前端点击通知跳转工单详情用
            notice.setBizId(ticketId);
            // readAt 不 set，保持 null = 未读；createdAt 由数据库默认填充
            notificationMapper.insert(notice);
        } catch (Exception e) {
            // 文档硬规定：通知失败不能影响已提交的工单/业务操作，只记日志
            log.warn("通知工单创建人失败, creatorId={}, ticketId={}", creatorId, ticketId, e);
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
