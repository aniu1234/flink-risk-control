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
}
