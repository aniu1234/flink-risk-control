package com.qinyadan.risk.control.identity.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface MfaFactorMapper extends BaseMapper<MfaFactorEntity> {
    @Update("""
            UPDATE mfa_factor
               SET factor_status = 'DISABLED', is_primary = 0, revoked_at = #{now},
                   revoked_by = #{userId}, revocation_reason = 'ACCOUNT_RECOVERY',
                   row_status = 'ARCHIVED', updated_at = #{now}, updated_by = #{userId},
                   request_id = #{requestId}, trace_id = #{traceId}, row_version = row_version + 1
             WHERE user_id = #{userId}
               AND row_status = 'ACTIVE'
            """)
    int archiveForRecovery(@Param("userId") String userId,
                           @Param("now") LocalDateTime now,
                           @Param("requestId") String requestId,
                           @Param("traceId") String traceId);
}
