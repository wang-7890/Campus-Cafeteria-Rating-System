package com.spring.restaurantdishes.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spring.restaurantdishes.Mapper.DishMapper;
import com.spring.restaurantdishes.Mapper.FavoriteMapper;
import com.spring.restaurantdishes.Mapper.UserPreferenceMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.FavoritePageDTO;
import com.spring.restaurantdishes.model.DTO.SavePreferenceDTO;
import com.spring.restaurantdishes.model.DataBase.Dish;
import com.spring.restaurantdishes.model.DataBase.Favorite;
import com.spring.restaurantdishes.model.DataBase.UserPreference;
import com.spring.restaurantdishes.model.PageBean;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.VO.FavoriteDishVO;
import com.spring.restaurantdishes.model.VO.PreferenceVo;
import com.spring.restaurantdishes.service.FavoritesService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
public class FavoritesServiceImpl implements FavoritesService {
    @Autowired
    private DishMapper dishMapper;
    @Autowired
    PlatformTransactionManager transactionManager;
    @Autowired
    private FavoriteMapper favoriteMapper;
    @Autowired
    private UserPreferenceMapper userPreferenceMapper;
    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public Result<Void> addFavorite(Long dishId, Long userId) {
        Dish dish = dishMapper.selectOneById(dishId);
        if (dish == null || dish.getStatus() == 0) {
            throw new BizException("菜品不存在或已下架", 404);
        }
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        return transactionTemplate.execute(status -> {
            try {
                Favorite favorite = new Favorite();
                favorite.setUserId(userId);
                favorite.setDishId(dish.getId());
                favoriteMapper.insert(favorite);
            } catch (DuplicateKeyException e) {
                // uk_user_dish 冲突 = 已收藏过，幂等视为成功（不能交给全局 409 处理）
            }
            return Result.success();
        });
    }

    @Override
    public Result<Void> removeFavorite(Long dishId, Long userId) {
        // 幂等：按 (userId, dishId) 删除，原本不存在（删 0 行）同样返回成功；
        // 不校验菜品是否存在/上架：菜品下架后仍允许取消历史收藏（接口文档 10.2）
        QueryWrapper wrapper = QueryWrapper.create()
                .where(Favorite::getUserId).eq(userId)
                .and(Favorite::getDishId).eq(dishId);
        favoriteMapper.deleteByQuery(wrapper);
        return Result.success();
    }

    @Override
    public Result<PageBean<FavoriteDishVO>> getFavoriteDish(Long userId, FavoritePageDTO request) {
        Integer pageNum = request.getPage();
        Integer pageSize = request.getSize();

        long count = favoriteMapper.countUserFavorites(userId);
        if (count == 0) {
            PageBean<FavoriteDishVO> empty = new PageBean<>();
            empty.setList(List.of());
            empty.setPage(pageNum);
            empty.setSize(pageSize);
            empty.setTotal(0L);
            empty.setPages(0);
            return Result.success(empty);
        }
        int offset = (pageNum - 1)*pageSize;
        List<FavoriteDishVO> favoriteDishVOList = favoriteMapper.pageUserFavorites(userId, offset, pageSize);
        PageBean<FavoriteDishVO> pageBean = new PageBean<>();
        pageBean.setList(favoriteDishVOList);
        pageBean.setPage(pageNum);
        pageBean.setSize(pageSize);
        pageBean.setTotal(count);
        pageBean.setPages((count + pageSize - 1) / pageSize);

        return Result.success(pageBean);
    }

    /**
     * 10.4 查询我的饮食偏好：未设置时返回 maxPrice=null、三个空数组。
     */
    @Override
    public Result<PreferenceVo> getPreference(Long userId) {
        PreferenceVo vo = new PreferenceVo();
        UserPreference saved = userPreferenceMapper.selectOneById(userId);
        if (saved == null) {
            return Result.success(vo);
        }
        vo.setMaxPrice(saved.getMaxPrice());
        vo.setPreferredCategories(parseList(saved.getPreferredCategories()));
        vo.setExcludedCategories(parseList(saved.getExcludedCategories()));
        vo.setTasteTags(parseList(saved.getTasteTags()));
        return Result.success(vo);
    }

    /**
     * 10.5 保存我的饮食偏好：全量覆盖写（UPSERT）。
     * 数组校验：strip、去重后 ≤5 个，长度符合要求，排除分类与偏好分类不得交集。
     */
    @Override
    public Result<Void> savePreference(Long userId, SavePreferenceDTO request) {
        List<String> preferred = cleanList(request.getPreferredCategories(), 20);
        List<String> excluded = cleanList(request.getExcludedCategories(), 20);
        List<String> tags = cleanList(request.getTasteTags(), 15);
        if (preferred == null || excluded == null || tags == null) {
            throw new BizException("分类/标签每个最多5个，且单条长度不合法（分类1~20字，标签1~15字）", 400);
        }

        Set<String> preferredSet = new HashSet<>(preferred);
        for (String item : excluded) {
            if (preferredSet.contains(item)) {
                throw new BizException("排除分类不得与偏好分类重复: " + item, 400);
            }
        }

        try {
            // 直接走 UPSERT 单语句（原子），不用 flex 的 insert（实体主键标了 KeyType.Auto 会忽略 user_id）
            userPreferenceMapper.upsert(
                    userId,
                    request.getMaxPrice(),
                    objectMapper.writeValueAsString(preferred),
                    objectMapper.writeValueAsString(excluded),
                    objectMapper.writeValueAsString(tags));
        } catch (JsonProcessingException e) {
            throw new BizException("偏好数据序列化失败", 500);
        }
        return Result.success();
    }

    /** 字符串列表清洗：strip、去空白元素、去重；超 5 个或单条超长返回 null */
    private List<String> cleanList(List<String> raw, int maxLen) {
        List<String> list = raw.stream()
                .map(String::strip)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
        if (list.size() > 5 || list.stream().anyMatch(s -> s.length() > maxLen)) {
            return null;
        }
        return list;
    }

    private List<String> parseList(String json) {
        if (!StringUtils.hasText(json)) {
            return new ArrayList<>();
        }
        try {
            List<String> list = objectMapper.readValue(json, new TypeReference<List<String>>() {});
            return list == null ? new ArrayList<>() : list;
        } catch (JsonProcessingException e) {
            log.warn("饮食偏好 JSON 解析失败，按空数组处理: {}", json, e);
            return new ArrayList<>();
        }
    }
}
