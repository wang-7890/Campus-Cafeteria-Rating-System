package com.spring.restaurantdishes.controller;

import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.AdminUserQueryDTO;
import com.spring.restaurantdishes.model.DTO.AuditLogQueryDTO;
import com.spring.restaurantdishes.model.DTO.CreateAdminUserDTO;
import com.spring.restaurantdishes.model.DTO.UpdateUserStatusDTO;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.AdminUserVO;
import com.spring.restaurantdishes.model.VO.AuditLogVO;
import com.spring.restaurantdishes.service.AdminUserService;
import com.spring.restaurantdishes.utils.threadLocalUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 用户与系统管理（第 14 章），仅 ADMIN 可访问
 */
@RestController
@RequestMapping("/api")
public class AdminUserController {
    @Autowired
    private AdminUserService adminUserService;

    //14.1 管理员分页查询用户
    @GetMapping("/admin/users")
    public Result<PageBean<AdminUserVO>> pageUsers(@Validated @ModelAttribute AdminUserQueryDTO request) {
        requireAdmin();
        return adminUserService.pageUsers(request);
    }

    //14.2 创建后台账号
    @PostMapping("/admin/users")
    public Result<Map<String, Long>> createUser(@Validated @RequestBody CreateAdminUserDTO request) {
        requireAdmin();
        return adminUserService.createUser(request);
    }

    //14.3 启用或禁用用户
    @PutMapping("/admin/users/{id}/status")
    public Result<Void> updateUserStatus(@PathVariable("id") Long id,
                                         @Validated @RequestBody UpdateUserStatusDTO request) {
        Long adminId = requireAdmin();
        return adminUserService.updateUserStatus(id, request, adminId);
    }

    //14.4 查询管理员审计日志
    @GetMapping("/admin/audit-logs")
    public Result<PageBean<AuditLogVO>> pageAuditLogs(@Validated @ModelAttribute AuditLogQueryDTO request) {
        requireAdmin();
        return adminUserService.pageAuditLogs(request);
    }

    private Long requireAdmin() {
        Map<String, Object> claims = threadLocalUtils.get();
        if (claims == null || !"ADMIN".equals(claims.get("role"))) {
            throw new BizException("无管理员权限", 403);
        }
        return (Long) claims.get("userId");
    }
}
