package com.cadence.app;

import static org.junit.jupiter.api.Assertions.*;

import com.cadence.app.workspace.WorkspaceService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/** Runs against the PostgreSQL service in CI; validates real Flyway/JPA startup and account isolation. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class DatabaseWorkspaceIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired WorkspaceService workspace;
    @Autowired ObjectMapper mapper;

    @Test
    @Transactional
    void flywayCreatesExpectedSchemaAndWorkspaceIsAccountIsolated() throws Exception {
        Integer migrations = jdbc.queryForObject(
            "select count(*) from flyway_schema_history where success = true", Integer.class);
        assertNotNull(migrations);
        assertTrue(migrations >= 7, "Expected all seven ordered base migrations to run");

        UUID firstUser = UUID.randomUUID();
        UUID secondUser = UUID.randomUUID();
        insertUser(firstUser, "first-" + firstUser + "@example.test");
        insertUser(secondUser, "second-" + secondUser + "@example.test");

        var firstData = mapper.readTree("[{\"id\":\"r1\",\"title\":\"First user's routine\",\"done\":false}]");
        var secondData = mapper.readTree("[{\"id\":\"r2\",\"title\":\"Second user's routine\",\"done\":true}]");
        workspace.write(firstUser, "routines", firstData);
        workspace.write(secondUser, "routines", secondData);

        assertEquals("First user's routine", workspace.read(firstUser, "routines").get(0).path("title").asText());
        assertEquals("Second user's routine", workspace.read(secondUser, "routines").get(0).path("title").asText());
        assertNotEquals(workspace.read(firstUser, "routines").get(0).path("id").asText(),
                        workspace.read(secondUser, "routines").get(0).path("id").asText());
    }

    @Test
    @Transactional
    void importRejectsFilesWithoutSupportedWorkspaceSections() throws Exception {
        UUID user = UUID.randomUUID();
        insertUser(user, "import-" + user + "@example.test");
        var unsupported = mapper.readTree("{\"format\":\"cadence-account-export\",\"workspaces\":[]}");

        var error = assertThrows(IllegalArgumentException.class, () -> workspace.importSections(user, unsupported));
        assertEquals("No supported workspace sections were found.", error.getMessage());
    }

    private void insertUser(UUID id, String email) {
        jdbc.update("insert into app_user(id,email,email_normalized,display_name,password_hash,email_verified_at) values (?,?,?,?,?,now())",
            id, email, email, "Integration Test", "not-a-login-password");
    }
}
