package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.AcceptTicketDTO;
import com.spring.restaurantdishes.model.DTO.CreateTicketDTO;
import com.spring.restaurantdishes.model.DTO.GetTicketsDTO;
import com.spring.restaurantdishes.model.DataBase.Ticket;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.TicketItem;
import com.spring.restaurantdishes.service.TicketService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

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

    private void isUser() {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"USER".equals(claims.get("role"))) {
            throw new BizException("无权限", 403);
        }
    }
}
