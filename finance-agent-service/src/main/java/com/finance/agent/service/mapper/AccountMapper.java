package com.finance.agent.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.finance.agent.service.entity.Account;
import org.apache.ibatis.annotations.Mapper;

/**
 * 科目Mapper
 */
@Mapper
public interface AccountMapper extends BaseMapper<Account> {
    
}
