package com.qinyadan.risk.control.identity.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface AccountRecoveryCodeMapper extends BaseMapper<AccountRecoveryCodeEntity> {
    @Update(
            """
            UPDATE account_recovery_code
               SET consumed_at = #{now}, row_status = 'ARCHIVED', updated_at = #{now},
                   updated_by = #{userId}, request_id = #{requestId}, trace_id = #{traceId},
                   row_version = row_version + 1
             WHERE user_id = #{userId}
               AND code_hash = #{codeHash}
               AND consumed_at IS NULL
               AND expires_at > #{now}
               AND row_status = 'ACTIVE'
            """)
    int consume(
            @Param("userId") String userId,
            @Param("codeHash") String codeHash,
            @Param("now") LocalDateTime now,
            @Param("requestId") String requestId,
            @Param("traceId") String traceId);

    @Update(
            """
            UPDATE account_recovery_code
               SET row_status = 'ARCHIVED', updated_at = #{now}, updated_by = #{userId},
                   row_version = row_version + 1
             WHERE user_id = #{userId}
               AND row_status = 'ACTIVE'
            """)
    int archiveActiveForUser(@Param("userId") String userId, @Param("now") LocalDateTime now);
}
