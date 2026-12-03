package com.cadence.app.workspace;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class WorkspaceImportEntitlementGuardTest {
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void allowsImportingUnchangedModulesOnFreePlan() throws Exception {
        var modules = mapper.readTree("{\"enabled\":[\"projects\"],\"projects\":[]}");
        assertFalse(WorkspaceImportEntitlementGuard.hasDisallowedChanges(false, modules, modules.deepCopy()));
    }

    @Test
    void blocksChangingModulesOnFreePlanButAllowsPaidPlan() throws Exception {
        var existing = mapper.readTree("{\"enabled\":[],\"projects\":[]}");
        var changed = mapper.readTree("{\"enabled\":[\"projects\"],\"projects\":[{\"title\":\"New project\"}]}");
        assertTrue(WorkspaceImportEntitlementGuard.hasDisallowedChanges(false, existing, changed));
        assertFalse(WorkspaceImportEntitlementGuard.hasDisallowedChanges(true, existing, changed));
    }
}
