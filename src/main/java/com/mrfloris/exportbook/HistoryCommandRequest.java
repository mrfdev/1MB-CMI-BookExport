package com.mrfloris.exportbook;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Pure parser for paged manifest history and stable-ID detail requests. */
record HistoryCommandRequest(Action action, int page, UUID manifestId, UUID player, LocalDate since,
                             LocalDate until, String outcome) {
    static final List<String> OUTCOMES = List.of("published", "published-archive-pending", "implicit",
            "explicit", "fail", "unique", "replace", "restored");

    enum Action {
        LIST,
        SHOW
    }

    HistoryCommandRequest {
        if (action == null) {
            throw new IllegalArgumentException("History action is required.");
        }
        if (action == Action.LIST && (page < 1 || manifestId != null)) {
            throw new IllegalArgumentException("A history list request requires a positive page only.");
        }
        if (action == Action.SHOW && (page != 1 || manifestId == null)) {
            throw new IllegalArgumentException("A history detail request requires one manifest ID.");
        }
    }

    static HistoryCommandRequest parse(String[] args, int firstArgument) {
        if (firstArgument < 0 || firstArgument > args.length) {
            throw new IllegalArgumentException(historyUsage());
        }

        if (args.length > firstArgument && args[firstArgument].equalsIgnoreCase("show")) {
            if (args.length != firstArgument + 2) {
                throw new IllegalArgumentException(historyUsage());
            }
            return new HistoryCommandRequest(Action.SHOW, 1, requireCanonicalUuid(args[firstArgument + 1]),
                    null, null, null, null);
        }
        int index = firstArgument;
        int page = index < args.length && !args[index].contains("=") ? requirePositivePage(args[index++]) : 1;
        UUID player = null;
        LocalDate since = null;
        LocalDate until = null;
        String outcome = null;
        Set<String> seen = new HashSet<>();
        for (; index < args.length; index++) {
            String[] pair = args[index].toLowerCase(Locale.ROOT).split("=", 2);
            if (pair.length != 2 || !seen.add(pair[0])) {
                throw new IllegalArgumentException(historyUsage());
            }
            try {
                switch (pair[0]) {
                    case "player" -> player = requireCanonicalUuid(pair[1]);
                    case "since" -> since = LocalDate.parse(pair[1]);
                    case "until" -> until = LocalDate.parse(pair[1]);
                    case "outcome" -> {
                        if (!OUTCOMES.contains(pair[1])) {
                            throw new IllegalArgumentException(historyUsage());
                        }
                        outcome = pair[1];
                    }
                    default -> throw new IllegalArgumentException(historyUsage());
                }
            } catch (DateTimeException exception) {
                throw new IllegalArgumentException("Use UTC dates in YYYY-MM-DD format.", exception);
            } catch (IllegalArgumentException exception) {
                if (pair[0].equals("player")) {
                    throw new IllegalArgumentException("Player must be a complete server UUID.", exception);
                }
                throw exception;
            }
        }
        if (since != null && until != null && since.isAfter(until)) {
            throw new IllegalArgumentException("History start date must not follow the end date.");
        }
        return new HistoryCommandRequest(Action.LIST, page, null, player, since, until, outcome);
    }

    boolean isShow() {
        return action == Action.SHOW;
    }

    boolean matches(DraftManifest manifest) {
        if (isShow()) {
            return manifest.draftId().equals(manifestId);
        }
        if (manifest.publication() == null) return false;
        LocalDate created = manifest.publication().at().atZone(ZoneOffset.UTC).toLocalDate();
        return (player == null || player.equals(manifest.createdBy().uuid()))
                && (since == null || !created.isBefore(since))
                && (until == null || !created.isAfter(until))
                && (outcome == null || outcome.equals(manifest.publicationStatus().key())
                || outcome.equals(manifest.reviewDecision().implicit() ? "implicit" : "explicit")
                || (outcome.equals("restored") && manifest.origin() == DraftOrigin.RESTORED)
                || PublishCollisionMode.parse(outcome).orElse(null) == manifest.publication().collisionMode());
    }

    String filters() {
        return (player == null ? "" : " player=" + player)
                + (since == null ? "" : " since=" + since)
                + (until == null ? "" : " until=" + until)
                + (outcome == null ? "" : " outcome=" + outcome);
    }

    private static int requirePositivePage(String value) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed > 0) {
                return parsed;
            }
        } catch (NumberFormatException ignored) {
            // The controlled validation message below also covers overflow.
        }
        throw new IllegalArgumentException("History page must be a positive number.");
    }

    static UUID requireCanonicalUuid(String value) {
        try {
            UUID parsed = UUID.fromString(value);
            if (parsed.toString().equalsIgnoreCase(value)) {
                return parsed;
            }
        } catch (IllegalArgumentException ignored) {
            // The controlled validation message below covers malformed UUIDs.
        }
        throw new IllegalArgumentException("Manifest ID must be a complete UUID.");
    }

    private static String historyUsage() {
        return "Usage: /bookexport admin history [page] [player=<uuid>] [since=<date>] [until=<date>] [outcome=<state>] or /bookexport admin history show <manifest-id>";
    }
}
