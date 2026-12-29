package com.mrfloris.exportbook;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Stream;

/** Private discovery uses the verified staging player's UUID, never a name, book author or legacy adopter. */
final class DraftOwnership {
    private DraftOwnership() {
    }

    static Map<String, DraftManifest> owned(ExportSettings settings, UUID owner) throws BookExportException {
        if (owner == null) {
            throw new BookExportException("A verified player UUID is required to access your drafts.");
        }
        Map<String, DraftManifest> owned = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Set<UUID> seen = new HashSet<>();
        Set<UUID> duplicated = new HashSet<>();
        DraftManifestCodec codec = new DraftManifestCodec();
        for (Path directory : List.of(settings.stagingDirectory(), settings.archiveDirectory())) {
            if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
                throw new BookExportException("Unable to verify draft ownership.");
            }
            try (Stream<Path> paths = Files.list(directory)) {
                for (Path path : paths.filter(DraftOwnership::sidecar).toList()) {
                    DraftManifest manifest;
                    try {
                        manifest = codec.read(path);
                    } catch (IOException ignored) {
                        // Never expose or authorize malformed sidecars. Other authors' drafts remain available.
                        continue;
                    }
                    if (!seen.add(manifest.draftId())) {
                        duplicated.add(manifest.draftId());
                    }
                    if (directory.equals(settings.stagingDirectory())
                            && manifest.origin() == DraftOrigin.NATIVE
                            && manifest.publicationStatus() == DraftPublicationStatus.STAGED
                            && owner.equals(manifest.createdBy().uuid())
                            && path.getFileName().toString().equalsIgnoreCase(
                                    manifest.stagedFilename() + DraftManifestStore.MANIFEST_SUFFIX)) {
                        owned.put(manifest.stagedFilename(), manifest);
                    }
                }
            } catch (IOException | UncheckedIOException exception) {
                throw new BookExportException("Unable to verify draft ownership.", exception);
            }
        }
        owned.values().removeIf(manifest -> duplicated.contains(manifest.draftId()));
        // Callers also inspect each selected pair again, rejecting missing or ambiguous files and stale records.
        return owned;
    }

    private static boolean sidecar(Path path) {
        return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(DraftManifestStore.MANIFEST_SUFFIX);
    }
}
