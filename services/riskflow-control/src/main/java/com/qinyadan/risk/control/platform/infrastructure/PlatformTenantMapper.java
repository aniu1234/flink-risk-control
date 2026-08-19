package com.qinyadan.risk.control.platform.infrastructure;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PlatformTenantMapper {
    String TENANT_COLUMNS =
            """
            t.tenant_id AS tenantId, t.tenant_code AS tenantCode, t.tenant_name AS tenantName,
            t.display_name AS displayName, t.tenant_type AS tenantType, t.tenant_tier AS tenantTier,
            t.isolation_level AS isolationLevel, t.status, t.industry, t.region, t.timezone,
            t.contact_name AS contactName, t.contact_email AS contactEmail, t.contact_phone AS contactPhone,
            (SELECT COUNT(*) FROM workspace w WHERE w.tenant_id = t.tenant_id AND w.row_status = 'ACTIVE') AS workspaceCount,
            (SELECT COUNT(*) FROM application a WHERE a.tenant_id = t.tenant_id AND a.row_status = 'ACTIVE') AS applicationCount,
            (SELECT COUNT(*) FROM environment e WHERE e.tenant_id = t.tenant_id AND e.row_status = 'ACTIVE') AS environmentCount,
            (SELECT COUNT(*) FROM tenant_member m WHERE m.tenant_id = t.tenant_id AND m.row_status = 'ACTIVE') AS memberCount,
            t.trial_end_at AS trialEndAt, t.activated_at AS activatedAt,
            t.created_at AS createdAt, t.updated_at AS updatedAt
            """;

    @Select(
            """
            <script>
            SELECT """
                    + TENANT_COLUMNS
                    + """
            FROM tenant t
            WHERE t.row_status = 'ACTIVE'
            <if test="keyword != null">
              AND (LOWER(t.tenant_code) LIKE CONCAT('%', LOWER(#{keyword}), '%')
                OR LOWER(t.tenant_name) LIKE CONCAT('%', LOWER(#{keyword}), '%')
                OR LOWER(t.display_name) LIKE CONCAT('%', LOWER(#{keyword}), '%'))
            </if>
            <if test="status != null">AND t.status = #{status}</if>
            ORDER BY t.created_at DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    List<PlatformTenantRecord> selectPage(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("offset") int offset,
            @Param("limit") int limit);

    @Select(
            """
            <script>
            SELECT COUNT(*) FROM tenant t
            WHERE t.row_status = 'ACTIVE'
            <if test="keyword != null">
              AND (LOWER(t.tenant_code) LIKE CONCAT('%', LOWER(#{keyword}), '%')
                OR LOWER(t.tenant_name) LIKE CONCAT('%', LOWER(#{keyword}), '%')
                OR LOWER(t.display_name) LIKE CONCAT('%', LOWER(#{keyword}), '%'))
            </if>
            <if test="status != null">AND t.status = #{status}</if>
            </script>
            """)
    long count(@Param("keyword") String keyword, @Param("status") String status);

    @Select(
            """
            SELECT """
                    + TENANT_COLUMNS
                    + """
            FROM tenant t
            WHERE t.tenant_id = #{tenantId} AND t.row_status = 'ACTIVE'
            LIMIT 1
            """)
    PlatformTenantRecord selectDetail(@Param("tenantId") String tenantId);

    @Select(
            """
            SELECT status, COUNT(*) AS total
            FROM tenant
            WHERE row_status = 'ACTIVE'
            GROUP BY status
            """)
    List<PlatformTenantStatusCount> countByStatus();
}
