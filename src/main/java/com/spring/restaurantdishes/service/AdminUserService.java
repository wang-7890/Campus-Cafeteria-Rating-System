package com.spring.restaurantdishes.service;

import com.spring.restaurantdishes.model.DTO.AdminUserQueryDTO;
import com.spring.restaurantdishes.model.DTO.AuditLogQueryDTO;
import com.spring.restaurantdishes.model.DTO.CreateAdminUserDTO;
import com.spring.restaurantdishes.model.DTO.UpdateUserStatusDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.AdminUserVO;
import com.spring.restaurantdishes.model.VO.AuditLogVO;

import java.util.Map;

public interface AdminUserService {
    Result<PageBean<AdminUserVO>> pageUsers(AdminUserQueryDTO request);

    Result<Map<String, Long>> createUser(CreateAdminUserDTO request);

    Result<Void> updateUserStatus(Long targetUserId, UpdateUserStatusDTO request, Long adminId);

    Result<PageBean<AuditLogVO>> pageAuditLogs(AuditLogQueryDTO request);
}
