package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.DTO.CreateTicketDTO;
import com.spring.restaurantdishes.model.DTO.GetTicketsDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.TicketItem;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;

public interface TicketService {
    Result<Map<String, Object>> createTicket(CreateTicketDTO request, Long userId);

    Result<PageBean<TicketItem>> getAllTickets(String role, GetTicketsDTO request, Long userId);

    Result<TicketItem> getTicketDetail(Long ticketId, Long userId, String role);

    Result<Void> acceptTicket(String reply, Long version, Long userId, String role, Long ticketId);
}
