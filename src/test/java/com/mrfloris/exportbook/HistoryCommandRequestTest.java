package com.mrfloris.exportbook;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HistoryCommandRequestTest {
    private static final UUID MANIFEST_ID = UUID.fromString("9d578fa6-53ee-4d6a-8e1f-e7eef96ea7ce");

    @Test
    void historyCombinesPlayerOutcomeAndUtcRangeBeforePagination() {
        HistoryCommandRequest request = HistoryCommandRequest.parse(
                new String[]{"admin", "history", "2", "player=" + MANIFEST_ID, "outcome=published",
                        "since=2026-01-02", "until=2026-01-03"}, 2);
        assertEquals(2, request.page());
        assertEquals(" player=" + MANIFEST_ID + " since=2026-01-02 until=2026-01-03 outcome=published",
                request.filters());
    }

    @Test
    void filtersUseTheOriginalServerIdentityAndInclusiveUtcPublicationDate() {
        DraftManifest record = DraftManifest.nativeDraft(UUID.randomUUID(),
                java.time.Instant.parse("2026-01-03T23:59:59Z"), new DraftManifest.Actor(".bedrock", MANIFEST_ID),
                "", 1, 1, new ContentFingerprint(1, "a".repeat(64)), "a.txt", "a.txt");
        java.time.Instant at = java.time.Instant.parse("2026-01-04T00:00:00Z");
        DraftManifest.Actor staff = new DraftManifest.Actor("staff", UUID.randomUUID());
        record = record.withReview(DraftReviewStatus.APPROVED,
                new DraftManifest.ReviewDecision(at, staff, record.contentFingerprint(), false))
                .withPublication(DraftPublicationStatus.PUBLISHED,
                        new DraftManifest.Publication(at, staff, PublishCollisionMode.UNIQUE, "a_1.txt",
                                "archive.txt", null, null));
        for (String outcome : new String[]{"published", "explicit", "unique"}) {
            assertTrue(HistoryCommandRequest.parse(new String[]{"until=2026-01-04", "since=2026-01-04",
                    "player=" + MANIFEST_ID, "outcome=" + outcome}, 0).matches(record));
        }
        for (String mismatch : new String[]{"player=" + UUID.randomUUID(), "outcome=implicit", "outcome=restored",
                "since=2026-01-05", "until=2026-01-03"}) {
            assertFalse(HistoryCommandRequest.parse(new String[]{mismatch}, 0).matches(record));
        }
        for (String invalid : new String[]{"player=.bedrock", "player=1-2-3-4-5", "since=2026-02-29",
                "outcome=done", "other=x", "since=2025-01-01 since=2026-01-01",
                "since=2026-01-01 until=2025-12-31", "show " + MANIFEST_ID + " outcome=approved"}) {
            assertThrows(IllegalArgumentException.class, () -> HistoryCommandRequest.parse(invalid.split(" "), 0));
        }
    }

    @Test
    void omittedPageListsTheFirstHistoryPage() {
        HistoryCommandRequest request = HistoryCommandRequest.parse(
                new String[]{"admin", "history"},
                2
        );

        assertEquals(HistoryCommandRequest.Action.LIST, request.action());
        assertEquals(1, request.page());
        assertNull(request.manifestId());
        assertFalse(request.isShow());
    }

    @Test
    void positivePageListsThatHistoryPage() {
        HistoryCommandRequest request = HistoryCommandRequest.parse(
                new String[]{"admin", "history", "12"},
                2
        );

        assertEquals(HistoryCommandRequest.Action.LIST, request.action());
        assertEquals(12, request.page());
        assertNull(request.manifestId());
    }

    @Test
    void showAcceptsACompleteUuidCaseInsensitively() {
        HistoryCommandRequest request = HistoryCommandRequest.parse(
                new String[]{"admin", "history", "SHOW", MANIFEST_ID.toString().toUpperCase()},
                2
        );

        assertEquals(HistoryCommandRequest.Action.SHOW, request.action());
        assertEquals(1, request.page());
        assertEquals(MANIFEST_ID, request.manifestId());
        assertTrue(request.isShow());
    }

    @Test
    void nonPositiveOverflowAndNonNumericPagesHaveControlledError() {
        for (String page : new String[]{"0", "-1", "+0", "999999999999999999999", "two"}) {
            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> HistoryCommandRequest.parse(
                            new String[]{"admin", "history", page},
                            2
                    )
            );
            assertEquals("History page must be a positive number.", exception.getMessage());
        }
    }

    @Test
    void showRejectsTruncatedMalformedAndMissingIds() {
        for (String id : new String[]{"1-1-1-1-1", "not-a-uuid", MANIFEST_ID + "-extra"}) {
            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> HistoryCommandRequest.parse(
                            new String[]{"admin", "history", "show", id},
                            2
                    )
            );
            assertEquals("Manifest ID must be a complete UUID.", exception.getMessage());
        }

        assertThrows(
                IllegalArgumentException.class,
                () -> HistoryCommandRequest.parse(
                        new String[]{"admin", "history", "show"},
                        2
                )
        );
    }

    @Test
    void parserRejectsUnknownActionsExtraArgumentsAndInvalidOffsets() {
        assertThrows(
                IllegalArgumentException.class,
                () -> HistoryCommandRequest.parse(
                        new String[]{"admin", "history", "search", MANIFEST_ID.toString()},
                        2
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> HistoryCommandRequest.parse(
                        new String[]{"admin", "history", "show", MANIFEST_ID.toString(), "extra"},
                        2
                )
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> HistoryCommandRequest.parse(new String[]{"admin", "history"}, -1)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> HistoryCommandRequest.parse(new String[]{"admin", "history"}, 3)
        );
    }
}
