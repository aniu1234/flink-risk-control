package com.qinyadan.risk.control.identity.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface IdentitySessionMapper extends BaseMapper<IdentitySessionEntity> {
    @Update("""
            UPDATE identity_session
               SET last_seen_at = #{now}, updated_at = #{now}, row_version = row_version + 1
             WHERE identity_session_id = #{sessionId}
               AND is_active = 1
               AND row_status = 'ACTIVE'
               AND (last_seen_at IS NULL OR last_seen_at < #{threshold})
            """)
    int touchLastSeen(@Param("sessionId") String sessionId,
                      @Param("now") LocalDateTime now,
                      @Param("threshold") LocalDateTime threshold);

    @Update("""
            UPDATE identity_session
               SET is_active = 0, refresh_token_hash = NULL, revoked_at = #{now}, revoked_by = #{userId},
                   revocation_reason = #{reason}, updated_at = #{now}, updated_by = #{userId},
                   request_id = #{requestId}, trace_id = #{traceId}, row_version = row_version + 1
             WHERE identity_session_id = #{sessionId}
               AND user_id = #{userId}
               AND identity_session_id <> #{currentSessionId}
               AND is_active = 1
               AND row_status = 'ACTIVE'
            """)
    int revokeOwnedSession(@Param("sessionId") String sessionId,
                           @Param("currentSessionId") String currentSessionId,
                           @Param("userId") String userId,
                           @Param("reason") String reason,
                           @Param("now") LocalDateTime now,
                           @Param("requestId") String requestId,
                           @Param("traceId") String traceId);

    @Update("""
            UPDATE identity_session
               SET session_token_jti = #{newJti},
                   refresh_token_hash = #{newRefreshHash},
                   issued_at = #{issuedAt},
                   expires_at = #{expiresAt},
                   updated_at = #{updatedAt},
                   updated_by = #{updatedBy},
                   request_id = #{requestId},
                   trace_id = #{traceId},
                   row_version = row_version + 1
             WHERE identity_session_id = #{sessionId}
               AND refresh_token_hash = #{currentRefreshHash}
               AND is_active = 1
               AND row_status = 'ACTIVE'
            """)
    int rotateRefreshToken(@Param("sessionId") String sessionId,
                           @Param("currentRefreshHash") String currentRefreshHash,
                           @Param("newJti") String newJti,
                           @Param("newRefreshHash") String newRefreshHash,
                           @Param("issuedAt") LocalDateTime issuedAt,
                           @Param("expiresAt") LocalDateTime expiresAt,
                           @Param("updatedAt") LocalDateTime updatedAt,
                           @Param("updatedBy") String updatedBy,
                           @Param("requestId") String requestId,
                           @Param("traceId") String traceId);

    @Update("""
            UPDATE identity_session
               SET is_active = 0, refresh_token_hash = NULL, revoked_at = #{now}, revoked_by = #{userId},
                   revocation_reason = 'ACCOUNT_RECOVERY', updated_at = #{now}, updated_by = #{userId},
                   request_id = #{requestId}, trace_id = #{traceId}, row_version = row_version + 1
             WHERE user_id = #{userId}
               AND is_active = 1
               AND row_status = 'ACTIVE'
            """)
    int revokeAllForRecovery(@Param("userId") String userId,
                             @Param("now") LocalDateTime now,
                             @Param("requestId") String requestId,
                             @Param("traceId") String traceId);
}
