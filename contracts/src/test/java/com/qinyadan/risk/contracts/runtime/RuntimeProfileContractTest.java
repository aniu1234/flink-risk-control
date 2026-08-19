package com.qinyadan.risk.contracts.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qinyadan.risk.contracts.decision.RiskLevel;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuntimeProfileContractTest {

    @Test
    void keepsAnImmutableCopyOfRules() {
        List<RuleDefinition> rules = new ArrayList<>();
        rules.add(validRule());

        RuntimeProfile profile = validProfile(rules);
        rules.clear();

        assertEquals(1, profile.rules().size());
        assertThrows(UnsupportedOperationException.class, () -> profile.rules().clear());
    }

    @Test
    void normalizesNullRulesToAnEmptyList() {
        RuntimeProfile profile = validProfile(null);

        assertTrue(profile.rules().isEmpty());
        profile.validate();
    }

    @Test
    void validatesRequiredScopeAndRuleFields() {
        RuntimeProfile missingTenant =
                new RuntimeProfile(
                        "profile-1",
                        " ",
                        "workspace-1",
                        "app-1",
                        "PROD",
                        "release-1",
                        "1.0.0",
                        "ACTIVE",
                        1L,
                        List.of(validRule()));
        RuntimeProfile invalidRule =
                validProfile(
                        List.of(
                                new RuleDefinition(
                                        "rule-1",
                                        "Broken",
                                        " ",
                                        RiskLevel.HIGH,
                                        "BLOCK",
                                        100,
                                        true)));

        assertThrows(IllegalArgumentException.class, missingTenant::validate);
        assertThrows(IllegalArgumentException.class, invalidRule::validate);
    }

    @Test
    void exposesRecordComponentsAndRuntimeState() {
        RuntimeProfile profile = validProfile(List.of(validRule()));

        assertEquals("profile-1", profile.profileId());
        assertEquals("rule-1", profile.rules().get(0).ruleId());
        assertTrue(profile.isActive());
    }

    private static RuntimeProfile validProfile(List<RuleDefinition> rules) {
        return new RuntimeProfile(
                "profile-1",
                "tenant-1",
                "workspace-1",
                "app-1",
                "PROD",
                "release-1",
                "1.0.0",
                "ACTIVE",
                1L,
                rules);
    }

    private static RuleDefinition validRule() {
        return new RuleDefinition(
                "rule-1", "High risk", "amount > 1000", RiskLevel.HIGH, "BLOCK", 100, true);
    }
}
