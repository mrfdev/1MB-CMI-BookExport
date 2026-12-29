package com.mrfloris.exportbook;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class BookTextRendererTest {
    private static final LocalDateTime EXPORTED_AT = LocalDateTime.of(2026, 7, 14, 12, 0);

    @Test
    void cmiHeaderOwnsFirstLineAndSeparatorOccursOnlyBetweenPages() {
        BookSnapshot book = book(List.of("Page one", "Page two", "Page three"));

        String rendered = BookTextRenderer.render("Tester", book, EXPORTED_AT, cmiSettings());

        assertEquals(
                "<AutoPage>\nPage one\n<NextPage>\nPage two\n<NextPage>\nPage three\n",
                rendered
        );
        assertFalse(rendered.startsWith("<AutoPage>\n<NextPage>"));
    }

    @Test
    void onePageCmiExportHasNoNextPageMarker() {
        String rendered = BookTextRenderer.render(
                "Tester",
                book(List.of("Only page")),
                EXPORTED_AT,
                cmiSettings()
        );

        assertEquals("<AutoPage>\nOnly page\n", rendered);
    }

    @Test
    void visiblePageHeadingsCanIncludeFirstPageAndTotalPages() {
        ExportSettings settings = settings(
                false,
                "=== Page %pageNumber% of %pages% ===",
                true,
                "",
                ColorMode.STRIP
        );

        String rendered = BookTextRenderer.render(
                "Tester",
                book(List.of("One", "Two")),
                EXPORTED_AT,
                settings
        );

        assertEquals("=== Page 1 of 2 ===\nOne\n=== Page 2 of 2 ===\nTwo\n", rendered);
    }

    @Test
    void maximumWritablePagesPreserveUtf16PairsAndEveryBoundary() {
        String page = "📖".repeat(512);
        BookSnapshot book = new BookSnapshot(false, "", "", "", "", Collections.nCopies(100, page));
        assertEquals(102_400, book.utf16Units());
        String rendered = BookTextRenderer.render("Tester", book, EXPORTED_AT, cmiSettings());
        assertEquals("<AutoPage>\n" + (page + "\n<NextPage>\n").repeat(99) + page + "\n", rendered);
    }

    @Test
    void emptyFirstMiddleAndFinalPagesDoNotDisappear() {
        String actual = BookTextRenderer.render("Tester", book(List.of("", "A\n", "", "B", "")),
                EXPORTED_AT, cmiSettings());
        assertEquals("<AutoPage>\n\n<NextPage>\nA\n<NextPage>\n\n<NextPage>\nB\n<NextPage>\n\n", actual);
    }

    @Test
    void profilesRetainTheSameTextThroughNestedFormattingAndReset() {
        String input = "§cRed §lbold§n under§r plain";
        for (ColorMode mode : ColorMode.values()) {
            String expected = switch (mode) {
                case CMI -> "<AutoPage>\n{#FF5555}Red &lbold&n under&r plain";
                case VANILLA -> input;
                case MINI -> "<#FF5555>Red <bold>bold<underlined> under<reset> plain";
                case STRIP, PLAIN, MARKDOWN -> "Red bold under plain";
                case LEGACY -> "&cRed &lbold&n under&r plain";
            };
            assertEquals(expected + "\n", BookTextRenderer.render("Tester", book(List.of(input)), EXPORTED_AT,
                    settings(true, "<NextPage>", false, "<AutoPage>", mode)));
        }
    }

    private static BookSnapshot book(List<String> pages) {
        return new BookSnapshot(true, "Title", "Title", "Author", "Author", pages);
    }

    private static ExportSettings cmiSettings() {
        return settings(true, "<NextPage>", false, "<AutoPage>", ColorMode.CMI);
    }

    private static ExportSettings settings(
            boolean lowercaseFilenames,
            String paginationMarkup,
            boolean paginationOnFirstPage,
            String cmiDocumentHeader,
            ColorMode colorMode
    ) {
        return new ExportSettings(
                3,
                false,
                WorkflowMode.STAGED,
                Path.of("staging"),
                Path.of("published"),
                Path.of("archive"),
                Path.of("backups"),
                Path.of("transactions"),
                PublishCollisionMode.FAIL,
                "%title%",
                lowercaseFilenames,
                96,
                true,
                paginationMarkup,
                paginationOnFirstPage,
                cmiDocumentHeader,
                false,
                colorMode,
                10,
                false
        );
    }
}
