package com.mrfloris.exportbook;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/** Snapshot identifier for a suggested action. It conveys no permission to act. */
record DraftVersion(UUID draftId, long revision, String sha256) {
    private static final int DIGEST_BYTES = 32;
    private static final int MANAGED_BYTES = DIGEST_BYTES + 3 * Long.BYTES;

    DraftVersion {
        if ((draftId == null ? revision != 0 : revision < 1)
                || sha256 == null || !sha256.matches("[0-9a-f]{64}")) {
            throw invalid();
        }
    }

    static DraftVersion from(DraftReview review) {
        if (review.actualFingerprint() == null) {
            throw invalid();
        }
        DraftManifest manifest = review.manifest();
        return new DraftVersion(
                manifest == null ? null : manifest.draftId(),
                manifest == null ? 0L : manifest.revision(),
                review.actualFingerprint().sha256()
        );
    }

    String encoded() {
        ByteBuffer bytes = ByteBuffer.allocate(draftId == null ? DIGEST_BYTES : MANAGED_BYTES);
        if (draftId != null) {
            bytes.putLong(draftId.getMostSignificantBits()).putLong(draftId.getLeastSignificantBits());
            bytes.putLong(revision);
        }
        bytes.put(HexFormat.of().parseHex(sha256));
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.array());
    }

    static DraftVersion parse(String token) {
        if (token == null || token.length() > 75) {
            throw invalid();
        }
        byte[] raw;
        try {
            raw = Base64.getUrlDecoder().decode(token);
        } catch (IllegalArgumentException exception) {
            throw invalid();
        }
        ByteBuffer bytes = ByteBuffer.wrap(raw);
        UUID draftId = null;
        long revision = 0L;
        if (raw.length == MANAGED_BYTES) {
            draftId = new UUID(bytes.getLong(), bytes.getLong());
            revision = bytes.getLong();
        } else if (raw.length != DIGEST_BYTES) {
            throw invalid();
        }
        String digest = HexFormat.of().formatHex(raw, bytes.position(), raw.length);
        DraftVersion version = new DraftVersion(draftId, revision, digest);
        if (!version.encoded().equals(token)) {
            throw invalid();
        }
        return version;
    }

    void requireMatch(DraftReview review) throws DraftManifestStore.ReviewRejected {
        if (review.actualFingerprint() == null || !equals(from(review))) {
            throw new DraftManifestStore.ReviewRejected(
                    "This draft or its review decision has changed. Review it again before continuing."
            );
        }
    }

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Invalid draft version. Review the draft again.");
    }
}
