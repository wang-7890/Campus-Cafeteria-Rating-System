package com.spring.restaurantdishes.service.impl;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.AuditLogMapper;
import com.spring.restaurantdishes.Mapper.CanteenMapper;
import com.spring.restaurantdishes.Mapper.CanteenWindowMapper;
import com.spring.restaurantdishes.Mapper.DishMapper;
import com.spring.restaurantdishes.Mapper.DishSupplyMapper;
import com.spring.restaurantdishes.Mapper.WindowStaffMapper;
import com.spring.restaurantdishes.Mapper.userMapper;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.*;
import com.spring.restaurantdishes.model.DataBase.*;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.enums.CanteenStatus;
import com.spring.restaurantdishes.model.enums.dishSupplyStatus;
import com.spring.restaurantdishes.model.VO.CanteensVo;
import com.spring.restaurantdishes.model.VO.DishListItem;
import com.spring.restaurantdishes.model.VO.WindowsVo;
import com.spring.restaurantdishes.service.CanteenAndWindowsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
public class CanteenAndWindowsServiceImpl implements CanteenAndWindowsService {
    @Autowired
    private CanteenMapper canteenMapper;
    @Autowired
    private CanteenWindowMapper canteenWindowMapper;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private userMapper userMapper;
    @Autowired
    private WindowStaffMapper windowStaffMapper;
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    private DishSupplyMapper dishSupplyMapper;
    @Autowired
    private AuditLogMapper auditLogMapper;
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public Result<List<CanteensVo>> getCanteens() {
        // 接口文档 9.1：启用中的食堂，按名称升序、食堂 ID 升序
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(Canteen::getStatus).eq(CanteenStatus.ENABLED)
                .orderBy(Canteen::getName, true)
                .orderBy(Canteen::getId, true);
        return Result.success(canteenMapper.selectListByQueryAs(queryWrapper, CanteensVo.class));
    }

    @Override
    public Result<List<WindowsVo>> getWindows(Long canteenId) {
        Canteen canteen = canteenMapper.selectOneById(canteenId);
        if (canteen == null) {
            throw new BizException("食堂不存在", 404);
        }
        // 接口文档 9.2：返回该食堂启用中的窗口
        QueryWrapper queryWrapper = QueryWrapper.create()
                .where(CanteenWindow::getStatus).eq(CanteenStatus.ENABLED)
                .and(CanteenWindow::getCanteenId).eq(canteenId)
                .orderBy(CanteenWindow::getId, true);
        List<WindowsVo> windowsVos = canteenWindowMapper.selectListByQueryAs(queryWrapper, WindowsVo.class);
        return Result.success(windowsVos);
    }

    @Override
    public Result<Map<String, Long>> addNewCanteen(AddNewCanteenDTO newCanteen) {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        return transactionTemplate.execute(status -> {
            String canteenName = newCanteen.getName().strip();
            Canteen duplicated = canteenMapper.selectOneByQuery(
                    QueryWrapper.create().where(Canteen::getName).eq(canteenName));
            if (duplicated != null) {
                throw new BizException("同名冲突", 409);
            }
            Canteen canteen = new Canteen();
            canteen.setName(canteenName);
            canteen.setLocation(newCanteen.getLocation() == null ? null : newCanteen.getLocation().strip());
            canteen.setStatus(CanteenStatus.ENABLED.name());
            canteenMapper.insert(canteen);
            return Result.success(Map.of("canteenId", canteen.getId()));
        });
    }

    /**
     * 9.4 修改食堂：全量更新 name/location/status。
     * 停用只改 status，不删除菜品和评价；9.8 供应状态修改需自行校验食堂启用状态。
     */
    @Override
    public Result<Void> updateCanteen(Long id, UpdateCanteenDTO request) {
        Canteen canteen = canteenMapper.selectOneById(id);
        if (canteen == null) {
            throw new BizException("食堂不存在", 404);
        }
        String name = request.getName().strip();
        Canteen duplicated = canteenMapper.selectOneByQuery(QueryWrapper.create()
                .where(Canteen::getName).eq(name)
                .and(Canteen::getId).ne(id));
        if (duplicated != null) {
            throw new BizException("同名冲突", 409);
        }

        Canteen update = new Canteen();
        update.setId(id);
        update.setName(name);
        update.setLocation(request.getLocation().strip());
        update.setStatus(request.getStatus());
        canteenMapper.update(update);
        return Result.successMessage("修改成功");
    }

    @Override
    public Result<Map<String, Long>> addNewWindows(AddNewWindowDTO newWindow) {
        // 文档 9.5：canteenId 必须是启用中的食堂
        Canteen canteen = canteenMapper.selectOneById(newWindow.getCanteenId());
        if (canteen == null || !CanteenStatus.ENABLED.name().equals(canteen.getStatus())) {
            throw new BizException("食堂不存在或未启用", 400);
        }
        String name = newWindow.getName().strip();
        List<Long> staffIds = distinctStaffIds(newWindow.getStaffUserIds());
        validateStaffRoles(staffIds);

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        Map<String, Long> result = transactionTemplate.execute(status -> {
            long duplicated = canteenWindowMapper.selectCountByQuery(QueryWrapper.create()
                    .where(CanteenWindow::getCanteenId).eq(canteen.getId())
                    .and(CanteenWindow::getName).eq(name));
            if (duplicated > 0) {
                throw new BizException("同一食堂内窗口名称重复", 409);
            }
            CanteenWindow canteenWindow = new CanteenWindow();
            canteenWindow.setCanteenId(canteen.getId());
            canteenWindow.setName(name);
            canteenWindow.setStatus(CanteenStatus.ENABLED.name());
            canteenWindowMapper.insert(canteenWindow);

            insertStaffBindings(canteenWindow.getId(), staffIds);
            return Map.of("windowId", canteenWindow.getId());
        });
        return Result.success(result);
    }

    /**
     * 9.6 修改窗口：全量更新窗口授权（先删后插，同事务）；
     * 窗口字段与授权 + 审计日志同一事务（数据库文档 v2 6.2）。
     * 权限实时查 window_staff，取消授权后下一请求立即生效，无需改 Session。
     */
    @Override
    public Result<Void> updateWindows(Long id, UpdateWindowDTO request, Long adminId) {
        CanteenWindow window = canteenWindowMapper.selectOneById(id);
        if (window == null) {
            throw new BizException("窗口不存在", 404);
        }
        Canteen canteen = canteenMapper.selectOneById(request.getCanteenId());
        if (canteen == null || !CanteenStatus.ENABLED.name().equals(canteen.getStatus())) {
            throw new BizException("食堂不存在或未启用", 400);
        }
        String name = request.getName().strip();
        List<Long> staffIds = distinctStaffIds(request.getStaffUserIds());
        validateStaffRoles(staffIds);

        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.executeWithoutResult(status -> {
            long duplicated = canteenWindowMapper.selectCountByQuery(QueryWrapper.create()
                    .where(CanteenWindow::getCanteenId).eq(request.getCanteenId())
                    .and(CanteenWindow::getName).eq(name)
                    .and(CanteenWindow::getId).ne(id));
            if (duplicated > 0) {
                throw new BizException("同一食堂内窗口名称重复", 409);
            }

            CanteenWindow update = new CanteenWindow();
            update.setId(id);
            update.setCanteenId(request.getCanteenId());
            update.setName(name);
            update.setStatus(request.getStatus());
            canteenWindowMapper.update(update);

            // 全量替换授权：先清空该窗口授权，再插入新列表（空数组即清空）
            windowStaffMapper.deleteByQuery(
                    QueryWrapper.create().where(WindowStaff::getWindowId).eq(id));
            insertStaffBindings(id, staffIds);

            User admin = userMapper.selectOneById(adminId);
            AuditLog auditLog = new AuditLog();
            auditLog.setOperatorId(adminId);
            auditLog.setOperatorNickname(admin == null ? "" : admin.getNickname());
            auditLog.setAction("WINDOW_STAFF_UPDATE");
            auditLog.setTargetType("CANTEEN_WINDOW");
            auditLog.setTargetId(id);
            auditLog.setReason("更新窗口及授权人员, staffIds=" + staffIds);
            auditLogMapper.insert(auditLog);
        });
        return Result.successMessage("修改成功");
    }

    /**
     * 9.7 食堂端查询本窗口菜品：只返回该工作人员授权窗口内的菜品（含已上架和已下架）；
     * 未绑定任何窗口返回空分页，绝不查全表。
     */
    @Override
    public Result<PageBean<DishListItem>> getCanteenDishes(Long staffId, CanteenDishesQuery request) {
        int pageNum = request.getPage();
        int pageSize = request.getSize();

        List<Long> windowIds = windowStaffMapper.selectListByQuery(
                        QueryWrapper.create().where(WindowStaff::getUserId).eq(staffId))
                .stream().map(WindowStaff::getWindowId).distinct().toList();
        if (windowIds.isEmpty()) {
            return Result.success(emptyCanteenPage(pageNum, pageSize));
        }

        QueryWrapper wrapper = QueryWrapper.create().where(Dish::getWindowId).in(windowIds);
        if (StringUtils.hasText(request.getKeyword())) {
            wrapper.and(Dish::getName).like(request.getKeyword().strip());
        }
        if (request.getStatus() != null) {
            wrapper.and(Dish::getStatus).eq(request.getStatus());
        }
        if (StringUtils.hasText(request.getSupplyStatus())) {
            List<Long> soldOutIds = dishSupplyMapper.selectSoldOutDishIds(currentMealPeriod());
            if ("SOLD_OUT".equals(request.getSupplyStatus())) {
                if (soldOutIds.isEmpty()) {
                    return Result.success(emptyCanteenPage(pageNum, pageSize));
                }
                wrapper.and(Dish::getId).in(soldOutIds);
            } else if (!soldOutIds.isEmpty()) {
                wrapper.and(Dish::getId).notIn(soldOutIds);
            }
        }
        wrapper.orderBy(Dish::getCreatedAt, false).orderBy(Dish::getId, false);

        Page<DishListItem> page = dishMapper.paginateAs(pageNum, pageSize, wrapper, DishListItem.class);
        PageBean<DishListItem> bean = new PageBean<>();
        bean.setList(page.getRecords());
        bean.setPage(page.getPageNumber());
        bean.setSize(page.getPageSize());
        bean.setTotal(page.getTotalRow());
        bean.setPages(page.getTotalPage());
        return Result.success(bean);
    }

    @Override
    public Result<Void> updateDishSupplyStatus(Long dishId, UpdateDishSupplyDTO request, Long userId) {
        Dish dish = dishMapper.selectOneById(dishId);
        if (dish == null) {
            throw new BizException("菜品不存在", 404);          // 不存在 → 404
        }
        if (!Integer.valueOf(1).equals(dish.getStatus())) {      // 1=上架，0=下架；这里 !=1 才拦截
            throw new BizException("菜品已下架，请先由管理员上架", 409);
        }
        if (dish.getWindowId() == null) {
            throw new BizException("菜品未绑定窗口，请联系管理员完成绑定", 409);
        }
        Long canteenId = dish.getCanteenId();
        Canteen canteen = canteenMapper.selectOneById(canteenId);
        if (canteen == null || !canteen.getStatus().equals(CanteenStatus.ENABLED.name())){
            throw new BizException("所属食堂已停用，不能修改供应状态",409);
        }
        List<WindowStaff> staffList = windowStaffMapper.selectListByQuery(QueryWrapper.create().where(WindowStaff::getWindowId)
                .eq(dish.getWindowId()));
        boolean authorized = false;
        if (staffList != null) {
            authorized = staffList.stream().anyMatch(windowStaff ->
                    Objects.equals(userId,windowStaff.getUserId()));
        }
        if (!authorized){
            throw new BizException("无权操作非授权窗口菜品的供应状态", 403);
        }
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.execute(status -> {
            LocalDate supplyDate = (request.getSupplyDate() == null || request.getSupplyDate().isBlank())
                    ? LocalDate.now() : LocalDate.parse(request.getSupplyDate());
            String mealPeriod = (request.getMealPeriod() == null || request.getMealPeriod().isBlank())
                    ? "ALL_DAY" : request.getMealPeriod();
            DishSupply exist = dishSupplyMapper.selectOneByQuery(QueryWrapper.create()
                    .where(DishSupply::getDishId).eq(dishId)
                    .and(DishSupply::getSupplyDate).eq(supplyDate)
                    .and(DishSupply::getMealPeriod).eq(mealPeriod));

            if (exist == null){
                DishSupply dishSupply = new DishSupply();
                dishSupply.setDishId(dishId);
                dishSupply.setSupplyDate(supplyDate);
                dishSupply.setMealPeriod(mealPeriod);
                dishSupply.setSupplyStatus(dishSupplyStatus.valueOf(request.getSupplyStatus()));
                dishSupply.setVersion(0);
                dishSupplyMapper.insert(dishSupply);
            }else {
                int version = Math.toIntExact(request.getVersion());
                int rows = dishSupplyMapper.updateSupplyWithVersion(exist.getId(),version,request.getSupplyStatus());
                if (rows == 0){
                    throw new BizException("供应状态已被他人修改，请刷新后重试", 409);
                }
            }
            return null;
        });
        try{
            stringRedisTemplate.delete("canteen:dish:detail:" + dishId);
        } catch (Exception e) {
            log.warn("失败");
        }
        return Result.successMessage("修改成功");
    }

    private List<Long> distinctStaffIds(List<Long> raw) {
        if (raw == null) {
            return List.of();
        }
        return raw.stream().distinct().toList();
    }

    private void validateStaffRoles(List<Long> staffIds) {
        for (Long staffId : staffIds) {
            User staff = userMapper.selectOneById(staffId);
            if (staff == null || !"CANTEEN".equals(staff.getRole())) {
                throw new BizException("授权用户不存在或不具备食堂工作人员角色: " + staffId, 400);
            }
        }
    }

    private void insertStaffBindings(Long windowId, List<Long> staffIds) {
        for (Long staffId : staffIds) {
            WindowStaff ws = new WindowStaff();
            ws.setWindowId(windowId);
            ws.setUserId(staffId);
            windowStaffMapper.insert(ws);
        }
    }

    private String currentMealPeriod() {
        int hour = LocalTime.now().getHour();
        if (hour < 10) return "BREAKFAST";
        if (hour < 15) return "LUNCH";
        return "DINNER";
    }

    private PageBean<DishListItem> emptyCanteenPage(int pageNum, int pageSize) {
        PageBean<DishListItem> empty = new PageBean<>();
        empty.setList(List.of());
        empty.setPage(pageNum);
        empty.setSize(pageSize);
        empty.setTotal(0L);
        empty.setPages(0);
        return empty;
    }
}
