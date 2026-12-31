package com.spring.restaurantdishes.service.impl;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.NotificationMapper;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.GetNotificationDTO;
import com.spring.restaurantdishes.model.DataBase.Notification;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.MyNotificationVO;
import com.spring.restaurantdishes.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;

@Service
public class NotificationServiceImpl implements NotificationService {
    @Autowired
    private NotificationMapper notificationMapper;

    @Override
    public Result<PageBean<MyNotificationVO>> getNotifications(GetNotificationDTO request, Long userId) {
        int pageNum = request.getPage();
        int pageSize = request.getSize();

        // 仅查本人通知；readStatus 通过 read_at 是否为 NULL 判断（无 read_status 列）
        QueryWrapper queryWrapper = QueryWrapper.create().where(Notification::getRecipientId).eq(userId);
        if (StringUtils.hasText(request.getType())) {
            queryWrapper.and(Notification::getType).eq(request.getType());
        }
        if (StringUtils.hasText(request.getReadStatus())) {
            if ("UNREAD".equals(request.getReadStatus())) {
                queryWrapper.and(Notification::getReadAt).isNull();
            } else {
                queryWrapper.and(Notification::getReadAt).isNotNull();
            }
        }
        queryWrapper.orderBy(Notification::getCreatedAt, false).orderBy(Notification::getId, false);

        Page<MyNotificationVO> page = notificationMapper.paginateAs(pageNum, pageSize, queryWrapper, MyNotificationVO.class);
        PageBean<MyNotificationVO> pageBean = new PageBean<>();
        pageBean.setList(page.getRecords());
        pageBean.setSize(page.getPageSize());
        pageBean.setPage(page.getPageNumber());
        pageBean.setPages(page.getTotalPage());
        pageBean.setTotal(page.getTotalRow());
        return Result.success(pageBean);
    }

    @Override
    public Result<Map<String,Integer>> countUnread(Long userId) {
        int count = notificationMapper.countUnread(userId);
        return Result.success(Map.of("count",count));
    }

    /**
     * 12.4 全部标记已读：仅把本人未读（read_at IS NULL）的通知置为当前时间。
     * 单条条件 UPDATE 原子执行，返回实际影响行数；已读通知的 read_at 不会被覆盖，重复调用返回 0。
     */
    @Override
    public Result<Map<String, Integer>> readAll(Long userId) {
        Notification update = new Notification();
        update.setReadAt(LocalDateTime.now());
        QueryWrapper wrapper = QueryWrapper.create()
                .where(Notification::getRecipientId).eq(userId)
                .and(Notification::getReadAt).isNull();
        int updatedCount = notificationMapper.updateByQuery(update, wrapper);
        return Result.success(Map.of("updatedCount", updatedCount));
    }

    @Override
    public Result<Void> readOne(Long userId, Long notificationId) {
        Notification notification = notificationMapper.selectOneById(notificationId);
        if (notification == null){
            throw new BizException("通知不存在", 404);
        }
        if (!Objects.equals(notification.getRecipientId(),userId)){
            throw new BizException("只能操作本人通知", 403);
        }
        Notification update = new Notification();
        update.setReadAt(LocalDateTime.now());
        notificationMapper.updateByQuery(update,QueryWrapper.create()
                .where(Notification::getId).eq(notificationId).and(Notification::getReadAt)
                .isNull());
        return Result.success();
    }
}
