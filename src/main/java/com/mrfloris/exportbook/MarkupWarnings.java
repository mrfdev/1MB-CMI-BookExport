package com.mrfloris.exportbook;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Advisory counts only. Untrusted book text is never interpolated into output or executed. */
record MarkupWarnings(int directives, int interactive, int placeholders) {
    private static final int MAX_SCAN_BYTES = 8 * 1024 * 1024;
    private static final Pattern DIRECTIVES = Pattern.compile(
            "(?i)<(?:autopage|nextpage|autoalias|hidden|reqpermission|page|pagelabel|alias|permission)(?=[\\s:=>])");
    private static final Pattern ACTIONS = Pattern.compile(
            "(?i)<(?:t|h|c|cc|sc|s|url|item|hover|click|command|suggest|run_command|open_url)(?=[\\s:=>])");
    private static final Pattern PLACEHOLDERS = Pattern.compile("%[\\p{L}\\p{N}_:.+\\-]{1,256}%");

    int total() {
        return directives + interactive + placeholders;
    }

    static MarkupWarnings scan(BookSnapshot book) {
        int directives = 0;
        int interactive = 0;
        int placeholders = 0;
        for (String page : book.pages()) {
            directives += count(DIRECTIVES, page);
            interactive += count(ACTIONS, page);
            placeholders += count(PLACEHOLDERS, page);
        }
        return new MarkupWarnings(directives, interactive, placeholders);
    }

    static MarkupWarnings scan(DraftReview review, ExportSettings settings) throws BookExportException {
        if (review.actualFingerprint() == null || review.actualFingerprint().utf8Bytes() > MAX_SCAN_BYTES) {
            throw new BookExportException("Markup scan requires a staged file of at most 8 MiB.");
        }
        try {
            byte[] bytes = new AtomicMetadataFileStore().read(review.draftPath(), MAX_SCAN_BYTES);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            if (!HexFormat.of().formatHex(digest).equals(review.actualFingerprint().sha256())) {
                throw new BookExportException("The draft changed during the markup scan. Review it again.");
            }
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            int directives = count(DIRECTIVES, text);
            DraftManifest manifest = review.manifest();
            // Only account for known generated lines on an unchanged, natively rendered draft.
            if (manifest != null && manifest.origin() == DraftOrigin.NATIVE
                    && review.integrity() == DraftIntegrity.VERIFIED
                    && manifest.contentFingerprint().equals(review.actualFingerprint())) {
                if (settings.colorMode() == ColorMode.CMI && text.startsWith(settings.cmiDocumentHeader() + "\n")) {
                    directives -= count(DIRECTIVES, settings.cmiDocumentHeader());
                }
                if (settings.pagination() && settings.paginationMarkup().equalsIgnoreCase("<NextPage>")) {
                    int expected = Math.max(0, manifest.sourcePages() - (settings.paginationOnFirstPage() ? 0 : 1));
                    OutputPolicy options = settings.policy().output();
                    var lines = text.lines().iterator();
                    boolean followsMarker = false;
                    int nextLabel = 2;
                    while (lines.hasNext()) {
                        String line = lines.next();
                        if (followsMarker && !options.pageLabel().isEmpty() && nextLabel <= manifest.sourcePages()
                                && line.equals(options.pageLabelLine(nextLabel, manifest.sourcePages()))) {
                            directives--;
                            nextLabel++;
                        }
                        followsMarker = expected > 0 && line.equals(settings.paginationMarkup());
                        if (followsMarker) {
                            expected--;
                            directives--;
                        }
                    }
                }
            }
            return new MarkupWarnings(Math.max(0, directives), count(ACTIONS, text), count(PLACEHOLDERS, text));
        } catch (IOException | NoSuchAlgorithmException exception) {
            throw new BookExportException("Unable to scan this draft as UTF-8. Review the file manually.", exception);
        }
    }

    private static int count(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }
}
