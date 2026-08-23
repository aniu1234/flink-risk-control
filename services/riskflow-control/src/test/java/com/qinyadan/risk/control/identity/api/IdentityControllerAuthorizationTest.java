package com.qinyadan.risk.control.identity.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IdentityControllerAuthorizationTest {
    @Test
    void memberAndRbacEndpointsDeclareExplicitPermissions() throws Exception {
        Map<String, String> expected =
                Map.ofEntries(
                        Map.entry("TenantMemberController#create", "identity.member.write"),
                        Map.entry("TenantMemberController#get", "identity.member.read"),
                        Map.entry("TenantMemberController#activate", "identity.member.activate"),
                        Map.entry("RbacController#createRole", "identity.role.write"),
                        Map.entry("RbacController#createPermission", "identity.permission.write"),
                        Map.entry("RbacController#getRole", "identity.role.read"),
                        Map.entry("RbacController#bindPermission", "identity.role.write"),
                        Map.entry("RbacController#bindMemberRole", "identity.role.assign"));

        for (Class<?> controller :
                new Class<?>[] {TenantMemberController.class, RbacController.class}) {
            for (Method method : controller.getDeclaredMethods()) {
                String key = controller.getSimpleName() + "#" + method.getName();
                if (!expected.containsKey(key)) continue;
                RequirePermission annotation = method.getAnnotation(RequirePermission.class);
                assertNotNull(annotation, key + " must declare a permission");
                assertEquals(expected.get(key), annotation.value(), key);
            }
        }
        assertTrue(expected.keySet().stream().allMatch(this::methodExists));
    }

    private boolean methodExists(String key) {
        String[] parts = key.split("#");
        Class<?> type =
                "TenantMemberController".equals(parts[0])
                        ? TenantMemberController.class
                        : RbacController.class;
        return java.util.Arrays.stream(type.getDeclaredMethods())
                .anyMatch(method -> method.getName().equals(parts[1]));
    }
}
