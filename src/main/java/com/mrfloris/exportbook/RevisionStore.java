package com.mrfloris.exportbook;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Stream;

/** One durable forward link per superseded draft. The original manifest and review remain untouched. */
final class RevisionStore {
    private static final String PREFIX = ".bookexport-revision-";
    private static final String SUFFIX = ".link";
    private static final AtomicMetadataFileStore STORE = new AtomicMetadataFileStore();

    private RevisionStore() {
    }

    static boolean isSuperseded(Path staging, UUID draftId) throws IOException {
        String expected = filename(draftId);
        // Even a broken reservation or a renamed case variant must keep the original out of publication.
        try (Stream<Path> paths = entries(staging)) {
            return paths.anyMatch(path -> expected.equalsIgnoreCase(path.getFileName().toString()));
        }
    }

    static void requireUnlinked(Path staging, UUID id) throws IOException, BookExportException {
        try (Stream<Path> paths = entries(staging)) {
            for (Path path : paths.toList()) {
                DraftRevision revision = read(path, STORE.read(path, 256));
                if (id.equals(revision.previous()) || id.equals(revision.current())) {
                    throw new BookExportException("Keep the full revision chain together. This record cannot be removed.");
                }
            }
        }
    }

    static void link(Path staging, DraftRevision revision) throws IOException {
        if (isSuperseded(staging, revision.previous())) {
            throw new IOException("This draft already has a successor.");
        }
        STORE.create(staging.resolve(filename(revision.previous())), encode(revision));
    }

    static void undoUnfinishedLink(Path staging, DraftRevision revision) throws IOException {
        STORE.delete(staging.resolve(filename(revision.previous())), encode(revision));
    }

    static List<DraftRevision> history(ExportSettings settings, UUID draftId)
            throws IOException, BookExportException {
        Map<UUID, DraftRevision> outgoing = new HashMap<>();
        Map<UUID, DraftRevision> incoming = new HashMap<>();
        Set<UUID> invalid = new HashSet<>();
        try (Stream<Path> paths = entries(settings.stagingDirectory())) {
            for (Path path : paths.toList()) {
                byte[] bytes = null;
                DraftRevision link;
                try {
                    bytes = STORE.read(path, 256);
                    link = read(path, bytes);
                } catch (IOException exception) {
                    // A broken link must never authorize a chain or hide an unrelated, intact one.
                    String name = path.getFileName().toString();
                    markId(invalid, name.substring(PREFIX.length(), name.length() - SUFFIX.length()));
                    if (bytes != null) {
                        String[] parts = new String(bytes, StandardCharsets.US_ASCII).strip().split("\\s+");
                        for (int i = 1; i < Math.min(3, parts.length); i++) {
                            markId(invalid, parts[i]);
                        }
                    }
                    continue;
                }
                if (outgoing.putIfAbsent(link.previous(), link) != null) {
                    invalid.add(link.previous());
                }
                if (incoming.putIfAbsent(link.current(), link) != null) {
                    invalid.add(link.current());
                }
            }
        }
        ArrayDeque<DraftRevision> chain = new ArrayDeque<>();
        Set<UUID> seen = new HashSet<>();
        seen.add(draftId);
        for (DraftRevision link = incoming.get(draftId); link != null; link = incoming.get(link.previous())) {
            if (!seen.add(link.previous())) {
                throw new IOException("Draft revision history is cyclic.");
            }
            chain.addFirst(link);
        }
        for (DraftRevision link = outgoing.get(draftId); link != null; link = outgoing.get(link.current())) {
            if (!seen.add(link.current())) {
                throw new IOException("Draft revision history is cyclic.");
            }
            chain.addLast(link);
        }
        if (seen.stream().anyMatch(invalid::contains)) {
            throw new IOException("A revision link for this chain is unreadable or ambiguous.");
        }
        if (!chain.isEmpty()) {
            Map<UUID, DraftManifest> endpoints = new HashMap<>();
            collectEndpoints(settings.stagingDirectory(), false, seen, endpoints);
            collectEndpoints(settings.archiveDirectory(), true, seen, endpoints);
            for (DraftRevision link : chain) {
                DraftManifest previous = endpoints.get(link.previous());
                DraftManifest current = endpoints.get(link.current());
                if (previous == null || current == null) {
                    throw new BookExportException("Incomplete revision " + link.previous() + " to " + link.current()
                            + ". Preserve staging and archive. Check the revision link, creation marker and both "
                            + "manifests against a trusted backup before retrying.");
                }
                if (!previous.createdBy().uuid().equals(current.createdBy().uuid())
                        || !current.createdAt().equals(link.createdAt())
                        || current.sourcePages() - previous.sourcePages() != link.pagesDelta()
                        || current.sourceUtf16Units() - previous.sourceUtf16Units() != link.unitsDelta()
                        || current.contentFingerprint().utf8Bytes() - previous.effectiveFingerprint().utf8Bytes()
                        != link.bytesDelta()) {
                    throw new IOException("Revision metadata disagrees with its endpoints.");
                }
            }
        }
        return List.copyOf(chain);
    }

    private static void markId(Set<UUID> invalid, String id) {
        try {
            invalid.add(UUID.fromString(id));
        } catch (IllegalArgumentException ignored) {
            // No usable ID in this field. Never trust it for any positive association.
        }
    }

    private static void collectEndpoints(
            Path directory, boolean archive, Set<UUID> ids, Map<UUID, DraftManifest> endpoints
    ) throws IOException {
        if (!Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Invalid revision history directory.");
        }
        Map<String, Path> names = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> ambiguous = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        try (Stream<Path> paths = Files.list(directory)) {
            for (Path path : paths.toList()) {
                String name = path.getFileName().toString();
                if (names.putIfAbsent(name, path) != null) {
                    ambiguous.add(name);
                }
            }
        }
        DraftManifestCodec codec = new DraftManifestCodec();
        for (Map.Entry<String, Path> entry : names.entrySet()) {
            if (!entry.getKey().toLowerCase(Locale.ROOT).endsWith(DraftManifestStore.MANIFEST_SUFFIX)) {
                continue;
            }
            DraftManifest manifest;
            try {
                manifest = codec.read(entry.getValue());
            } catch (IOException ignored) {
                // A missing required endpoint is rejected after checking both locations.
                continue;
            }
            if (!ids.contains(manifest.draftId())) {
                continue;
            }
            DraftPublicationStatus status = archive ? DraftPublicationStatus.PUBLISHED : DraftPublicationStatus.STAGED;
            if (manifest.publicationStatus() != status || manifest.origin() != DraftOrigin.NATIVE
                    || manifest.createdBy().uuid() == null || endpoints.putIfAbsent(manifest.draftId(), manifest) != null) {
                throw new IOException("A revision endpoint is incomplete or ambiguous.");
            }
            String text = archive ? manifest.publication().archiveFilename() : manifest.stagedFilename();
            if (!entry.getKey().equalsIgnoreCase(text + DraftManifestStore.MANIFEST_SUFFIX)
                    || ambiguous.contains(entry.getKey()) || ambiguous.contains(text) || !names.containsKey(text)
                    || (!archive && names.containsKey(text + DraftManifestStore.CREATION_MARKER_SUFFIX))
                    || !manifest.effectiveFingerprint().matches(names.get(text))) {
                throw new IOException("A revision file does not match its manifest.");
            }
        }
    }

    private static Stream<Path> entries(Path staging) throws IOException {
        if (!Files.isDirectory(staging, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("Invalid staging directory.");
        }
        return Files.list(staging).filter(path -> {
            String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
            return name.startsWith(PREFIX) && name.endsWith(SUFFIX);
        });
    }

    private static String filename(UUID id) {
        return PREFIX + id + SUFFIX;
    }

    private static byte[] encode(DraftRevision revision) {
        String record = "v1 " + revision.previous() + " " + revision.current() + " " + revision.pagesDelta()
                + " " + revision.unitsDelta() + " " + revision.bytesDelta() + " " + revision.createdAt() + "\n";
        return record.getBytes(StandardCharsets.US_ASCII);
    }

    private static DraftRevision read(Path path, byte[] bytes) throws IOException {
        String[] parts = new String(bytes, StandardCharsets.US_ASCII).strip().split(" ");
        if (parts.length != 7) {
            throw new IOException("Invalid draft revision link.");
        }
        try {
            DraftRevision revision = new DraftRevision(UUID.fromString(parts[1]), UUID.fromString(parts[2]),
                    Integer.parseInt(parts[3]), Integer.parseInt(parts[4]),
                    Long.parseLong(parts[5]), Instant.parse(parts[6]));
            if (!filename(revision.previous()).equals(path.getFileName().toString())
                    || !Arrays.equals(encode(revision), bytes)) {
                throw new IOException("Inconsistent draft revision link.");
            }
            return revision;
        } catch (IllegalArgumentException | DateTimeException exception) {
            throw new IOException("Malformed draft revision metadata.");
        }
    }
}
