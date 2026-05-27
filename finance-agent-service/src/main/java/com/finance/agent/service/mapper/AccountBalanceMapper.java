package com.finance.agent.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.finance.agent.service.entity.AccountBalance;
import org.apache.ibatis.annotations.Mapper;

/**
 * 科目余额Mapper
 */
@Mapper
public interface AccountBalanceMapper extends BaseMapper<AccountBalance> {
    
}
