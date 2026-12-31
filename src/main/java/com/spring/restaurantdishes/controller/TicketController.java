package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.*;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.TicketItem;
import com.spring.restaurantdishes.model.VO.TicketLogItem;
import com.spring.restaurantdishes.service.TicketService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@Validated
public class TicketController {
    @Autowired
    private TicketService ticketService;

    @PostMapping("/tickets")
    public Result<Map<String,Object>> createTicket(@Validated @RequestBody CreateTicketDTO request){
        isUser();
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return ticketService.createTicket(request,userId);
    }

    @GetMapping("/tickets")
    public Result<PageBean<TicketItem>> getTickets(@Validated @ModelAttribute GetTicketsDTO request){
        Map<String,Object> claims = threadLocalUtils.get();
        String role = (String) claims.get("role");
        Long userId = (Long) claims.get("userId");
        return ticketService.getAllTickets(role,request,userId);
    }

    //11.4 查询工单详情（创建人/负责窗口工作人员/管理员）
    @GetMapping("/tickets/{id}")
    public Result<TicketItem> getTicketDetail(@PathVariable("id") Long id) {
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        String role = (String) claims.get("role");
        return ticketService.getTicketDetail(id, userId, role);
    }

    @PutMapping("/tickets/{id}/accept")
    public Result<Void> acceptTicket(@PathVariable("id") Long ticketId,
                                     @Validated @RequestBody AcceptTicketDTO request) {
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        String role = (String) claims.get("role");
        return ticketService.acceptTicket(request.getReply(), request.getVersion(), userId, role, ticketId);
    }

    //11.6 更新处理进展
    @PutMapping("/tickets/{id}/progress")
    public Result<Void> updateProgress(@PathVariable("id") Long ticketId,
                                       @Validated @RequestBody TicketReplyDTO request) {
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        String role = (String) claims.get("role");
        return ticketService.updateProgress(request, ticketId, userId, role);
    }

    //11.7 提交整改结果
    @PutMapping("/tickets/{id}/submit-review")
    public Result<Void> submitReview(@PathVariable("id") Long ticketId,
                                     @Validated @RequestBody TicketReplyDTO request) {
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        String role = (String) claims.get("role");
        return ticketService.submitReview(request, ticketId, userId, role);
    }

    @PutMapping("/tickets/{id}/verify")
    public Result<Void> verifyTicket(@Validated @RequestBody StudentVerifyDTO request,@PathVariable("id")Long ticketId){
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        return ticketService.verifyTicket(userId,request,ticketId);
    }

    //11.9 管理员强制关闭工单
    @PutMapping("/admin/tickets/{id}/close")
    public Result<Void> closeTicket(@PathVariable("id") Long ticketId,
                                    @Validated @RequestBody CloseTicketDTO request) {
        Long adminId = requireAdmin();
        return ticketService.closeTicket(ticketId, request, adminId);
    }

    //11.10 查询工单状态日志（权限与工单详情一致）
    @GetMapping("/tickets/{id}/logs")
    public Result<List<TicketLogItem>> listTicketLogs(@PathVariable("id") Long ticketId) {
        Map<String, Object> claims = threadLocalUtils.get();
        Long userId = (Long) claims.get("userId");
        String role = (String) claims.get("role");
        return ticketService.listTicketLogs(ticketId, userId, role);
    }

    @org.springframework.beans.factory.annotation.Autowired
    private com.spring.restaurantdishes.service.RagService ragService;

    @PostMapping("/tickets/similar")
    public Result<java.util.List<com.spring.restaurantdishes.model.ai.SimilarTicketItem>> similarTickets(
            @RequestBody com.spring.restaurantdishes.model.ai.SimilarTicketRequest request) {
        return Result.success(ragService.similarTickets(request));
    }

    private Long requireAdmin() {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"ADMIN".equals(claims.get("role"))) {
            throw new BizException("无管理员权限", 403);
        }
        return (Long) claims.get("userId");
    }

    private void isUser() {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"USER".equals(claims.get("role"))) {
            throw new BizException("无权限", 403);
        }
    }
}
