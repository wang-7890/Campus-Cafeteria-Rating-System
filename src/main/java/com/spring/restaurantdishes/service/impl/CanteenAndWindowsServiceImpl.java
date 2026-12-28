package com.spring.restaurantdishes.service.impl;

import com.mybatisflex.core.query.QueryWrapper;
import com.spring.restaurantdishes.Mapper.CanteenMapper;
import com.spring.restaurantdishes.Mapper.CanteenWindowMapper;
import com.spring.restaurantdishes.exception.BizException;
import com.spring.restaurantdishes.model.DTO.AddNewCanteenDTO;
import com.spring.restaurantdishes.model.DataBase.Canteen;
import com.spring.restaurantdishes.model.DataBase.CanteenWindow;
import com.spring.restaurantdishes.model.Result;
import com.spring.restaurantdishes.model.enums.CanteenStatus;
import com.spring.restaurantdishes.model.vo.CanteensVo;
import com.spring.restaurantdishes.model.vo.WindowsVo;
import com.spring.restaurantdishes.service.CanteenAndWindowsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;

@Service
public class CanteenAndWindowsServiceImpl implements CanteenAndWindowsService {
    @Autowired
    private CanteenMapper canteenMapper;
    @Autowired
    private CanteenWindowMapper canteenWindowMapper;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Override
    public Result<List<CanteensVo>> getCanteens() {
        QueryWrapper queryWrapper = QueryWrapper.create().where(Canteen::getStatus)
                .eq(CanteenStatus.ENABLE);
        return Result.success(canteenMapper.selectListByQueryAs(queryWrapper, CanteensVo.class));
    }

    @Override
    public Result<List<WindowsVo>> getWindows(Long canteenId) {
        Canteen canteen = canteenMapper.selectOneById(canteenId);
        if (canteen == null) {
            throw new BizException("食堂不存在", 404);
        }
        QueryWrapper queryWrapper = QueryWrapper.create().where(CanteenWindow::getStatus).eq(CanteenStatus.ENABLE);
        List<WindowsVo> windowsVos = canteenWindowMapper.selectListByQueryAs(queryWrapper, WindowsVo.class);
        return Result.success(windowsVos);

    }

    @Override
    public Result<Map<String, Long>> addNewCanteen(AddNewCanteenDTO newCanteen) {
        TransactionTemplate transactionTemplate = new TransactionTemplate(transactionManager);
        return transactionTemplate.execute(status -> {
           String  canteenName = newCanteen.getName();
           Canteen isDuplicated = canteenMapper.selectOneByQuery(QueryWrapper.create().where(Canteen::getName).eq(canteenName));
           if (isDuplicated != null){
               throw new BizException("同名冲突",409);
           }
           Canteen canteen = new Canteen();
           canteen.setName(newCanteen.getName());
           canteen.setLocation(newCanteen.getLocation());
           canteen.setStatus("ENABLE");
           canteenMapper.insert(canteen);
           return Result.success(Map.of("canteenId", canteen.getId()));
        });
    }
}
