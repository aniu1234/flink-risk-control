package com.qinyadan.risk.control.identity.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PlatformUserMapper extends BaseMapper<PlatformUserEntity> {
    @Select(
            """
            SELECT * FROM platform_user
             WHERE row_status = 'ACTIVE'
               AND status IN ('ACTIVE', 'LOCKED')
               AND (LOWER(email) = LOWER(#{identifier}) OR mobile_phone = #{identifier})
             LIMIT 1
            """)
    PlatformUserEntity findRecoveryUser(@Param("identifier") String identifier);

    @Update(
            """
            UPDATE platform_user
               SET status = 'ACTIVE', lock_until = NULL, login_fail_count = 0,
                   login_fail_reset_at = NULL, updated_at = #{now}, updated_by = #{userId},
                   request_id = #{requestId}, trace_id = #{traceId}, row_version = row_version + 1
             WHERE user_id = #{userId}
               AND row_status = 'ACTIVE'
               AND status IN ('ACTIVE', 'LOCKED')
            """)
    int recoverAccount(
            @Param("userId") String userId,
            @Param("now") LocalDateTime now,
            @Param("requestId") String requestId,
            @Param("traceId") String traceId);
}
