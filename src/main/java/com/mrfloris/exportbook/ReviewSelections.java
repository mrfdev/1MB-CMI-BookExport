package com.mrfloris.exportbook;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Last explicitly viewed version per reviewer and filename, including manually typed decisions. */
final class ReviewSelections {
    private static final int CAPACITY = 512;
    private final Map<Key, DraftVersion> viewed = new LinkedHashMap<>();

    void remember(String actor, String file, DraftVersion version) {
        Key key = key(actor, file);
        viewed.remove(key);
        viewed.put(key, version);
        if (viewed.size() > CAPACITY) {
            viewed.remove(viewed.keySet().iterator().next());
        }
    }

    DraftVersion expected(String actor, String file, DraftVersion explicit) {
        return explicit != null ? explicit : viewed.get(key(actor, file));
    }

    void forget(String actor, String file) {
        viewed.remove(key(actor, file));
    }

    private static Key key(String actor, String file) {
        String normalized = file.trim().toLowerCase(Locale.ROOT);
        return new Key(actor, normalized.endsWith(".txt") ? normalized : normalized + ".txt");
    }

    private record Key(String actor, String filename) { }
}
