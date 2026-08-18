package com.qinyadan.risk.control.identity.application;

import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

@Component
public class ServerMenuCatalog {
    private static final List<MenuDefinition> MENUS = List.of(
            new MenuDefinition("strategy", "/console/strategies", "策略中心",
                    "shield-check", 100, "strategy.rule_set.read"),
            new MenuDefinition("release", "/console/releases", "发布中心",
                    "cloud-upload", 200, "release.read")
    );

    public List<MenuDefinition> visibleMenus(PermissionAuthorizer.EffectivePermissions permissions) {
        return MENUS.stream()
                .filter(menu -> permissions.isAllowed(menu.requiredPermission()))
                .sorted(Comparator.comparingInt(MenuDefinition::order))
                .toList();
    }

    public record MenuDefinition(String key, String path, String label, String icon,
                                 int order, String requiredPermission) {
    }
}
