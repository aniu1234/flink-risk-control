package com.qinyadan.risk.control.identity.application;

import com.qinyadan.risk.control.identity.api.CurrentAccessView;
import com.qinyadan.risk.platform.context.TenantContext;
import java.util.Comparator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CurrentAccessApplicationService {
    private final PermissionAuthorizer permissionAuthorizer;
    private final ServerMenuCatalog serverMenuCatalog;

    @Transactional(readOnly = true)
    public CurrentAccessView get(TenantContext context) {
        PermissionAuthorizer.EffectivePermissions permissions =
                permissionAuthorizer.resolve(context);
        return new CurrentAccessView(
                context.getSubjectId(),
                context.scopeKey(),
                permissions.allowed().stream().sorted().toList(),
                permissions.denied().stream().sorted().toList(),
                serverMenuCatalog.visibleMenus(permissions).stream()
                        .map(
                                menu ->
                                        new CurrentAccessView.MenuItem(
                                                menu.key(),
                                                menu.path(),
                                                menu.label(),
                                                menu.icon(),
                                                menu.order(),
                                                menu.requiredPermission()))
                        .sorted(Comparator.comparingInt(CurrentAccessView.MenuItem::order))
                        .toList());
    }
}
