package com.cadence.app.workspace;

import tools.jackson.databind.JsonNode;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Shared server-side guard for plan-gated Routine Lab schedule overrides.
 * Existing overrides are grandfathered when unchanged. Any new or modified
 * override must use a mode included in the account's current entitlements.
 */
public final class RoutineLabEntitlementGuard {
    private RoutineLabEntitlementGuard() {}

    public static boolean hasDisallowedChanges(
            JsonNode oldData, JsonNode newData, boolean routineLabEnabled, Set<String> allowedModes) {
        if (newData == null || !newData.isArray()) return false;

        Map<String, JsonNode> previousOverridesById = new HashMap<>();
        if (oldData != null && oldData.isArray()) {
            for (JsonNode item : oldData) {
                if (item.hasNonNull("id")) {
                    previousOverridesById.put(item.path("id").asText(), item.path("scheduleOverrides"));
                }
            }
        }

        for (JsonNode item : newData) {
            JsonNode previousOverrides = item.hasNonNull("id")
                    ? previousOverridesById.get(item.path("id").asText()) : null;
            JsonNode requestedOverrides = item.path("scheduleOverrides");
            if (requestedOverrides.isMissingNode() || requestedOverrides.isNull() || !requestedOverrides.isObject()) continue;

            var dates = requestedOverrides.propertyNames().iterator();
            while (dates.hasNext()) {
                String date = dates.next();
                JsonNode requestedOverride = requestedOverrides.path(date);
                JsonNode previousOverride = previousOverrides == null ? null : previousOverrides.path(date);
                if (requestedOverride.equals(previousOverride)) continue;

                String mode = requestedOverride.path("mode").asText("");
                if (!routineLabEnabled || mode.isBlank() || !allowedModes.contains(mode)) return true;
            }
        }
        return false;
    }
}
