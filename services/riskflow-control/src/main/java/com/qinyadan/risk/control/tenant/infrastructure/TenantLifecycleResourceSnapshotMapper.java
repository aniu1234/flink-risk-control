package com.qinyadan.risk.control.tenant.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface TenantLifecycleResourceSnapshotMapper
        extends BaseMapper<TenantLifecycleResourceSnapshotEntity> {}
