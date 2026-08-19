package com.qinyadan.risk.control.platform.infrastructure;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface PlatformPermissionMapper {
    @Select("""
            SELECT permission.effect
            FROM platform_user_role user_role
            JOIN platform_role role_def
              ON role_def.platform_role_id = user_role.platform_role_id
             AND role_def.status = 'ACTIVE'
             AND role_def.row_status = 'ACTIVE'
            JOIN platform_role_permission role_permission
              ON role_permission.platform_role_id = role_def.platform_role_id
             AND role_permission.row_status = 'ACTIVE'
             AND (role_permission.expired_at IS NULL OR role_permission.expired_at > UTC_TIMESTAMP(6))
            JOIN platform_permission permission
              ON permission.platform_permission_id = role_permission.platform_permission_id
             AND permission.row_status = 'ACTIVE'
            WHERE user_role.user_id = #{userId}
              AND user_role.status = 'ACTIVE'
              AND user_role.row_status = 'ACTIVE'
              AND (user_role.effective_from IS NULL OR user_role.effective_from <= UTC_TIMESTAMP(6))
              AND (user_role.effective_to IS NULL OR user_role.effective_to > UTC_TIMESTAMP(6))
              AND permission.permission_code = #{permissionCode}
            """)
    List<String> findEffects(@Param("userId") String userId,
                             @Param("permissionCode") String permissionCode);
}
