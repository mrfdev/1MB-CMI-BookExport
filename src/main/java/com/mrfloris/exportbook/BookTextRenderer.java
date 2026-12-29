package com.mrfloris.exportbook;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Pure renderer that preserves source pages and emits correct CMI boundaries. */
final class BookTextRenderer {
    private BookTextRenderer() {
    }

    static String render(
            String playerName,
            BookSnapshot book,
            LocalDateTime exportedAt,
            ExportSettings settings
    ) {
        StringBuilder output = new StringBuilder(Math.max(256, book.utf16Units() + 128));
        if (settings.colorMode() == ColorMode.CMI) {
            appendLine(output, settings.cmiDocumentHeader());
        }

        if (settings.includeBookMetadata()) {
            appendMetadata(output, "Title: ", valueOr(book.styledTitle(), "Untitled Book"), settings);
            appendMetadata(output, "Author: ", valueOr(book.styledAuthor(), "Unknown"), settings);
            appendMetadata(output, "Exported by: ", playerName, settings);
            appendLine(output, "Exported at: " + DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(exportedAt));
            appendLine(output, "Pages: " + book.pageCount());
            appendLine(output, "UTF-16 units: " + book.utf16Units());
            output.append('\n');
        }

        OutputPolicy options = settings.policy().output();
        boolean document = settings.colorMode() == ColorMode.PLAIN || settings.colorMode() == ColorMode.MARKDOWN;
        boolean paginate = settings.pagination() && !(document && settings.paginationMarkup().equalsIgnoreCase("<NextPage>"));
        for (int index = 0; index < book.pages().size(); index++) {
            int pageNumber = index + 1;
            if (paginate && (index > 0 || settings.paginationOnFirstPage())) {
                String markup = settings.paginationMarkup()
                        .replace("%pageNumber%", Integer.toString(pageNumber))
                        .replace("%pages%", Integer.toString(book.pageCount()));
                appendLine(output, ColorCodeTransformer.transform(markup, settings.colorMode()));
                if (index > 0 && !options.pageLabel().isEmpty()) {
                    appendLine(output, options.pageLabelLine(pageNumber, book.pageCount()));
                }
            } else if (!paginate && index > 0) {
                output.append('\n');
            }

            String page = BookComponents.render(book, index, settings.colorMode());
            if (options.trimTrailingLines()) {
                int end = page.length();
                while (end > 0 && (page.charAt(end - 1) == '\r' || page.charAt(end - 1) == '\n')) {
                    end--;
                }
                page = page.substring(0, end);
            }
            if (page.isEmpty()) {
                page = options.emptyPage();
            }
            appendPage(output, escape(page, settings));
        }
        return output.toString();
    }

    private static void appendMetadata(StringBuilder output, String label, String value, ExportSettings settings) {
        appendLine(output, label + escape(BookComponents.literal(value, settings.colorMode()), settings));
    }

    private static String escape(String text, ExportSettings settings) {
        return settings.policy().output().escapeReserved() && settings.colorMode() == ColorMode.CMI
                ? text.replace('<', '＜').replace('>', '＞') : text;
    }

    private static String valueOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static void appendLine(StringBuilder output, String line) {
        output.append(line).append('\n');
    }

    private static void appendPage(StringBuilder output, String page) {
        output.append(page);
        if (page.isEmpty() || page.charAt(page.length() - 1) != '\n') {
            output.append('\n');
        }
    }
}
