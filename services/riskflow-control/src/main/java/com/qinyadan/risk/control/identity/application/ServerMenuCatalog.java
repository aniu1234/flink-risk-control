package com.qinyadan.risk.control.identity.application;

import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ServerMenuCatalog {
    private static final List<MenuDefinition> MENUS =
            List.of(
                    new MenuDefinition(
                            "overview",
                            "/console/overview",
                            "控制台总览",
                            "dashboard",
                            0,
                            "strategy.rule_set.read"),
                    new MenuDefinition(
                            "tenant-apps",
                            "/console/tenant-apps",
                            "租户与应用",
                            "tenant",
                            10,
                            "strategy.rule_set.read"),
                    new MenuDefinition(
                            "identity-rbac",
                            "/console/identity-rbac",
                            "成员与 RBAC",
                            "team",
                            20,
                            "strategy.rule_set.read"),
                    new MenuDefinition(
                            "credentials",
                            "/console/credentials",
                            "凭证管理",
                            "key",
                            30,
                            "strategy.rule_set.read"),
                    new MenuDefinition(
                            "strategy",
                            "/console/strategies",
                            "策略中心",
                            "shield-check",
                            100,
                            "strategy.rule_set.read"),
                    new MenuDefinition(
                            "release",
                            "/console/releases",
                            "发布中心",
                            "cloud-upload",
                            110,
                            "release.read"),
                    new MenuDefinition(
                            "risk-ops",
                            "/console/risk-operations",
                            "风险运营",
                            "radar",
                            120,
                            "strategy.rule_set.read"),
                    new MenuDefinition(
                            "analytics",
                            "/console/analytics",
                            "数据分析",
                            "analytics",
                            130,
                            "strategy.rule_set.read"),
                    new MenuDefinition(
                            "usage-billing",
                            "/console/usage-billing",
                            "用量与账单",
                            "billing",
                            200,
                            "billing.subscription.read"),
                    new MenuDefinition(
                            "developer",
                            "/console/developer",
                            "开发者中心",
                            "api",
                            210,
                            "strategy.rule_set.read"),
                    new MenuDefinition(
                            "support",
                            "/console/support",
                            "通知与工单",
                            "notification",
                            220,
                            "release.read"),
                    new MenuDefinition(
                            "platform-ops",
                            "/console/platform-operations",
                            "平台运营后台",
                            "platform",
                            300,
                            "release.read"));

    public List<MenuDefinition> visibleMenus(
            PermissionAuthorizer.EffectivePermissions permissions) {
        return MENUS.stream()
                .filter(menu -> permissions.isAllowed(menu.requiredPermission()))
                .sorted(Comparator.comparingInt(MenuDefinition::order))
                .toList();
    }

    public record MenuDefinition(
            String key,
            String path,
            String label,
            String icon,
            int order,
            String requiredPermission) {}
}
