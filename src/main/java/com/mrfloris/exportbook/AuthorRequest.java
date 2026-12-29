package com.mrfloris.exportbook;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Explicit hand selection, with -- to keep a title beginning with a flag literal. */
record AuthorRequest(boolean offhand, String title) {
    static AuthorRequest parse(String[] args) {
        boolean offhand = args.length > 1 && args[1].equalsIgnoreCase("--offhand");
        int first = offhand ? 2 : 1;
        if (args.length > first && args[first].equals("--")) first++;
        String title = first >= args.length ? "" : String.join(" ", Arrays.copyOfRange(args, first, args.length)).trim();
        return new AuthorRequest(offhand, title.isEmpty() ? null : title);
    }

    String stageSuggestion() {
        String hand = offhand ? " --offhand" : "";
        String literal = title != null && title.startsWith("--") ? " --" : "";
        return "/bookexport stage" + hand + literal + (title == null ? "" : " " + title);
    }

    /** Conservative gate for untrusted authors. Advisory counts are deliberately separate. */
    static List<String> requirements(BookSnapshot book, ExportSettings settings, String titlePermission) {
        List<String> required = new ArrayList<>();
        if (titlePermission != null) required.add(titlePermission);
        if (settings.policy().output().restrictMarkup()) {
            List<String> input = new ArrayList<>(book.pages());
            if (settings.includeBookMetadata()) {
                input.add(book.styledTitle());
                input.add(book.styledAuthor());
            }
            if (input.stream().anyMatch(text -> text.contains("<") || text.toLowerCase(Locale.ROOT).contains("img:"))) {
                required.add("bookexport.export.cmi-markup");
            }
            if (input.stream().anyMatch(text -> text.contains("%") || text.contains("["))) {
                required.add("bookexport.export.placeholder-markup");
            }
        }
        return List.copyOf(required);
    }
}
