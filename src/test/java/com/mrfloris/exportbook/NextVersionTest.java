package com.mrfloris.exportbook;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NextVersionTest {
    private static final DraftVersion VERSION = new DraftVersion(UUID.randomUUID(), 1L, "a".repeat(64));
    private static final Logger LOG = Logger.getAnonymousLogger();

    @TempDir
    Path root;

    @ParameterizedTest
    @ValueSource(strings = {"stage [title]", "list [page]", "admin approve <file>", "admin publish <file> [mode]"})
    void helpNeverInsertsSyntaxAsBookTitleOrArgument(String syntax) {
        Component command = Messages.command("/bookexport " + syntax, "example");
        String payload = clickText(command);
        assertEquals(ClickEvent.Action.SUGGEST_COMMAND, command.clickEvent().action());
        assertFalse(payload.contains("["));
        assertFalse(payload.contains("<"));
        assertTrue(((TextComponent) command).content().endsWith(syntax));
    }

    @Test
    void receiptCopiesActualSuffixedFilenameAndOpensOnlyPersonalReadOnlyList() {
        ExportResult staged = new ExportResult(root.resolve("rules_1.txt"), FileScope.STAGED, 2, 20, 33,
                VERSION.draftId(), VERSION.sha256());
        Component receipt = Messages.stagedReceipt(staged, WorkflowPolicy.DEFAULT);
        assertEquals(List.of("rules_1.txt", VERSION.draftId().toString()),
                actions(receipt, ClickEvent.Action.COPY_TO_CLIPBOARD));
        assertEquals(List.of("/bookexport mine"), actions(receipt, ClickEvent.Action.RUN_COMMAND));
    }

    @Test
    void approvalSelectionNormalizesCaseAndExtensionButKeepsActorAndExplicitToken() {
        ReviewSelections selections = new ReviewSelections();
        selections.remember("A", "Rules.TXT", VERSION);
        assertEquals(VERSION, selections.expected("A", "rules", null));
        assertNull(selections.expected("B", "rules", null));
        DraftVersion stale = new DraftVersion(VERSION.draftId(), 2, "b".repeat(64));
        assertEquals(stale, selections.expected("A", "rules", stale));
        selections.forget("A", "RULES");
        assertNull(selections.expected("A", "rules", null));
    }

    @Test
    void confirmationKeepsSpacesAndModeWithCanonicalVersionToken() {
        String command = DraftAction.suggest("admin publish", "my rules.txt", VERSION) + " fail";
        DraftAction action = DraftAction.parse(command.substring("/bookexport ".length()).split(" "), 2);
        assertEquals(VERSION, action.expected());
        assertEquals(new PublishCommandRequest("my rules.txt", PublishCollisionMode.FAIL),
                PublishCommandRequest.parse(action.arguments(), 2));
        assertThrows(IllegalArgumentException.class, () -> DraftAction.parse("revise --at x bad".split(" "), 1));
        assertThrows(IllegalArgumentException.class, () -> DraftAction.parse("revise --at x".split(" "), 1));
    }

    @Test
    void strictRowsAndRestoreRowsOfferOnlySafeActions() {
        Component row = Messages.stagedFileEntry("example.txt", DraftListStatus.UNREVIEWED, true, true, true,
                VERSION, true);
        assertFalse(actions(row, ClickEvent.Action.SUGGEST_COMMAND).stream().anyMatch(a -> a.contains("publish")));
        assertEquals(List.of("/bookexport admin review example.txt"), actions(row, ClickEvent.Action.RUN_COMMAND));
        Component restored = Messages.stagedFileEntry("example.txt", DraftListStatus.RESTORE_APPROVED,
                false, false, true, VERSION, true);
        assertEquals(List.of(DraftAction.suggest("admin publish", "example.txt", VERSION) + " replace"),
                actions(restored, ClickEvent.Action.SUGGEST_COMMAND));
        assertTrue(actions(restored, ClickEvent.Action.RUN_COMMAND).isEmpty());
    }

    @Test
    void validationDoesNotCreateDirectoriesOrActivateTheCandidate() throws Exception {
        Path config = Files.writeString(root.resolve("config.yml"),
                "config-version: 3\nexported-books-directory: live\n");
        ExportSettings original = WorkflowRuntime.loadSettings(root, LOG, false);
        Files.writeString(config, "config-version: 3\nlanguage: nl\nstrict-approval: true\nstrict-commands: true\n"
                + "messages:\n  copy: Kopieer\nexported-books-directory: new/texts\n");
        ExportSettings candidate = WorkflowRuntime.validate(root, LOG);
        assertFalse(Files.exists(root.resolve("new")));
        assertFalse(original.strictApproval());
        assertTrue(candidate.strictApproval());
        assertTrue(candidate.policy().strictCommands());
        assertEquals("Kopieer", candidate.policy().text("copy"));
        assertEquals("Mijn concepten", candidate.policy().text("mine"));
        assertEquals("My drafts", original.policy().text("mine"));
        Files.writeString(config, "config-version: 3\nexported-books-directory: staging/nested\n");
        assertThrows(IllegalArgumentException.class, () -> WorkflowRuntime.validate(root, LOG));
        assertFalse(Files.exists(root.resolve("staging/nested")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"strict-approval: 'true'", "strict-commands: 1", "max-export-bytes: -1",
            "cooldown-seconds: later", "max-files: 0.1", "max-storage-bytes: -1", "language: invalid",
            "messages: {copy: 4}", "messages: {unknown: custom}"})
    void invalidPolicyIsRejectedWithoutWriting(String option) throws Exception {
        Files.writeString(root.resolve("config.yml"), "config-version: 3\n" + option + "\n");
        assertThrows(IllegalArgumentException.class, () -> WorkflowRuntime.validate(root, LOG));
        assertFalse(Files.exists(root.resolve("staging")));
    }

    @Test
    void quotasApplyToPublicationBeforeImplicitApproval() throws Exception {
        Path config = Files.writeString(root.resolve("config.yml"),
                "config-version: 3\nexported-books-directory: live\nmax-files: 1\n");
        BookExporter exporter = WorkflowRuntime.load(root, LOG, false).exporter();
        Path draft = Files.writeString(root.resolve("staging/rules.txt"), "text");
        assertThrows(BookExportException.class, () -> exporter.publicationPreview("rules", PublishCollisionMode.FAIL));
        assertThrows(BookExportException.class, () -> exporter.publish("rules", PublishCollisionMode.FAIL,
                PublicationPreflightTest.STAFF));
        assertFalse(Files.exists(DraftManifestStore.sidecarPath(draft)));
        Files.writeString(config, "config-version: 3\nexported-books-directory: live\nmax-storage-bytes: 7\n");
        BookExporter limited = WorkflowRuntime.load(root, LOG, false).exporter();
        assertThrows(BookExportException.class, () -> limited.publicationPreview("rules", PublishCollisionMode.FAIL));
        assertFalse(Files.exists(root.resolve("live/rules.txt")));
    }

    @Test
    void packagedPermissionsKeepStagingStandaloneAndReplacementIndependent() throws Exception {
        YamlConfiguration descriptor = new YamlConfiguration();
        // Preserve the dots in literal permission names.
        descriptor.options().pathSeparator('/');
        try (var input = NextVersionTest.class.getResourceAsStream("/plugin.yml")) {
            assertNotNull(input);
            descriptor.loadFromString(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
        assertEquals(false, descriptor.get("permissions/bookexport.stage/default"));
        assertFalse(descriptor.contains("permissions/bookexport.stage/children"));
        assertEquals(false, descriptor.get("permissions/bookexport.admin.replace/default"));
        assertTrue(descriptor.getBoolean("permissions/bookexport.admin/children/bookexport.admin.publish"));
        assertTrue(descriptor.getBoolean("permissions/bookexport.admin/children/bookexport.export"));
        for (String parent : List.of("bookexport.admin", "bookexport.stage", "bookexport.export",
                "exportbook.command", "exportbook.export")) {
            assertFalse(descriptor.contains("permissions/" + parent + "/children/bookexport.admin.replace"));
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6, 7})
    void allStagedRowPermissionCombinationsKeepDecisionsSeparate(int permissions) {
        boolean review = (permissions & 1) != 0;
        boolean approve = (permissions & 2) != 0;
        boolean publish = (permissions & 4) != 0;
        Component row = Messages.stagedFileEntry("guide.txt", DraftListStatus.UNREVIEWED, review, approve,
                publish, VERSION, false);
        assertEquals(review ? List.of("/bookexport admin review guide.txt") : List.of(),
                actions(row, ClickEvent.Action.RUN_COMMAND));
        List<String> actions = actions(row, ClickEvent.Action.SUGGEST_COMMAND);
        assertEquals(approve, actions.contains(DraftAction.suggest("admin approve", "guide.txt", VERSION)));
        assertEquals(approve, actions.contains(DraftAction.suggest("admin changes", "guide.txt", VERSION)));
        assertEquals(publish, actions.contains(DraftAction.suggest("admin publish", "guide.txt", VERSION) + " fail"));
        assertEquals((approve ? 2 : 0) + (publish ? 1 : 0), actions.size());
    }

    @Test
    void authorRoutesAreReservedAndLegacyTitlesStillHaveTheirFallback() {
        assertEquals(BookExportCommand.RootRoute.PREVIEW, BookExportCommand.rootRoute("PREVIEW"));
        assertEquals(BookExportCommand.RootRoute.MINE, BookExportCommand.rootRoute("mine"));
        assertEquals(BookExportCommand.RootRoute.REVISE, BookExportCommand.rootRoute("revise"));
        assertEquals(BookExportCommand.RootRoute.LEGACY_TITLE, BookExportCommand.rootRoute("my-title"));
    }

    private static List<String> actions(Component component, ClickEvent.Action<?> type) {
        List<String> found = new ArrayList<>();
        if (component.clickEvent() != null && component.clickEvent().action() == type) {
            found.add(clickText(component));
        }
        component.children().forEach(child -> found.addAll(actions(child, type)));
        return found;
    }

    private static String clickText(Component component) {
        return ((ClickEvent.Payload.Text) component.clickEvent().payload()).value();
    }
}
