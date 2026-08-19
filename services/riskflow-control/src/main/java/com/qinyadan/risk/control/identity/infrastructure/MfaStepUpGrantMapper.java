package com.qinyadan.risk.control.identity.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface MfaStepUpGrantMapper extends BaseMapper<MfaStepUpGrantEntity> {
    @Update(
            """
            UPDATE mfa_step_up_grant
               SET consumed_at = #{now}, updated_at = #{now}, updated_by = #{userId},
                   row_version = row_version + 1
             WHERE token_hash = #{tokenHash}
               AND tenant_id = #{tenantId}
               AND user_id = #{userId}
               AND identity_session_id = #{identitySessionId}
               AND action_code = #{actionCode}
               AND row_status = 'ACTIVE'
               AND consumed_at IS NULL
               AND expires_at > #{now}
            """)
    int consume(
            @Param("tokenHash") String tokenHash,
            @Param("tenantId") String tenantId,
            @Param("userId") String userId,
            @Param("identitySessionId") String identitySessionId,
            @Param("actionCode") String actionCode,
            @Param("now") LocalDateTime now);
}
