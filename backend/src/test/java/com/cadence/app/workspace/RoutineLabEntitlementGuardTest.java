package com.cadence.app.workspace;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RoutineLabEntitlementGuardTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    private JsonNode json(String value) throws Exception {
        return mapper.readTree(value);
    }

    @Test
    void blocksIdlessScheduleOverrideForPlanWithoutRoutineLab() throws Exception {
        JsonNode requested = json("""
                [{"title":"New routine","scheduleOverrides":{"2026-12-03":{"mode":"focus"}}}]
                """);
        assertTrue(RoutineLabEntitlementGuard.hasDisallowedChanges(json("[]"), requested, false, Set.of()));
    }

    @Test
    void blocksNewOverrideOnExistingRoutineForPlanWithoutRoutineLab() throws Exception {
        JsonNode oldData = json("""
                [{"id":"r1","title":"Study"}]
                """);
        JsonNode requested = json("""
                [{"id":"r1","title":"Study","scheduleOverrides":{"2026-12-03":{"mode":"focus"}}}]
                """);
        assertTrue(RoutineLabEntitlementGuard.hasDisallowedChanges(oldData, requested, false, Set.of()));
    }

    @Test
    void allowsUnchangedLegacyOverrideAfterPlanDowngrade() throws Exception {
        JsonNode oldData = json("""
                [{"id":"r1","scheduleOverrides":{"2026-12-03":{"mode":"focus"}}}]
                """);
        JsonNode unchanged = json("""
                [{"id":"r1","scheduleOverrides":{"2026-12-03":{"mode":"focus"}}}]
                """);
        assertFalse(RoutineLabEntitlementGuard.hasDisallowedChanges(oldData, unchanged, false, Set.of()));
    }

    @Test
    void allowsPermittedModeForEntitledPlan() throws Exception {
        JsonNode requested = json("""
                [{"id":"r1","scheduleOverrides":{"2026-12-03":{"mode":"focus"}}}]
                """);
        assertFalse(RoutineLabEntitlementGuard.hasDisallowedChanges(
                json("""
                        [{"id":"r1"}]
                        """), requested, true, Set.of("focus", "balance")));
    }

    @Test
    void blocksModeNotIncludedInPlan() throws Exception {
        JsonNode requested = json("""
                [{"id":"r1","scheduleOverrides":{"2026-12-03":{"mode":"deep-work"}}}]
                """);
        assertTrue(RoutineLabEntitlementGuard.hasDisallowedChanges(
                json("""
                        [{"id":"r1"}]
                        """), requested, true, Set.of("focus", "balance")));
    }

    @Test
    void blocksBlankModeEvenWhenRoutineLabIsEnabled() throws Exception {
        JsonNode requested = json("""
                [{"scheduleOverrides":{"2026-12-03":{}}}]
                """);
        assertTrue(RoutineLabEntitlementGuard.hasDisallowedChanges(
                json("[]"), requested, true, Set.of("focus", "balance")));
    }

    @Test
    void allowsRoutineWithoutScheduleOverrides() throws Exception {
        JsonNode requested = json("""
                [{"title":"Normal routine"}]
                """);
        assertFalse(RoutineLabEntitlementGuard.hasDisallowedChanges(json("[]"), requested, false, Set.of()));
    }
}
