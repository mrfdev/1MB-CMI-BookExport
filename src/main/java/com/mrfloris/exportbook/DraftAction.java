package com.mrfloris.exportbook;

import java.util.Arrays;

/** Keep suggested mutations tied to exactly the draft displayed in chat. */
record DraftAction(String[] arguments, DraftVersion expected) {
    static DraftAction parse(String[] args, int start) {
        if (start >= args.length || !"--at".equals(args[start])) {
            return new DraftAction(args, null);
        }
        if (args.length <= start + 2) {
            throw new IllegalArgumentException("Incomplete draft action. Review the draft again.");
        }
        DraftVersion version = DraftVersion.parse(args[start + 1]);
        String[] result = Arrays.copyOf(args, args.length - 2);
        System.arraycopy(args, start + 2, result, start, args.length - start - 2);
        return new DraftAction(result, version);
    }

    static String suggest(String action, String file, DraftVersion version) {
        return "/bookexport " + action + " --at " + version.encoded() + " " + file;
    }
}
