package com.finance.agent.service.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.finance.agent.service.entity.VoucherEntry;
import org.apache.ibatis.annotations.Mapper;

/**
 * 凭证分录Mapper
 */
@Mapper
public interface VoucherEntryMapper extends BaseMapper<VoucherEntry> {
    
}
