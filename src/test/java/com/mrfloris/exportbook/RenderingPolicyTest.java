package com.mrfloris.exportbook;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RenderingPolicyTest {
    @TempDir Path root;

    private ExportSettings settings(String options) throws Exception {
        Files.writeString(root.resolve("config.yml"), "config-version: 3\nexported-books-directory: published\n" + options);
        return WorkflowRuntime.loadSettings(root, Logger.getAnonymousLogger(), false);
    }

    private String render(String options, String... pages) throws Exception {
        return BookTextRenderer.render("Tester", new BookSnapshot(false, "", "", "", "", List.of(pages)),
                LocalDateTime.of(2026, 12, 29, 1, 0), settings(options));
    }

    @Test
    void generatedLabelsAndHeaderRemainFunctionalWhenLiteralBookTagsAreEscaped() throws Exception {
        String actual = render("cmi-directives: [AutoPage, Hidden, ReqPermission]\n"
                + "cmi-page-label: 'Page %pageNumber% of %pages%'\ntrim-trailing-page-lines: true\n"
                + "empty-page-text: 'Blank'\nescape-cmi-tags: true\n", "<NextPage>\n\n", "");
        assertEquals("<AutoPage><Hidden><ReqPermission>\n＜NextPage＞\n<NextPage>\n<pageLabel:Page 2 of 2>\nBlank\n", actual);
        for (String invalid : List.of("cmi-directives: [Run]", "cmi-directives: [Hidden, Hidden]",
                "cmi-page-label: '<NextPage>'", "cmi-page-label: '%other%'", "cmi-directives: false",
                "pagination: false\ncmi-page-label: Suggestion", "empty-page-text: '<c>bad'",
                "trim-trailing-page-lines: 'yes'", "component-sidecar: 1", "retention-days: 99999")) {
            assertThrows(IllegalArgumentException.class, () -> settings(invalid), invalid);
        }
    }

    @Test
    void signedFormatsUseRealStylesWithoutLeakingClickOrHoverData() throws Exception {
        Component page = Component.text("First").decorate(TextDecoration.BOLD)
                .clickEvent(ClickEvent.suggestCommand("/hidden")).hoverEvent(Component.text("private"))
                .append(Component.text(" <tag>").decoration(TextDecoration.BOLD, false));
        BookComponents rich = new BookComponents(Component.text("T"), Component.text("A"), List.of(page));
        BookSnapshot book = new BookSnapshot(true, "T", "T", "A", "A", List.of("legacy"), rich);
        LocalDateTime time = LocalDateTime.of(2026, 12, 29, 1, 0);
        assertEquals("First <tag>\n", BookTextRenderer.render("Test", book, time, settings("color-code-handling: plain")));
        assertEquals("**First** &lt;tag\\>\n", BookTextRenderer.render("Test", book, time, settings("color-code-handling: markdown")));
        String mini = BookTextRenderer.render("Test", book, time, settings("color-code-handling: mini"));
        assertTrue(mini.contains("<bold>First"));
        assertFalse(mini.contains("hidden") || mini.contains("private") || mini.contains("legacy"));
        assertFalse(rich.toString().contains("First"));
        String json = new String(BookComponents.encode(book), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(json.contains("/hidden") && json.contains("private") && json.contains("First"));
    }

    @Test
    void markdownKeepsWhitespaceOutsideEmphasisAndEscapesMetadataAndLinks() throws Exception {
        Component page = Component.text("Blue").decorate(TextDecoration.BOLD)
                .append(Component.text(" and italic \n").decoration(TextDecoration.BOLD, false)
                        .decorate(TextDecoration.ITALIC));
        String title = "[text](url)";
        String author = "<img>";
        BookSnapshot book = new BookSnapshot(true, title, title, author, author, List.of("legacy"),
                new BookComponents(Component.text(title), Component.text(author), List.of(page)));
        String text = BookTextRenderer.render("Test", book, LocalDateTime.of(2026, 12, 29, 1, 0),
                settings("color-code-handling: markdown\nbook-meta: true\n"));
        assertTrue(text.endsWith("**Blue** _and italic_ \n"), text);
        assertTrue(text.startsWith("Title: \\[text\\]\\(url\\)\nAuthor: &lt;img\\>\n"), text);
    }

    @Test
    void miniKeepsLiteralPlayerTagsInWritablePagesAndMetadataInert() throws Exception {
        String action = "<click:run_command:'/hidden'>open</click>";
        String rendered = render("color-code-handling: mini\n", action);
        var mini = net.kyori.adventure.text.minimessage.MiniMessage.miniMessage();
        var plain = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText();
        assertEquals(action + "\n", plain.serialize(mini.deserialize(rendered)));
        BookSnapshot book = new BookSnapshot(true, action, action, "A", "A", List.of("Visible"));
        String text = BookTextRenderer.render("Test", book, LocalDateTime.of(2026, 12, 29, 1, 0),
                settings("color-code-handling: mini\nbook-meta: true\n"));
        assertTrue(plain.serialize(mini.deserialize(text)).startsWith("Title: " + action + "\n"));
    }

    @Test
    void restrictedMarkupChecksMetadataAndUnknownTagsWithoutGrantingBothCapabilities() throws Exception {
        BookSnapshot input = new BookSnapshot(true, "T", "<Hidden>", "A", "A", List.of("%complex token%"));
        assertTrue(AuthorRequest.requirements(input, settings(""), null).isEmpty());
        assertEquals(List.of("bookexport.export.placeholder-markup"),
                AuthorRequest.requirements(input, settings("restrict-markup: true"), null));
        assertEquals(List.of("title", "bookexport.export.cmi-markup", "bookexport.export.placeholder-markup"),
                AuthorRequest.requirements(input, settings("restrict-markup: true\nbook-meta: true"), "title"));
    }

    @Test
    void dutchStaffHeadingsAndErrorsKeepActionableIdentifiers() throws Exception {
        WorkflowPolicy nl = settings("language: nl").policy();
        assertEquals("Herstellogboek", nl.translate("Recovery journal"));
        assertEquals("Gebruik: /bookexport stage", nl.error("Usage: /bookexport stage"));
        assertTrue(nl.error("You need bookexport.admin.history to view manifest history.")
                .contains("bookexport.admin.history"));
        assertTrue(nl.error("You need bookexport.admin.history to view manifest history.").contains("toestemming"));
        assertTrue(nl.error("The held book has no pages to export.").contains("pagina"));
        assertEquals("a.txt", nl.translate("a.txt"));
        assertEquals("Recovery journal", WorkflowPolicy.DEFAULT.translate("Recovery journal"));
    }

    @Test
    void generatedLabelsDoNotWarnButIdenticalLabelsInTheBookStillDo() throws Exception {
        ExportSettings configured = settings("cmi-page-label: 'Page %pageNumber% of %pages%'\n");
        BookExporter exporter = new BookExporter(configured, Logger.getAnonymousLogger(), java.time.Clock.systemUTC());
        var actor = new DraftManifest.Actor("Reader", java.util.UUID.randomUUID());
        var book = new BookSnapshot(false, "", "", "", "", List.of("start", "<pageLabel:Page 2 of 2>"));
        exporter.write(exporter.preview(book, actor, "Labels", true), actor, true);
        var warnings = MarkupWarnings.scan(exporter.reviewDraft("labels"), configured);
        assertEquals(1, warnings.directives());
    }

    @Test
    void dutchReviewErrorsPreserveDynamicNamesAndRecoveryInstructions() throws Exception {
        WorkflowPolicy nl = settings("language: nl").policy();
        assertEquals("Geen concept met de naam Mijn boek.txt gevonden.",
                nl.error("No staged draft named Mijn boek.txt was found."));
        String collision = nl.error("A published file already uses regels.txt. Choose unique or ask a trusted administrator to replace it.");
        assertTrue(collision.contains("regels.txt") && collision.contains("unique"));
        assertFalse(collision.contains("Choose"));
        for (String message : List.of("Transaction ID must be a complete UUID.",
                "The held item does not contain valid book data.",
                "Invalid draft version. Review the draft again.",
                "This draft requires explicit approval. Review and approve it first.",
                "Only finalized publications older than the retention period qualify.",
                "Publication stopped with an unresolved transaction. The live outcome may be uncertain; do not retry before recovery review.")) {
            assertFalse(nl.error(message).contains(message), message);
            assertEquals(message, WorkflowPolicy.DEFAULT.error(message));
        }
        assertTrue(nl.error("Publication stopped with an unresolved transaction. The live outcome may be uncertain; do not retry before recovery review.").contains("herstel"));
    }

    @Test
    void plainHasNoCmiControlLinesAndRespectsSourcePageBoundaries() throws Exception {
        assertEquals("First\n\n雪 §z\n", render("color-code-handling: plain\n", "§cFirst", "雪 §z"));
    }
}
