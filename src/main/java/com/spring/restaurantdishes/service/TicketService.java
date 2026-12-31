package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.DTO.CloseTicketDTO;
import com.spring.restaurantdishes.model.DTO.CreateTicketDTO;
import com.spring.restaurantdishes.model.DTO.GetTicketsDTO;
import com.spring.restaurantdishes.model.DTO.StudentVerifyDTO;
import com.spring.restaurantdishes.model.DTO.TicketReplyDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.TicketItem;
import com.spring.restaurantdishes.model.VO.TicketLogItem;

import java.util.List;
import java.util.Map;

public interface TicketService {
    Result<Map<String, Object>> createTicket(CreateTicketDTO request, Long userId);

    Result<PageBean<TicketItem>> getAllTickets(String role, GetTicketsDTO request, Long userId);

    Result<TicketItem> getTicketDetail(Long ticketId, Long userId, String role);

    Result<Void> acceptTicket(String reply, Long version, Long userId, String role, Long ticketId);

    Result<Void> updateProgress(TicketReplyDTO request, Long ticketId, Long userId, String role);

    Result<Void> submitReview(TicketReplyDTO request, Long ticketId, Long userId, String role);

    Result<Void> verifyTicket(Long userId, StudentVerifyDTO request, Long ticketId);

    Result<Void> closeTicket(Long ticketId, CloseTicketDTO request, Long adminId);

    Result<List<TicketLogItem>> listTicketLogs(Long ticketId, Long userId, String role);
}
