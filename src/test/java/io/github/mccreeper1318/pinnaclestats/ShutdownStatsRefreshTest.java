package io.github.mccreeper1318.pinnaclestats;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class ShutdownStatsRefreshTest {
    @Test
    void orderlyStopSavesBeforeReadingAndExporting() {
        List<String> operations = new ArrayList<>();

        ShutdownStatsRefresh.run(true, () -> true, () -> true, () -> true,
                () -> operations.add("save"),
                () -> operations.add("refresh"),
                () -> operations.add("export"),
                message -> fail(message));

        assertEquals(List.of("save", "refresh", "export"), operations);
    }

    @Test
    void disabledRefreshDoesNotInspectServerStateOrSave() {
        ShutdownStatsRefresh.run(false,
                () -> fail("Must not inspect stopping state"),
                () -> fail("Must not inspect thread"),
                () -> fail("Must not inspect players"),
                () -> fail("Must not save"),
                () -> fail("Must not refresh"),
                () -> fail("Must not export"),
                message -> fail(message));
    }

    @Test
    void normalPluginDisableRefreshesWithoutForcingSave() {
        List<String> operations = new ArrayList<>();

        ShutdownStatsRefresh.run(true, () -> false,
                () -> fail("Must not inspect thread"),
                () -> fail("Must not inspect players"),
                () -> fail("Must not save"),
                () -> operations.add("refresh"),
                () -> operations.add("export"),
                message -> fail(message));

        assertEquals(List.of("refresh", "export"), operations);
    }

    @Test
    void noOnlinePlayersAndNoConfiguredExportOnlyRefreshes() {
        List<String> operations = new ArrayList<>();

        ShutdownStatsRefresh.run(true, () -> true, () -> true, () -> false,
                () -> fail("Must not force a save with no online players"),
                () -> operations.add("refresh"), null,
                message -> fail(message));

        assertEquals(List.of("refresh"), operations);
    }

    @Test
    void emergencyStopOffPrimaryThreadLeavesPreviousExportUntouched() {
        List<String> warnings = new ArrayList<>();

        ShutdownStatsRefresh.run(true, () -> true, () -> false,
                () -> fail("Must not inspect online players off primary thread"),
                () -> fail("Must not save off primary thread"),
                () -> fail("Must not refresh stale data"),
                () -> fail("Must not export stale data"), warnings::add);

        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("primary thread"));
    }

    @Test
    void failedSaveDoesNotRefreshOrReplaceLastExport() {
        List<String> warnings = new ArrayList<>();

        ShutdownStatsRefresh.run(true, () -> true, () -> true, () -> true,
                () -> { throw new IllegalStateException("save failed"); },
                () -> fail("Must not refresh stale data"),
                () -> fail("Must not export stale data"), warnings::add);

        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("save failed"));
    }

    @Test
    void failedRefreshDoesNotExportAndLogsWarning() {
        List<String> warnings = new ArrayList<>();
        List<String> operations = new ArrayList<>();

        ShutdownStatsRefresh.run(true, () -> true, () -> true, () -> true,
                () -> operations.add("save"),
                () -> { throw new IllegalStateException("refresh failed"); },
                () -> fail("Must not export after failed refresh"), warnings::add);

        assertEquals(List.of("save"), operations);
        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("refresh failed"));
    }
}
