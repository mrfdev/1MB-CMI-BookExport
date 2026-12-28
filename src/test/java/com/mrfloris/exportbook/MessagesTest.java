package com.mrfloris.exportbook;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MessagesTest {
    private static final DraftVersion TEST_VERSION = new DraftVersion(java.util.UUID.randomUUID(), 1, "d".repeat(64));
    @Test
    void helpCommandOnlySuggestsCommand() {
        Component message = Messages.command("/bookexport help", "show help");

        assertTextClick(
                message,
                ClickEvent.Action.SUGGEST_COMMAND,
                "/bookexport help"
        );
    }

    @Test
    void sourceLinkUsesOpenUrlAction() {
        Component source = Messages.source("https://example.com/bookexport");

        assertNull(source.clickEvent());
        assertEquals(1, source.children().size());
        assertTextClick(
                source.children().getFirst(),
                ClickEvent.Action.OPEN_URL,
                "https://example.com/bookexport"
        );
    }

    @Test
    void labeledLinkUsesExactDocumentationUrl() {
        String docsUrl = "https://docs.1moreblock.com/custom-server-plugins/bookexport/";
        Component docs = Messages.link("Documentation", docsUrl, "Open the player guide");

        assertNull(docs.clickEvent());
        assertEquals("Documentation: ", assertInstanceOf(TextComponent.class, docs).content());
        assertEquals(1, docs.children().size());
        assertTextClick(docs.children().getFirst(), ClickEvent.Action.OPEN_URL, docsUrl);
    }

    @Test
    void firstPageEnablesOnlyNext() {
        List<Component> controls = controlsForPage(1);

        assertNull(controls.get(0).clickEvent());
        assertNull(controls.get(1).clickEvent());
        assertRunCommand(controls.get(2), "/bookexport list 2");
    }

    @Test
    void middlePageEnablesBothDirections() {
        List<Component> controls = controlsForPage(2);

        assertRunCommand(controls.get(0), "/bookexport list 1");
        assertNull(controls.get(1).clickEvent());
        assertRunCommand(controls.get(2), "/bookexport list 3");
    }

    @Test
    void lastPageEnablesOnlyPrevious() {
        List<Component> controls = controlsForPage(3);

        assertRunCommand(controls.get(0), "/bookexport list 2");
        assertNull(controls.get(1).clickEvent());
        assertNull(controls.get(2).clickEvent());
    }

    @Test
    void scopedNavigationPreservesStagedScope() {
        Component navigation = Messages.listNavigation(
                ListPage.calculate(30, 2, 10),
                FileScope.STAGED
        );
        List<Component> controls = navigation.children();

        assertRunCommand(controls.get(0), "/bookexport list staged 1");
        assertRunCommand(controls.get(2), "/bookexport list staged 3");
    }

    @Test
    void navigationPreservesEveryExplicitScope() {
        for (FileScope scope : List.of(FileScope.STAGED, FileScope.ARCHIVE, FileScope.BACKUPS)) {
            Component navigation = Messages.listNavigation(
                    ListPage.calculate(30, 2, 10),
                    scope
            );

            assertRunCommand(
                    navigation.children().get(0),
                    "/bookexport list " + scope.key() + " 1"
            );
            assertRunCommand(
                    navigation.children().get(2),
                    "/bookexport list " + scope.key() + " 3"
            );
        }
    }

    @Test
    void stagedFileEntryUsesSafeReviewAndMutationActions() {
        Component entry = Messages.stagedFileEntry(
                "rules.txt",
                DraftListStatus.UNREVIEWED,
                true,
                true,
                true, TEST_VERSION, false
        );

        assertNull(entry.clickEvent());
        assertTextClick(
                entry.children().get(1),
                ClickEvent.Action.COPY_TO_CLIPBOARD,
                "rules.txt"
        );
        assertHasTextClick(
                entry,
                ClickEvent.Action.RUN_COMMAND,
                "/bookexport admin review rules.txt"
        );
        assertHasTextClick(
                entry,
                ClickEvent.Action.SUGGEST_COMMAND,
                "/bookexport admin approve --at " + TEST_VERSION.encoded() + " rules.txt"
        );
        assertHasTextClick(
                entry,
                ClickEvent.Action.SUGGEST_COMMAND,
                "/bookexport admin changes --at " + TEST_VERSION.encoded() + " rules.txt"
        );
        assertHasTextClick(
                entry,
                ClickEvent.Action.SUGGEST_COMMAND,
                "/bookexport admin publish --at " + TEST_VERSION.encoded() + " rules.txt fail"
        );
    }

    @Test
    void nonStagedFileNeverShowsPublishAction() {
        Component entry = Messages.fileEntry("rules.txt", FileScope.PUBLISHED);

        assertEquals(2, entry.children().size());
        assertTextClick(
                entry.children().get(1),
                ClickEvent.Action.COPY_TO_CLIPBOARD,
                "rules.txt"
        );
    }

    @Test
    void stagedFileEntryHidesAllActionsWithoutPermission() {
        Component entry = Messages.stagedFileEntry(
                "rules.txt",
                DraftListStatus.APPROVED,
                false,
                false,
                false, TEST_VERSION, false
        );

        assertTextClick(
                entry.children().get(1),
                ClickEvent.Action.COPY_TO_CLIPBOARD,
                "rules.txt"
        );
        assertFalse(entry.children().stream().skip(2).anyMatch(child -> child.clickEvent() != null));
    }

    @Test
    void unsafeStateOffersReadOnlyReviewButNoMutation() {
        Component entry = Messages.stagedFileEntry(
                "rules.txt",
                DraftListStatus.CORRUPT,
                true,
                true,
                true, TEST_VERSION, false
        );

        assertHasTextClick(
                entry,
                ClickEvent.Action.RUN_COMMAND,
                "/bookexport admin review rules.txt"
        );
        assertFalse(hasClickValue(entry, "/bookexport admin approve --at " + TEST_VERSION.encoded() + " rules.txt"));
        assertFalse(hasClickValue(entry, "/bookexport admin changes --at " + TEST_VERSION.encoded() + " rules.txt"));
        assertFalse(hasClickValue(entry, "/bookexport admin publish --at " + TEST_VERSION.encoded() + " rules.txt fail"));
    }

    @Test
    void historyNavigationUsesAdminHistoryRoute() {
        Component navigation = Messages.historyNavigation(ListPage.calculate(30, 2, 10));

        assertRunCommand(navigation.children().get(0), "/bookexport admin history 1");
        assertRunCommand(navigation.children().get(2), "/bookexport admin history 3");
    }

    @Test
    void historyEntryCopiesIdAndRunsOnlyReadOnlyShow() {
        DraftManifest manifest = nativeManifest();
        Component entry = Messages.historyEntry(manifest);
        Component console = Messages.historyEntry(manifest, false);
        assertEquals(manifest.draftId().toString(), assertInstanceOf(TextComponent.class,
                console.children().get(1)).content());

        assertNull(entry.clickEvent());
        assertTextClick(
                entry.children().get(1),
                ClickEvent.Action.COPY_TO_CLIPBOARD,
                manifest.draftId().toString()
        );
        assertHasTextClick(
                entry,
                ClickEvent.Action.RUN_COMMAND,
                "/bookexport admin history show " + manifest.draftId()
        );
        assertFalse(entry.children().stream()
                .map(Component::clickEvent)
                .filter(click -> click != null)
                .anyMatch(click -> click.action() == ClickEvent.Action.SUGGEST_COMMAND));
    }

    @Test
    void recoveryNavigationUsesExplicitReadOnlyListRoute() {
        Component navigation = Messages.recoveryNavigation(ListPage.calculate(30, 2, 10));

        assertRunCommand(navigation.children().get(0), "/bookexport admin recovery list 1");
        assertRunCommand(navigation.children().get(2), "/bookexport admin recovery list 3");
    }

    @Test
    void recoveryEntryCopiesIdAndRunsOnlyReadOnlyShow() {
        PublicationRecoveryEntry finding = recoveryEntry();
        Component entry = Messages.recoveryEntry(finding);
        Component console = Messages.recoveryEntry(finding, false);
        assertEquals(finding.transactionId().toString(), assertInstanceOf(TextComponent.class,
                console.children().get(1)).content());

        assertNull(entry.clickEvent());
        assertTextClick(
                entry.children().get(1),
                ClickEvent.Action.COPY_TO_CLIPBOARD,
                finding.transactionId().toString()
        );
        assertHasTextClick(
                entry,
                ClickEvent.Action.RUN_COMMAND,
                "/bookexport admin recovery show " + finding.transactionId()
        );
        assertFalse(entry.children().stream()
                .map(Component::clickEvent)
                .filter(click -> click != null)
                .anyMatch(click -> click.action() == ClickEvent.Action.SUGGEST_COMMAND));
    }

    @Test
    void copyableInfoKeepsClickOnValueOnly() {
        Component info = Messages.copyableInfo("SHA-256", "abcdef");

        assertNull(info.clickEvent());
        assertEquals(1, info.children().size());
        assertTextClick(
                info.children().getFirst(),
                ClickEvent.Action.COPY_TO_CLIPBOARD,
                "abcdef"
        );
    }

    private static List<Component> controlsForPage(int page) {
        Component navigation = Messages.listNavigation(ListPage.calculate(30, page, 10));
        assertNull(navigation.clickEvent());
        assertEquals(3, navigation.children().size());
        return navigation.children();
    }

    private static void assertRunCommand(Component component, String expectedCommand) {
        assertTextClick(component, ClickEvent.Action.RUN_COMMAND, expectedCommand);
    }

    private static void assertHasTextClick(
            Component component,
            ClickEvent.Action<?> expectedAction,
            String expectedValue
    ) {
        assertTrue(component.children().stream().anyMatch(child -> clickMatches(
                child,
                expectedAction,
                expectedValue
        )));
    }

    private static boolean hasClickValue(Component component, String expectedValue) {
        return component.children().stream().anyMatch(child -> {
            ClickEvent<?> clickEvent = child.clickEvent();
            if (clickEvent == null || !(clickEvent.payload() instanceof ClickEvent.Payload.Text payload)) {
                return false;
            }
            return expectedValue.equals(payload.value());
        });
    }

    private static boolean clickMatches(
            Component component,
            ClickEvent.Action<?> expectedAction,
            String expectedValue
    ) {
        ClickEvent<?> clickEvent = component.clickEvent();
        if (clickEvent == null || clickEvent.action() != expectedAction
                || !(clickEvent.payload() instanceof ClickEvent.Payload.Text payload)) {
            return false;
        }
        return expectedValue.equals(payload.value());
    }

    private static void assertTextClick(
            Component component,
            ClickEvent.Action<?> expectedAction,
            String expectedValue
    ) {
        ClickEvent<?> clickEvent = component.clickEvent();
        assertEquals(expectedAction, clickEvent.action());
        ClickEvent.Payload.Text payload = assertInstanceOf(ClickEvent.Payload.Text.class, clickEvent.payload());
        assertEquals(expectedValue, payload.value());
    }

    private static DraftManifest nativeManifest() {
        return DraftManifest.nativeDraft(
                UUID.fromString("123e4567-e89b-12d3-a456-426614174000"),
                Instant.parse("2026-07-14T12:00:00Z"),
                new DraftManifest.Actor("Author", UUID.fromString("223e4567-e89b-12d3-a456-426614174000")),
                "Book Author",
                2,
                24,
                new ContentFingerprint(
                        12L,
                        "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
                ),
                "rules.txt",
                "rules.txt"
        );
    }

    private static PublicationRecoveryEntry recoveryEntry() {
        UUID transactionId = UUID.fromString("323e4567-e89b-12d3-a456-426614174000");
        PublicationTransaction transaction = PublicationTransaction.prepared(
                transactionId,
                Instant.parse("2026-07-14T12:00:00Z"),
                nativeManifest().withApproval(new DraftManifest.ReviewDecision(
                        Instant.parse("2026-07-14T12:00:00Z"),
                        new DraftManifest.Actor("Reviewer", null),
                        nativeManifest().effectiveFingerprint(),
                        false
                )),
                new DraftManifest.Actor("Publisher", null),
                PublishCollisionMode.FAIL,
                "rules.txt",
                "20260714-120000-000_published_rules_323e4567-e89b-12d3-a456-426614174000.txt",
                null,
                null,
                "abcdefabcdefabcdefabcdefabcdefabcdefabcdefabcdefabcdefabcdefabcd"
        );
        return new PublicationRecoveryEntry(
                transactionId + PublicationTransactionStore.JOURNAL_SUFFIX,
                transactionId,
                transaction,
                PublicationRecoveryAssessment.ABANDONED_BEFORE_LIVE_COMMIT,
                ArtifactObservation.MATCHES_EXPECTED,
                ArtifactObservation.MISSING,
                ArtifactObservation.MISSING,
                ArtifactObservation.NOT_APPLICABLE,
                PublicationRecoveryEntry.ManifestObservation.APPROVED_STAGED,
                transaction.updatedAt()
        );
    }
}
