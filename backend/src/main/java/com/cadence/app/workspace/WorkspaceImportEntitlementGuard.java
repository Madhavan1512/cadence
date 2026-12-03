package com.cadence.app.workspace;

import java.util.Objects;
import tools.jackson.databind.JsonNode;

final class WorkspaceImportEntitlementGuard {
    private WorkspaceImportEntitlementGuard() {}

    static boolean hasDisallowedChanges(boolean fullModules, JsonNode existing, JsonNode requested) {
        return !fullModules && !Objects.equals(existing, requested);
    }
}
