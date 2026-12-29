package com.mrfloris.exportbook;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Permission-aware command router for player, console, admin, and debug operations. */
final class BookExportCommand implements BasicCommand {
    enum RootRoute {
        EXPORT,
        STAGE,
        PREVIEW,
        MINE,
        REVISE,
        INFO,
        STATUS,
        HELP,
        ADMIN,
        DEBUG,
        LIST,
        RELOAD,
        LEGACY_TITLE
    }

    private static final String STAGE = "bookexport.stage";
    private static final List<String> FILTERS = List.of("all", "unreviewed", "changes", "approved", "changed",
            "legacy", "blocked", "superseded");
    private static final String EXPORT = "bookexport.export";
    private static final String CUSTOM_TITLE = "bookexport.export.custom-title";
    private static final String INFO = "bookexport.info";
    private static final String HELP = "bookexport.help";
    private static final String STATUS = "bookexport.admin.status";
    private static final String LIST_PUBLISHED = "bookexport.admin.list";
    private static final String LIST_STAGED = "bookexport.admin.list.staged";
    private static final String LIST_ARCHIVE = "bookexport.admin.list.archive";
    private static final String LIST_BACKUPS = "bookexport.admin.list.backups";
    private static final String REVIEW = "bookexport.admin.review";
    private static final String APPROVE = "bookexport.admin.approve";
    private static final String PUBLISH = "bookexport.admin.publish";
    private static final String REPLACE = "bookexport.admin.replace";
    private static final String HISTORY = "bookexport.admin.history";
    private static final String RECOVERY = "bookexport.admin.recovery";
    private static final String RELOAD = "bookexport.admin.reload";
    private static final String DEBUG = "bookexport.admin.debug.";
    private static final List<String> DEBUG_SECTIONS = List.of("runtime", "book", "cmi", "workflow", "preview");
    private static final String DISCARD = "bookexport.admin.discard";
    private static final String PRUNE = "bookexport.admin.prune";
    private static final String REFRESH = "bookexport.admin.refresh";

    private final ExportBookPlugin plugin;
    private final ReviewSelections selections = new ReviewSelections();

    BookExportCommand(ExportBookPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        if (!plugin.ready()) {
            sender.sendMessage(plugin.error("BookExport is still starting. Please try again shortly."));
            return;
        }
        try {
            route(sender, args);
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(plugin.error(exception.getMessage()));
        }
    }

    private boolean route(CommandSender sender, String[] args) {
        if (args.length == 0) {
            return export(sender, new AuthorRequest(false, null), false);
        }

        String subcommand = args[0].toLowerCase(Locale.ROOT);
        return switch (rootRoute(subcommand)) {
            case EXPORT -> export(sender, AuthorRequest.parse(args), false);
            case STAGE -> export(sender, AuthorRequest.parse(args), true);
            case PREVIEW -> authorPreview(sender, AuthorRequest.parse(args));
            case MINE -> drafts(sender, args, true);
            case REVISE -> revise(sender, args);
            case INFO -> args.length == 1
                    ? showInfo(sender)
                    : usageError(sender, "Usage: /bookexport " + subcommand);
            case STATUS -> args.length == 1
                    ? showAdminStatus(sender)
                    : usageError(sender, "Usage: /bookexport status");
            case HELP -> args.length == 1 ? showHelp(sender) : helpTopic(sender, args);
            case ADMIN -> admin(sender, args);
            case DEBUG -> debug(sender, args, 1);
            case LIST -> list(sender, args, 1);
            case RELOAD -> args.length == 1
                    ? reload(sender)
                    : usageError(sender, "Usage: /bookexport reload");
            case LEGACY_TITLE -> plugin.settings().policy().strictCommands()
                    ? usageError(sender, "Unknown command. Use /bookexport help or /bookexport stage My Title.")
                    : export(sender, new AuthorRequest(false, String.join(" ", args)), false);
        };
    }

    static RootRoute rootRoute(String subcommand) {
        return switch (subcommand.toLowerCase(Locale.ROOT)) {
            case "export" -> RootRoute.EXPORT;
            case "stage" -> RootRoute.STAGE;
            case "preview" -> RootRoute.PREVIEW;
            case "mine" -> RootRoute.MINE;
            case "revise" -> RootRoute.REVISE;
            case "info", "version" -> RootRoute.INFO;
            case "status" -> RootRoute.STATUS;
            case "help", "?" -> RootRoute.HELP;
            case "admin" -> RootRoute.ADMIN;
            case "debug" -> RootRoute.DEBUG;
            case "list" -> RootRoute.LIST;
            case "reload" -> RootRoute.RELOAD;
            default -> RootRoute.LEGACY_TITLE;
        };
    }

    private static String authorPermission(CommandSender sender) {
        return sender.hasPermission(STAGE) ? STAGE : EXPORT;
    }

    private static boolean canStage(CommandSender sender) {
        return sender.hasPermission(STAGE) || sender.hasPermission(EXPORT);
    }

    private static String reviewerKey(CommandSender sender) {
        return sender instanceof Player player ? player.getUniqueId().toString() : "console:" + sender.getName();
    }

    private static BookSnapshot held(Player player, boolean offhand) throws BookExportException {
        ItemStack item = offhand ? player.getInventory().getItemInOffHand() : player.getInventory().getItemInMainHand();
        if (offhand && !BookSnapshotReader.isSupportedBook(item)) {
            throw new BookExportException("Hold a written book or book and quill in your offhand.");
        }
        return BookSnapshotReader.capture(item);
    }

    private boolean export(CommandSender sender, AuthorRequest request, boolean forceStage) {
        String requestedTitle = request.title();
        String permission = forceStage ? authorPermission(sender) : EXPORT;
        if (!require(sender, permission, forceStage ? "stage books" : "export books")) {
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.error("Only a player can export a held book."));
            return true;
        }
        if (requestedTitle != null && !requestedTitle.isBlank()
                && !require(sender, CUSTOM_TITLE, "choose a custom export title")) {
            return true;
        }

        try {
            BookSnapshot book = held(player, request.offhand());
            DraftManifest.Actor author = actor(player);
            String extra = requestedTitle == null || requestedTitle.isBlank() ? null : CUSTOM_TITLE;
            if (missingTitle(player, book, requestedTitle)) {
                return true;
            }
            plugin.changeBook(sender, permission, extra, book, exporter -> {
                ExportPreview preview = exporter.preview(book, author, requestedTitle, forceStage);
                return exporter.write(preview, author, forceStage);
            }, result -> {
                plugin.clearLastFailure();
                sendExportResult(player, result);
            });
        } catch (BookExportException exception) {
            plugin.recordFailure(exception.getMessage());
            player.sendMessage(plugin.error(exception.getMessage()));
        }
        return true;
    }

    private void sendExportResult(Player player, ExportResult result) {
        String details = result.pages() + " page(s), " + result.utf8Bytes() + " UTF-8 bytes";
        if (result.scope() == FileScope.STAGED) {
            player.sendMessage(Messages.stagedReceipt(result, plugin.settings().policy()));
            if (player.hasPermission(REVIEW)) {
                player.sendMessage(Messages.command("/bookexport admin review " + result.path().getFileName(),
                        "check this draft before approving it"));
            }
            return;
        }

        player.sendMessage(Messages.success(plugin.settings().policy().text("direct") + " " + result.path().getFileName()
                + " (" + details + ")."));
        if (plugin.getServer().getPluginManager().isPluginEnabled("CMI")) {
            player.sendMessage(Messages.info("CMI", "Run /cmi reload before using the new CustomText entry"));
        }
    }

    private boolean missingTitle(Player player, BookSnapshot book, String title) {
        if (title != null || !book.plainTitle().isBlank()) {
            return false;
        }
        player.sendMessage(Messages.error(plugin.settings().policy().text(
                player.hasPermission(CUSTOM_TITLE) ? "title" : "signed")));
        return true;
    }

    private boolean authorPreview(CommandSender sender, AuthorRequest request) {
        String title = request.title();
        String permission = authorPermission(sender);
        if (!require(sender, permission, "preview a draft")) {
            return true;
        }
        if (!(sender instanceof Player player)) {
            return usageError(sender, "Preview requires a player-held book.");
        }
        if (title != null && !require(sender, CUSTOM_TITLE, "preview a custom title")) {
            return true;
        }
        try {
            BookSnapshot book = held(player, request.offhand());
            if (missingTitle(player, book, title)) {
                return true;
            }
            DraftManifest.Actor author = actor(player);
            boolean canList = sender.hasPermission(LIST_PUBLISHED);
            plugin.query(sender, permission, title == null ? null : CUSTOM_TITLE, exporter -> {
                ExportPreview preview = exporter.preview(book, author, title, true);
                boolean duplicate = canList && exporter.listFiles(FileScope.PUBLISHED).stream()
                        .anyMatch(name -> name.equalsIgnoreCase(preview.filenameBase() + ".txt"));
                return new PreviewDetails(preview, MarkupWarnings.scan(book), duplicate);
            }, result -> {
                ExportPreview preview = result.preview();
                WorkflowPolicy labels = plugin.settings().policy();
                sender.sendMessage(Messages.header(labels.text("preview")));
                sender.sendMessage(Messages.info(preview.filenameBase() + ".txt",
                        preview.book().pageCount() + " " + labels.text("pages") + ", "
                                + preview.utf8Bytes() + " " + labels.text("bytes")));
                showWarnings(sender, result.markup());
                sender.sendMessage(Messages.suggest("[" + labels.text("stage") + "]",
                        request.stageSuggestion(), request.offhand()
                                ? "Stage the book in your offhand. The filename may gain a suffix."
                                : "Stage the book in your main hand. The filename may gain a suffix."));
                if (result.duplicate() && sender.hasPermission(LIST_PUBLISHED)) {
                    sender.sendMessage(Messages.warning("A published name already matches, ignoring case. "
                            + "Use a different title or ask staff to review the collision."));
                }
            });
        } catch (BookExportException exception) {
            sender.sendMessage(plugin.error(exception.getMessage()));
        }
        return true;
    }

    private record PreviewDetails(ExportPreview preview, MarkupWarnings markup, boolean duplicate) { }

    private static void showWarnings(CommandSender sender, MarkupWarnings warnings) {
        if (warnings.total() > 0) {
            sender.sendMessage(Messages.warning("Check CMI markup before publishing. Directives "
                    + warnings.directives() + ", interactive tags " + warnings.interactive()
                    + ", placeholders " + warnings.placeholders() + "."));
        }
    }

    private boolean drafts(CommandSender sender, String[] args, boolean personal) {
        String permission = personal ? authorPermission(sender) : LIST_STAGED;
        if (!require(sender, permission, "list drafts")) {
            return true;
        }
        if (personal && !(sender instanceof Player)) {
            return usageError(sender, "Only a player can view personal drafts.");
        }
        int index = personal ? 1 : 2;
        String filter = "all";
        if (!personal && args.length > index && FILTERS.contains(args[index].toLowerCase(Locale.ROOT))) {
            filter = args[index++].toLowerCase(Locale.ROOT);
        }
        int page;
        try {
            page = index < args.length ? Integer.parseInt(args[index]) : 1;
        } catch (NumberFormatException exception) {
            page = 0;
        }
        if (args.length > index + 1 || page < 1) {
            return usageError(sender, personal ? "Usage: /bookexport mine [page]"
                    : "Usage: /bookexport admin inbox [" + String.join("|", FILTERS) + "] [page]");
        }
        UUID owner = personal ? ((Player) sender).getUniqueId() : null;
        int requested = page;
        String scope = filter;
        plugin.query(sender, permission, exporter -> personal ? exporter.mine(owner, requested)
                : exporter.inbox(scope, requested), listing -> {
            WorkflowPolicy labels = plugin.settings().policy();
            ListPage bounds = listing.page();
            String heading = personal ? labels.text("mine") : "Review inbox · " + scope;
            sender.sendMessage(Messages.header(heading + " (" + bounds.page() + "/" + bounds.pageCount() + ")"));
            if (listing.files().isEmpty()) {
                sender.sendMessage(Messages.info(heading, labels.text("empty")));
            }
            for (String file : listing.files()) {
                if (personal) {
                    sender.sendMessage(Messages.mineEntry(file, listing.statuses().get(file),
                            listing.versions().get(file), labels));
                } else {
                    sendStaffRow(sender, listing, file);
                }
            }
            if (bounds.pageCount() > 1) {
                sender.sendMessage(Messages.navigation(bounds, personal ? "/bookexport mine "
                        : "/bookexport admin inbox " + scope + " "));
            }
        });
        return true;
    }

    private boolean revise(CommandSender sender, String[] args) {
        String permission = authorPermission(sender);
        if (!require(sender, permission, "revise a draft")) {
            return true;
        }
        DraftAction action = DraftAction.parse(args, 1);
        String filename = join(action.arguments(), 1);
        if (!(sender instanceof Player player) || filename == null) {
            return usageError(sender, "Hold the updated book and use /bookexport revise <staged-file>.");
        }
        try {
            BookSnapshot book = BookSnapshotReader.capture(player.getInventory().getItemInMainHand());
            DraftManifest.Actor author = actor(player);
            plugin.changeBook(sender, permission, null, book,
                    exporter -> exporter.revise(filename, book, author, action.expected()), result -> {
                plugin.clearLastFailure();
                sendExportResult(player, result.export());
                sender.sendMessage(Messages.info("Revision", delta(result.revision())));
            });
        } catch (BookExportException exception) {
            sender.sendMessage(plugin.error(exception.getMessage()));
        }
        return true;
    }

    private static String delta(DraftRevision revision) {
        return String.format(Locale.ROOT, "%+d pages, %+d UTF-16 units, %+d bytes",
                revision.pagesDelta(), revision.unitsDelta(), revision.bytesDelta());
    }

    private boolean revisions(CommandSender sender, String[] args) {
        if (!require(sender, REVIEW, "inspect revisions")) {
            return true;
        }
        String file = joinedFilename(sender, args, 2, "Usage: /bookexport admin revisions <staged-file>");
        if (file == null) {
            return true;
        }
        plugin.query(sender, REVIEW, exporter -> {
            DraftReview review = exporter.reviewDraft(file);
            return review.tracked() ? exporter.revisions(review.manifest().draftId()) : List.<DraftRevision>of();
        }, history -> {
            sender.sendMessage(Messages.header("Revision history"));
            if (history.isEmpty()) {
                sender.sendMessage(Messages.info("Revisions", "No related revisions found"));
            }
            for (DraftRevision revision : history) {
                sender.sendMessage(Messages.info(revision.createdAt().toString(), delta(revision)));
                sender.sendMessage(Messages.copyableInfo("Previous", revision.previous().toString()));
                sender.sendMessage(Messages.copyableInfo("Next", revision.current().toString()));
            }
        });
        return true;
    }

    private boolean validate(CommandSender sender, String[] args) {
        if (args.length != 2) {
            return usageError(sender, "Usage: /bookexport admin validate");
        }
        if (require(sender, RELOAD, "validate config.yml")) {
            plugin.validateRuntimeSettings(sender, RELOAD);
        }
        return true;
    }

    private boolean publicationPreview(CommandSender sender, String[] args) {
        if (!require(sender, PUBLISH, "preview publication")) {
            return true;
        }
        if (args.length < 3) {
            return usageError(sender, "Usage: /bookexport admin preview <staged-file> " + modesHint(sender));
        }
        PublishCommandRequest request = PublishCommandRequest.parse(args, 2);
        PublishCollisionMode mode = request.effectiveMode(plugin.settings().publishCollisionMode());
        boolean replace = mode == PublishCollisionMode.REPLACE_WITH_BACKUP;
        if (replace && !require(sender, REPLACE, "preview a replacement")) {
            return true;
        }
        plugin.query(sender, PUBLISH, replace ? REPLACE : null, exporter -> {
            String name = request.stagedFilename();
            DraftReview draft = exporter.reviewDraft(name);
            PublicationPlan plan = exporter.publicationPreview(name, mode);
            if (!plan.expectedFingerprint().equals(draft.actualFingerprint())) {
                throw new BookExportException("Draft changed during preview. Review it again.");
            }
            return new PublishPreview(plan, DraftVersion.from(draft), MarkupWarnings.scan(draft, exporter.settings()));
        }, result -> {
            PublicationPlan plan = result.plan();
            String file = plan.stagedPath().getFileName().toString();
            sender.sendMessage(Messages.header("Publication preview (no changes)"));
            sender.sendMessage(Messages.info("Proposed filename", plan.publishedPath().getFileName().toString()));
            sender.sendMessage(Messages.info("Backup", replace ? plan.backupPath().getFileName().toString() : "none"));
            sender.sendMessage(Messages.info("Archive", plan.archivePath().getFileName().toString()));
            showWarnings(sender, result.markup());
            sender.sendMessage(Messages.suggest("[Publish]", DraftAction.suggest("admin publish", file, result.version())
                    + " " + (replace ? "replace" : mode.key()), "Recheck before submitting. Generated names may change."));
        });
        return true;
    }

    private record PublishPreview(PublicationPlan plan, DraftVersion version, MarkupWarnings markup) { }

    private boolean restore(CommandSender sender, String[] args) {
        if (!require(sender, PUBLISH, "stage a restoration")
                || !require(sender, REPLACE, "stage a restoration")) {
            return true;
        }
        FileScope scope = args.length >= 4 ? FileScope.parse(args[2]).orElse(null) : null;
        String filename = join(args, 3);
        if ((scope != FileScope.ARCHIVE && scope != FileScope.BACKUPS) || filename == null) {
            return usageError(sender, "Usage: /bookexport admin restore <archive|backups> <filename>");
        }
        DraftManifest.Actor actor = actor(sender);
        plugin.change(sender, PUBLISH, REPLACE, exporter -> DraftRestore.stage(exporter, scope, filename, actor), result -> {
            plugin.clearLastFailure();
            String name = result.path().getFileName().toString();
            sender.sendMessage(Messages.success("Staged restore " + name
                    + ". Review and approve it, then publish with explicit replace. The live file is unchanged."));
            sender.sendMessage(Messages.copyableInfo("Staged SHA-256", result.sha256()));
            if (sender.hasPermission(REVIEW)) {
                sender.sendMessage(Messages.command("/bookexport admin review " + name, "review the verified copy"));
            }
        });
        return true;
    }

    private boolean showInfo(CommandSender sender) {
        if (!require(sender, INFO, "view plugin information")) {
            return true;
        }
        BuildInfo build = plugin.buildInfo();
        BookExportInfo info = new BookExportInfo(
                build.version(),
                build.buildNumber(),
                build.paperTarget(),
                build.paperApiVersion(),
                build.paperBuild(),
                build.paperChannel(),
                build.javaTarget(),
                plugin.settings().workflowMode().key(),
                plugin.getServer().getVersion(),
                build.docsUrl(),
                build.sourceUrl()
        );
        for (var message : info.messages(
                sender.hasPermission(HELP),
                canStage(sender),
                sender.hasPermission(CUSTOM_TITLE),
                sender.hasPermission(LIST_STAGED)
        )) {
            sender.sendMessage(message);
        }
        return true;
    }

    private static String titleHint(CommandSender sender) {
        return sender.hasPermission(CUSTOM_TITLE) ? " [title]" : "";
    }

    private static String modesHint(CommandSender sender) {
        return sender.hasPermission(REPLACE) ? "[fail|unique|replace]" : "[fail|unique]";
    }

    private boolean helpTopic(CommandSender sender, String[] args) {
        if (!require(sender, HELP, "view help")) {
            return true;
        }
        String topic = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)).trim().toLowerCase(Locale.ROOT);
        String title = titleHint(sender);
        String mode = plugin.settings().workflowMode() == WorkflowMode.STAGED
                ? "stages for review" : "writes directly to the live destination";
        String command = "/bookexport " + topic;
        String description;
        String permission;
        switch (topic) {
            case "stage", "preview", "mine", "revise" -> {
                permission = authorPermission(sender);
                command += switch (topic) {
                    case "mine" -> " [page]";
                    case "revise" -> " <staged-file>";
                    default -> " [--offhand]" + title;
                };
                description = switch (topic) {
                    case "mine" -> "Only drafts staged by your server UUID are shown. Click a filename to copy it.";
                    case "revise" -> "Hold the updated book. Your old draft is preserved and the new version needs review.";
                    case "preview" -> "Check the proposed staging name, size and CMI markup without saving.";
                    default -> "Hold a signed book in your main hand. This always stages for review.";
                };
            }
            case "export" -> {
                permission = EXPORT;
                command += " [--offhand]" + title;
                description = "Uses your signed title by default. This server " + mode + ".";
            }
            case "list", "admin list" -> {
                if (scopeOptions(sender).isEmpty()) {
                    return usageError(sender, "No list scopes available.");
                }
                showListHelp(sender);
                return true;
            }
            case "admin inbox", "inbox" -> {
                permission = LIST_STAGED;
                command = "/bookexport admin inbox [filter] [page]";
                description = "Available filters include " + String.join(", ", FILTERS) + ".";
            }
            case "admin review", "review", "admin revisions", "revisions" -> {
                permission = REVIEW;
                command = "/bookexport admin " + topic.replace("admin ", "") + " <staged-file>";
                description = "Inspect metadata and checksums or revision statistics. Read the actual text separately.";
            }
            case "admin approve", "approve", "admin changes", "changes" -> {
                permission = APPROVE;
                command = "/bookexport admin " + topic.replace("admin ", "") + " <staged-file>";
                description = "Review the current file first. A changed revision requires a fresh review.";
            }
            case "admin publish", "publish", "admin preview" -> {
                permission = PUBLISH;
                command = "/bookexport admin " + topic.replace("admin ", "") + " <staged-file> " + modesHint(sender);
                description = "Preview first. The fail mode stops at a collision. Unique picks a free name."
                        + (sender.hasPermission(REPLACE) ? " Replace backs up the old file." : "");
            }
            case "admin discard", "discard", "admin prune", "prune" -> {
                boolean prune = topic.endsWith("prune");
                permission = prune ? PRUNE : DISCARD;
                command = "/bookexport admin " + (prune ? "prune <manifest-id>" : "discard <staged-file>");
                description = "Preview the retained copy. Confirm within two minutes to remove the active files.";
            }
            case "admin restore", "restore" -> {
                if (!sender.hasPermission(REPLACE)) {
                    return usageError(sender, "This help topic is unavailable.");
                }
                permission = PUBLISH;
                command = "/bookexport admin restore <archive|backups> <file>";
                description = "Stage a verified copy, approve it and explicitly publish with replace.";
            }
            case "admin validate", "validate", "reload", "admin reload" -> {
                permission = RELOAD;
                command = "/bookexport admin " + topic.replace("admin ", "");
                description = "Validate checks paths without writing. Reload applies a validated configuration.";
            }
            case "admin history", "history", "admin recovery", "recovery" -> {
                boolean history = topic.endsWith("history");
                permission = history ? HISTORY : RECOVERY;
                command = "/bookexport admin " + (history ? "history" : "recovery list") + " [page]";
                description = history ? "Filter by player=<server UUID>, since=YYYY-MM-DD, until=YYYY-MM-DD or outcome=<state>."
                        : "Use Show with the complete ID to inspect a record. This is read-only.";
            }
            case "status", "admin", "admin status" -> {
                if (topic.equals("admin") && hasAnyAdminPermission(sender)) {
                    return showHelp(sender);
                }
                permission = STATUS;
                description = "Check configuration, paths, draft health and recovery counts.";
            }
            case "debug", "admin debug" -> {
                List<String> sections = debugOptions(sender);
                if (sections.isEmpty()) return usageError(sender, "This help topic is unavailable.");
                permission = DEBUG + sections.getFirst();
                command += " [" + String.join("|", sections) + "]";
                description = "Inspect diagnostic metadata without logging page content.";
            }
            case "info", "version" -> {
                permission = INFO;
                description = "Show version, compatibility and documentation links.";
            }
            case "help", "?" -> {
                return showHelp(sender);
            }
            default -> {
                return usageError(sender, "Unknown help topic. Use /bookexport help.");
            }
        }
        if (!sender.hasPermission(permission)) {
            return usageError(sender, "This help topic is unavailable.");
        }
        sender.sendMessage(Messages.command(command, description));
        if (!title.isEmpty() && List.of("stage", "preview", "export").contains(topic)) {
            sender.sendMessage(Messages.command("/bookexport " + topic + " Server Rules",
                    "example for a book and quill or a custom title"));
        }
        return true;
    }

    private boolean showHelp(CommandSender sender) {
        if (!require(sender, HELP, "view help")) return true;
        return showHelp(sender, plugin.settings().workflowMode());
    }

    static boolean showHelp(CommandSender sender, WorkflowMode workflow) {
        if (!sender.hasPermission(HELP)) return true;
        sender.sendMessage(Messages.header("BookExport commands"));
        if (sender.hasPermission(EXPORT)) {
            String normalAction = workflow == WorkflowMode.STAGED
                    ? "stage the held book for review"
                    : "export the held book directly (compatibility mode)";
            sender.sendMessage(Messages.command("/bookexport", normalAction));
            sender.sendMessage(Messages.command("/bookexport export" + titleHint(sender), normalAction));
        }
        if (canStage(sender)) {
            sender.sendMessage(Messages.command("/bookexport stage" + titleHint(sender), "always create a staged draft"));
            sender.sendMessage(Messages.command("/bookexport preview" + titleHint(sender), "check staging without writing"));
            sender.sendMessage(Messages.command("/bookexport mine [page]", "see your staged drafts and their status"));
            sender.sendMessage(Messages.command("/bookexport revise <staged-file>", "submit a new version of your draft"));
        }
        if (sender.hasPermission(INFO)) {
            sender.sendMessage(Messages.command(
                    "/bookexport info",
                    "show generated version, build, and compatibility metadata"
            ));
            sender.sendMessage(Messages.command("/bookexport version", "alias for plugin information"));
        }
        sender.sendMessage(Messages.command("/bookexport help [command]", "show permitted commands or examples"));
        showListHelp(sender);
        if (sender.hasPermission(LIST_STAGED)) {
            sender.sendMessage(Messages.command("/bookexport admin inbox [filter] [page]", "filter drafts by review state"));
        }
        if (sender.hasPermission(REVIEW)) {
            sender.sendMessage(Messages.command("/bookexport admin revisions <staged-file>", "compare revision sizes"));
        }
        if (sender.hasPermission(PUBLISH)) {
            sender.sendMessage(Messages.command("/bookexport admin preview <staged-file> [mode]", "check publication without changes"));
            if (sender.hasPermission(REPLACE)) {
                sender.sendMessage(Messages.command("/bookexport admin restore <archive|backups> <file>",
                        "stage verified history for approval and backed-up replacement"));
            }
        }
        if (sender.hasPermission(DISCARD)) {
            sender.sendMessage(Messages.command("/bookexport admin discard <staged-file>", "preview draft removal"));
        }
        if (sender.hasPermission(PRUNE)) {
            sender.sendMessage(Messages.command("/bookexport admin prune <manifest-id>", "preview history retention"));
        }
        if (sender.hasPermission(RELOAD)) {
            sender.sendMessage(Messages.command("/bookexport admin validate", "check config.yml without applying it"));
        }
        if (sender.hasPermission(REVIEW)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin review <staged-file>",
                    "show content-free manifest and checksum integrity"
            ));
        }
        if (sender.hasPermission(APPROVE)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin approve <staged-file>",
                    "approve the current exact draft bytes"
            ));
            sender.sendMessage(Messages.command(
                    "/bookexport admin changes <staged-file>",
                    "request changes and block publication until approval"
            ));
        }
        if (sender.hasPermission(PUBLISH)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin publish <staged-file> " + modesHint(sender),
                    "publish a checksum-verified draft; replace needs extra permission"
            ));
        }
        if (sender.hasPermission(HISTORY)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin history [page]",
                    "filter by player UUID, UTC date or outcome"
            ));
            sender.sendMessage(Messages.command(
                    "/bookexport admin history show <manifest-id>",
                    "show one stable manifest record"
            ));
        }
        if (sender.hasPermission(RECOVERY)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin recovery [list [page]|show <transaction-id>]",
                    "inspect interrupted publication state without changing files"
            ));
        }
        if (sender.hasPermission(STATUS)) {
            sender.sendMessage(Messages.command("/bookexport admin", "show workflow and directory status"));
            sender.sendMessage(Messages.command("/bookexport status", "alias for admin status"));
        }
        if (sender.hasPermission(RELOAD)) {
            sender.sendMessage(Messages.command("/bookexport reload", "reload and validate config.yml"));
        }
        if (!debugOptions(sender).isEmpty()) {
            sender.sendMessage(Messages.command(
                    "/bookexport debug [" + String.join("|", debugOptions(sender)) + "]",
                    "show read-only diagnostics"
            ));
        }
        return true;
    }

    private static void showListHelp(CommandSender sender) {
        if (sender.hasPermission(LIST_PUBLISHED)) {
            sender.sendMessage(Messages.command("/bookexport list [page]", "list published CMI text files"));
        }
        for (FileScope scope : List.of(FileScope.STAGED, FileScope.ARCHIVE, FileScope.BACKUPS)) {
            if (sender.hasPermission(permissionForScope(scope))) {
                sender.sendMessage(Messages.command(
                        "/bookexport list " + scope.key() + " [page]",
                        "list " + scope.displayName()
                ));
            }
        }
    }

    private boolean admin(CommandSender sender, String[] args) {
        if (args.length == 1) {
            return showAdminStatus(sender);
        }
        if (args[1].equalsIgnoreCase("status")) {
            return args.length == 2
                    ? showAdminStatus(sender)
                    : usageError(sender, "Usage: /bookexport admin status");
        }

        return switch (args[1].toLowerCase(Locale.ROOT)) {
            case "list" -> list(sender, args, 2);
            case "review" -> review(sender, args);
            case "revisions" -> revisions(sender, args);
            case "inbox" -> drafts(sender, args, false);
            case "preview" -> publicationPreview(sender, args);
            case "restore" -> restore(sender, args);
            case "discard", "prune" -> retention(sender, args);
            case "validate" -> validate(sender, args);
            case "approve" -> approve(sender, args);
            case "changes" -> requestChanges(sender, args);
            case "publish" -> publish(sender, args);
            case "history" -> history(sender, args);
            case "recovery" -> recovery(sender, args);
            case "reload" -> args.length == 2
                    ? reload(sender)
                    : usageError(sender, "Usage: /bookexport admin reload");
            case "debug" -> debug(sender, args, 2);
            default -> {
                sender.sendMessage(plugin.error(
                        "Usage: /bookexport admin "
                                + "[status|list|inbox|review|revisions|approve|changes|preview|publish|restore|discard|prune|history|recovery|validate|reload|debug]"
                ));
                yield true;
            }
        };
    }

    private boolean showAdminStatus(CommandSender sender) {
        if (!require(sender, STATUS, "view admin status")) {
            return true;
        }
        plugin.query(sender, STATUS, WorkflowStatus::inspect, status -> sendAdminStatus(sender, status));
        return true;
    }

    private String label(String key) {
        return plugin.settings().policy().translate(key);
    }

    private void sendAdminStatus(CommandSender sender, WorkflowStatus status) {
        ExportSettings settings = plugin.settings();
        sender.sendMessage(Messages.header(label("BookExport admin status")));
        sender.sendMessage(Messages.info(label("Version"), plugin.buildInfo().version()));
        sender.sendMessage(Messages.info(label("Build"), plugin.buildInfo().buildNumber()));
        sender.sendMessage(Messages.info(label("Artifact"), plugin.buildInfo().artifactFileName()));
        sender.sendMessage(Messages.info(label("Java target"), plugin.buildInfo().javaTarget()));
        sender.sendMessage(Messages.info(
                label("Paper target"),
                plugin.buildInfo().paperTarget() + ' ' + plugin.buildInfo().paperChannel().toLowerCase(Locale.ROOT)
                        + " build " + plugin.buildInfo().paperBuild()
        ));
        sender.sendMessage(Messages.info(label("Paper API"), plugin.buildInfo().paperApiVersion()));
        sender.sendMessage(Messages.info(label("Config"), settings.configVersion()
                + (settings.directCompatibilityMode() ? " (direct compatibility mode)" : " (current)")));
        sender.sendMessage(Messages.info(label("Workflow mode"), settings.workflowMode().key()));
        sender.sendMessage(Messages.info(label("Publish collision default"), settings.publishCollisionMode().key()));
        showWorkflowHealth(sender, status);
        sender.sendMessage(Messages.info(label("Output profile"), settings.colorMode().name().toLowerCase(Locale.ROOT)));
        sender.sendMessage(Messages.info(label("Pagination"), settings.pagination()
                ? settings.paginationMarkup() + " (first-page=" + settings.paginationOnFirstPage() + ')'
                : label("disabled")));
        sender.sendMessage(Messages.info(label("Metadata"), Boolean.toString(settings.includeBookMetadata())));
        sender.sendMessage(Messages.info(label("Debug logging"), Boolean.toString(settings.debugLogging())));
        sender.sendMessage(Messages.info(label("Last failure"), plugin.settings().policy().error(plugin.lastFailure())));
        sender.sendMessage(Messages.info(label("Approval policy"), plugin.settings().strictApproval()
                ? label("explicit approval required") : label("implicit publisher approval allowed")));
        OutputPolicy options = settings.policy().output();
        sender.sendMessage(Messages.info(label("Retention days"), Integer.toString(options.retentionDays())));
        sender.sendMessage(Messages.info(label("Restricted markup"), Boolean.toString(options.restrictMarkup())));
        sender.sendMessage(Messages.info(label("Component copies"), Boolean.toString(options.componentSidecar())));
        sender.sendMessage(Messages.info(label("CMI refresh"), Boolean.toString(options.requestRefresh())));
        showAdminShortcuts(sender);
    }

    private void showWorkflowHealth(CommandSender sender, WorkflowStatus status) {
        for (FileScope scope : FileScope.values()) {
            sender.sendMessage(Messages.info(label(capitalize(scope.key())), status.directories().get(scope)));
        }
        sender.sendMessage(Messages.info(label("Transactions"), status.transactions()));
        ManifestHealth health = status.manifests();
        if (health != null) {
            sender.sendMessage(Messages.info(
                    label("Draft manifests"),
                    health.managed() + " managed (" + health.unreviewed() + " unreviewed, "
                            + health.approved() + " approved, " + health.changesRequested()
                            + " changes-requested), " + health.untracked() + " legacy untracked"
            ));
            sender.sendMessage(Messages.info(
                    label("Manifest integrity"),
                    health.modified() + " modified, " + health.orphanSidecars() + " orphan sidecar(s), "
                            + health.creationMarkers() + " incomplete-creation marker(s), "
                            + health.errors() + " error(s)"
            ));
            sender.sendMessage(Messages.info(
                    label("Manifest outcomes"),
                    health.publicationPending() + " archive-pending, "
                            + (health.historyAvailable()
                            ? health.publishedHistory() + " finalized"
                            : "history unavailable")
            ));
        } else {
            sender.sendMessage(Messages.warning("Manifest health is unavailable: " + status.manifestError()));
        }
        PublicationRecoveryReport report = status.recovery();
        if (report.entries().isEmpty()) {
            sender.sendMessage(Messages.info(label("Recovery journal"), label("clear")));
            return;
        }
        sender.sendMessage(Messages.info(
                label("Recovery journal"),
                report.entries().size() + " record(s): "
                        + report.infoCount() + " info, "
                        + report.warningCount() + " warning, "
                        + report.criticalCount() + " critical; publication "
                        + (report.hasGlobalBlocker() ? "globally blocked" : "scoped blocking active")
        ));
    }

    private void showAdminShortcuts(CommandSender sender) {
        if (sender.hasPermission(LIST_PUBLISHED)) {
            sender.sendMessage(Messages.command("/bookexport admin list", "list published files"));
        }
        if (sender.hasPermission(LIST_STAGED)) {
            sender.sendMessage(Messages.command("/bookexport admin list staged", "review staged drafts"));
        }
        if (sender.hasPermission(REVIEW)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin review <staged-file>",
                    "verify manifest metadata and current checksum"
            ));
        }
        if (sender.hasPermission(APPROVE)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin approve <staged-file>",
                    "approve current bytes or use changes to request revision"
            ));
        }
        if (sender.hasPermission(PUBLISH)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin publish <staged-file>",
                    "publish using the configured collision policy"
            ));
        }
        if (sender.hasPermission(HISTORY)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin history",
                    "browse content-free review and publication records"
            ));
        }
        if (sender.hasPermission(RECOVERY)) {
            sender.sendMessage(Messages.command(
                    "/bookexport admin recovery",
                    "inspect the read-only publication recovery journal"
            ));
        }
        if (sender.hasPermission(RELOAD)) {
            sender.sendMessage(Messages.command("/bookexport admin reload", "reload configuration"));
        }
        if (sender.hasPermission(DEBUG + "workflow")) {
            sender.sendMessage(Messages.command("/bookexport admin debug workflow", "workflow diagnostics"));
        }
    }

    private boolean list(CommandSender sender, String[] args, int firstArgument) {
        ListCommandRequest request;
        try {
            request = ListCommandRequest.parse(args, firstArgument);
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(plugin.error(exception.getMessage()));
            return true;
        }

        String permission = permissionForScope(request.scope());
        if (!require(sender, permission, "list " + request.scope().displayName())) {
            return true;
        }

        plugin.query(sender, permission, exporter -> exporter.listing(request), listing -> {
            if (listing.files().isEmpty()) {
                sender.sendMessage(Messages.info(capitalize(request.scope().key()), "No .txt files found"));
                return;
            }

            ListPage listPage = listing.page();
            sender.sendMessage(Messages.header(
                    "BookExport " + request.scope().displayName()
                            + " (page " + listPage.page() + '/' + listPage.pageCount() + ')'
            ));
            for (String file : listing.files()) {
                if (request.scope() == FileScope.STAGED) {
                    sendStaffRow(sender, listing, file);
                } else {
                    sender.sendMessage(Messages.fileEntry(file, request.scope()));
                }
            }
            if (listPage.pageCount() > 1) {
                sender.sendMessage(Messages.listNavigation(listPage, request.scope()));
            }
        });
        return true;
    }

    private boolean review(CommandSender sender, String[] args) {
        if (!require(sender, REVIEW, "review staged draft metadata")) {
            return true;
        }
        String filename = joinedFilename(sender, args, 2, "Usage: /bookexport admin review <staged-file>");
        if (filename == null) {
            return true;
        }

        plugin.query(sender, REVIEW, exporter -> {
            DraftReview review = exporter.reviewDraft(filename);
            boolean superseded = review.tracked() && exporter.superseded(review.manifest().draftId());
            return new Inspection(review, superseded, MarkupWarnings.scan(review, exporter.settings()));
        }, inspection -> {
            DraftReview review = inspection.review();
            String file = review.draftPath().getFileName().toString();
            DraftVersion version = DraftVersion.from(review);
            selections.remember(reviewerKey(sender), file, version);
            showDraftReview(sender, review);
            showWarnings(sender, inspection.markup());
            sendStaffActions(sender, file, inspection.superseded() ? DraftListStatus.SUPERSEDED
                    : DraftListStatus.from(review), version);
        });
        return true;
    }

    private record Inspection(DraftReview review, boolean superseded, MarkupWarnings markup) { }

    private boolean approve(CommandSender sender, String[] args) {
        if (!require(sender, APPROVE, "approve staged draft bytes")) {
            return true;
        }
        DraftAction action = DraftAction.parse(args, 2);
        String filename = joinedFilename(sender, action.arguments(), 2, "Usage: /bookexport admin approve <staged-file>");
        if (filename == null) {
            return true;
        }

        DraftManifest.Actor reviewer = actor(sender);
        DraftVersion expected = selections.expected(reviewerKey(sender), filename, action.expected());
        plugin.change(sender, APPROVE, null, exporter -> exporter.approveDraft(filename, reviewer, expected), review -> {
            selections.forget(reviewerKey(sender), filename);
            plugin.clearLastFailure();
            ContentFingerprint fingerprint = review.manifest().reviewDecision().fingerprint();
            sender.sendMessage(Messages.success("Approved " + review.draftPath().getFileName()
                    + " at SHA-256 " + shortChecksum(fingerprint.sha256())
                    + ". Later byte changes invalidate this approval."));
            if (sender.hasPermission(REVIEW)) {
                sender.sendMessage(Messages.command(
                        "/bookexport admin review " + review.draftPath().getFileName(),
                        "show the recorded approval and full checksum"
                ));
            }
        });
        return true;
    }

    private boolean requestChanges(CommandSender sender, String[] args) {
        if (!require(sender, APPROVE, "request changes to staged drafts")) {
            return true;
        }
        DraftAction action = DraftAction.parse(args, 2);
        String filename = joinedFilename(sender, action.arguments(), 2, "Usage: /bookexport admin changes <staged-file>");
        if (filename == null) {
            return true;
        }

        DraftManifest.Actor reviewer = actor(sender);
        DraftVersion expected = selections.expected(reviewerKey(sender), filename, action.expected());
        plugin.change(sender, APPROVE, null, exporter -> exporter.requestChanges(filename, reviewer, expected), review -> {
            selections.forget(reviewerKey(sender), filename);
            plugin.clearLastFailure();
            sender.sendMessage(Messages.success("Marked " + review.draftPath().getFileName()
                    + " as changes requested. Publication is blocked until its current bytes are approved."));
            if (sender.hasPermission(REVIEW)) {
                sender.sendMessage(Messages.command(
                        "/bookexport admin review " + review.draftPath().getFileName(),
                        "show the content-free review decision"
                ));
            }
        });
        return true;
    }

    private boolean retention(CommandSender sender, String[] args) {
        boolean prune = args[1].equalsIgnoreCase("prune");
        String permission = prune ? PRUNE : DISCARD;
        if (!require(sender, permission, "manage retained files")) return true;
        String action = prune ? "prune" : "discard";
        String usage = "Usage: /bookexport admin " + action + (prune ? " <manifest-id>" : " <staged-file>");
        if (args.length < 3) return usageError(sender, usage);
        DraftManifest.Actor staff = actor(sender);
        if (args[2].equalsIgnoreCase("--confirm")) {
            if (args.length != 4) return usageError(sender, usage);
            UUID token;
            try {
                token = HistoryCommandRequest.requireCanonicalUuid(args[3]);
            } catch (IllegalArgumentException ex) {
                return usageError(sender, "Invalid confirmation. Preview this action again.");
            }
            plugin.change(sender, permission, null, exporter -> exporter.retention().confirm(prune, token, staff),
                    id -> sender.sendMessage(Messages.success("Files retained in .bookexport-retained-" + id
                            + ". The published file was not changed.")));
        } else {
            if (prune && args.length != 3) return usageError(sender, usage);
            String target = prune ? HistoryCommandRequest.requireCanonicalUuid(args[2]).toString() : join(args, 2);
            if (target == null) return usageError(sender, usage);
            plugin.query(sender, permission, exporter -> exporter.retention().preview(prune, target, staff), plan -> {
                sender.sendMessage(Messages.warning("Preview only. " + plan.filename() + " and related files ("
                        + plan.files() + " files, " + plan.bytes() + " bytes) will move to retained storage."));
                sender.sendMessage(Messages.copyableInfo("Manifest ID", plan.id().toString()));
                sender.sendMessage(Messages.suggest("[Confirm " + action + "]",
                        "/bookexport admin " + action + " --confirm " + plan.token(),
                        "Confirm within two minutes. Published text stays unchanged."));
                if (!(sender instanceof Player)) {
                    sender.sendMessage(Messages.info("Confirm", "/bookexport admin " + action + " --confirm " + plan.token()));
                }
            });
        }
        return true;
    }

    private boolean history(CommandSender sender, String[] args) {
        if (!require(sender, HISTORY, "view manifest history")) {
            return true;
        }
        HistoryCommandRequest request;
        try {
            request = HistoryCommandRequest.parse(args, 2);
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(plugin.error(exception.getMessage()));
            return true;
        }

        if (request.isShow()) {
            plugin.query(sender, HISTORY, exporter -> exporter.manifestHistory(request.manifestId()),
                    manifest -> showManifest(sender, manifest, null, null, "BookExport manifest history"));
            return true;
        }

        plugin.query(sender, HISTORY, exporter -> exporter.manifestHistory().stream()
                .filter(request::matches).toList(), manifests -> {
            if (manifests.isEmpty()) {
                sender.sendMessage(Messages.info(label("History"), label("No manifest records found")));
                return;
            }

            ListPage page = ListPage.calculate(
                    manifests.size(),
                    request.page(),
                    plugin.settings().listPageSize()
            );
            sender.sendMessage(Messages.header(
                    label("BookExport manifest history") + " (" + label("page") + " " + page.page() + '/' + page.pageCount() + ')'
            ));
            for (DraftManifest manifest : manifests.subList(page.fromIndex(), page.toIndex())) {
                sender.sendMessage(Messages.historyEntry(manifest, sender instanceof Player));
            }
            if (page.pageCount() > 1) {
                sender.sendMessage(Messages.historyNavigation(page, request.filters()));
            }
        });
        return true;
    }

    private boolean recovery(CommandSender sender, String[] args) {
        if (!require(sender, RECOVERY, "inspect publication recovery metadata")) {
            return true;
        }
        RecoveryCommandRequest request;
        try {
            request = RecoveryCommandRequest.parse(args, 2);
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(plugin.error(exception.getMessage()));
            return true;
        }

        plugin.query(sender, RECOVERY, BookExporter::recoveryReport, report -> sendRecovery(sender, request, report));
        return true;
    }

    private void sendRecovery(CommandSender sender, RecoveryCommandRequest request, PublicationRecoveryReport report) {
        if (request.isShow()) {
            PublicationRecoveryEntry entry = report.find(request.transactionId()).orElse(null);
            if (entry == null) {
                sender.sendMessage(plugin.error(
                        "No unique recovery journal uses transaction ID " + request.transactionId() + '.'
                ));
                return;
            }
            showRecoveryEntry(sender, entry);
            return;
        }

        if (report.entries().isEmpty()) {
            sender.sendMessage(Messages.info("Recovery journal", "clear; no transaction records found"));
            return;
        }
        ListPage page = ListPage.calculate(
                report.entries().size(),
                request.page(),
                plugin.settings().listPageSize()
        );
        sender.sendMessage(Messages.header(
                "BookExport publication recovery (page " + page.page() + '/' + page.pageCount() + ')'
        ));
        for (PublicationRecoveryEntry entry : report.entries().subList(page.fromIndex(), page.toIndex())) {
            sender.sendMessage(Messages.recoveryEntry(entry, sender instanceof Player));
        }
        if (page.pageCount() > 1) {
            sender.sendMessage(Messages.recoveryNavigation(page));
        }
        sender.sendMessage(Messages.warning(
                "Read-only report: no recovery, retry, rollback, deletion, publication, or CMI reload was attempted."
        ));
    }

    private void showRecoveryEntry(CommandSender sender, PublicationRecoveryEntry entry) {
        sender.sendMessage(Messages.header("BookExport publication recovery detail"));
        UUID transactionId = entry.transactionId();
        if (transactionId != null) {
            sender.sendMessage(Messages.copyableInfo("Transaction ID", transactionId.toString()));
        }
        sender.sendMessage(Messages.info("Assessment", recoveryKey(entry.assessment())));
        sender.sendMessage(Messages.info("Severity", entry.severity().name().toLowerCase(Locale.ROOT)));
        if (!entry.metadataAvailable()) {
            sender.sendMessage(Messages.warning(
                    "Journal metadata is unreadable or ambiguous; preserve all related files for manual review."
            ));
            sender.sendMessage(Messages.warning(
                    "No files were changed. Do not retry publication until this transaction is reconciled."
            ));
            return;
        }

        PublicationTransaction transaction = entry.transaction();
        sender.sendMessage(Messages.info("Journal state", transaction.state().key()));
        sender.sendMessage(Messages.info("Journal revision", Long.toString(transaction.revision())));
        sender.sendMessage(Messages.info("Created UTC", transaction.createdAt().toString()));
        sender.sendMessage(Messages.info("Updated UTC", transaction.updatedAt().toString()));
        sender.sendMessage(Messages.copyableInfo("Draft ID", transaction.draftId().toString()));
        sender.sendMessage(Messages.info(
                "Approved manifest revision",
                Long.toString(transaction.approvedManifestRevision())
        ));
        sender.sendMessage(Messages.info("Publisher", formatActor(transaction.publisher())));
        sender.sendMessage(Messages.info("Collision mode", transaction.collisionMode().key()));
        sender.sendMessage(Messages.info("Intended filename", transaction.intendedFilename()));
        sender.sendMessage(Messages.info("Staged filename", transaction.stagedFilename()));
        sender.sendMessage(Messages.info("Published filename", transaction.publishedFilename()));
        sender.sendMessage(Messages.info("Archive filename", transaction.archiveFilename()));
        sender.sendMessage(Messages.info(
                "Backup filename",
                transaction.backupFilename() == null ? "none" : transaction.backupFilename()
        ));
        sender.sendMessage(Messages.info(
                "Approved UTF-8 bytes",
                Long.toString(transaction.approvedFingerprint().utf8Bytes())
        ));
        sender.sendMessage(Messages.copyableInfo(
                "Approved SHA-256",
                transaction.approvedFingerprint().sha256()
        ));
        if (transaction.replacedFingerprint() != null) {
            sender.sendMessage(Messages.info(
                    "Replaced UTF-8 bytes",
                    Long.toString(transaction.replacedFingerprint().utf8Bytes())
            ));
            sender.sendMessage(Messages.copyableInfo(
                    "Replaced SHA-256",
                    transaction.replacedFingerprint().sha256()
            ));
        }
        sender.sendMessage(Messages.info("Staged artifact", observationKey(entry.stagedArtifact())));
        sender.sendMessage(Messages.info("Published artifact", observationKey(entry.publishedArtifact())));
        sender.sendMessage(Messages.info("Archive artifact", observationKey(entry.archiveArtifact())));
        sender.sendMessage(Messages.info("Backup artifact", observationKey(entry.backupArtifact())));
        sender.sendMessage(Messages.info(
                "Manifest observation",
                recoveryKey(entry.manifestObservation())
        ));
        sender.sendMessage(Messages.warning(
                "No files were changed. Do not retry publication until this transaction is reconciled."
        ));
    }

    private void showDraftReview(CommandSender sender, DraftReview review) {
        DraftManifest manifest = review.manifest();
        if (manifest == null) {
            sender.sendMessage(Messages.header(label("BookExport draft review")));
            sender.sendMessage(Messages.info("Filename", review.draftPath().getFileName().toString()));
            sender.sendMessage(Messages.info("Integrity", "legacy-untracked"));
            sender.sendMessage(Messages.info("Manifest", "none; source metadata is unknown"));
            sender.sendMessage(Messages.info(
                    "Current UTF-8 bytes",
                    Long.toString(review.actualFingerprint().utf8Bytes())
            ));
            sender.sendMessage(Messages.copyableInfo(
                    "Current SHA-256",
                    review.actualFingerprint().sha256()
            ));
            sender.sendMessage(Messages.warning(
                    plugin.settings().strictApproval() ? "Explicit approval is required to adopt this legacy draft."
                            : "Explicit approval adopts this legacy draft. Publication can record implicit approval."
            ));
            return;
        }
        showManifest(
                sender,
                manifest,
                review.actualFingerprint(),
                review.integrity(),
                "BookExport draft review"
        );
    }

    private void showManifest(
            CommandSender sender,
            DraftManifest manifest,
            ContentFingerprint actualFingerprint,
            DraftIntegrity integrity,
            String heading
    ) {
        sender.sendMessage(Messages.header(label(heading)));
        sender.sendMessage(Messages.copyableInfo("Manifest ID", manifest.draftId().toString()));
        sender.sendMessage(Messages.info("Revision", Long.toString(manifest.revision())));
        sender.sendMessage(Messages.info("Origin", manifest.origin().key()));
        sender.sendMessage(Messages.info("Review status", manifest.reviewStatus().key()));
        sender.sendMessage(Messages.info("Publication status", manifest.publicationStatus().key()));
        sender.sendMessage(Messages.info("Intended filename", manifest.intendedFilename()));
        sender.sendMessage(Messages.info("Staged filename", manifest.stagedFilename()));
        sender.sendMessage(Messages.info("Stager", formatActor(manifest.createdBy())));
        sender.sendMessage(Messages.info(
                "Book author",
                manifest.bookAuthor().isBlank() ? "unknown" : displayMetadata(manifest.bookAuthor())
        ));
        sender.sendMessage(Messages.info("Created UTC", manifest.createdAt().toString()));
        sender.sendMessage(Messages.info("Source pages", knownNumber(manifest.sourcePages())));
        sender.sendMessage(Messages.info("Source UTF-16 units", knownNumber(manifest.sourceUtf16Units())));
        sender.sendMessage(Messages.info(
                "Recorded UTF-8 bytes",
                Long.toString(manifest.contentFingerprint().utf8Bytes())
        ));
        sender.sendMessage(Messages.copyableInfo(
                "Recorded SHA-256",
                manifest.contentFingerprint().sha256()
        ));

        if (integrity != null) {
            sender.sendMessage(Messages.info("Current integrity", integrityKey(integrity)));
        }
        if (actualFingerprint != null) {
            sender.sendMessage(Messages.info(
                    "Current UTF-8 bytes",
                    Long.toString(actualFingerprint.utf8Bytes())
            ));
            sender.sendMessage(Messages.copyableInfo("Current SHA-256", actualFingerprint.sha256()));
        }

        DraftManifest.ReviewDecision decision = manifest.reviewDecision();
        if (decision == null) {
            sender.sendMessage(Messages.info("Review decision", "none"));
        } else {
            sender.sendMessage(Messages.info(
                    "Reviewed by",
                    formatActor(decision.actor()) + (decision.implicit() ? " (implicit publisher approval)" : "")
            ));
            sender.sendMessage(Messages.info("Reviewed UTC", decision.at().toString()));
            sender.sendMessage(Messages.info(
                    "Reviewed UTF-8 bytes",
                    Long.toString(decision.fingerprint().utf8Bytes())
            ));
            sender.sendMessage(Messages.copyableInfo(
                    "Reviewed SHA-256",
                    decision.fingerprint().sha256()
            ));
        }

        DraftManifest.Publication publication = manifest.publication();
        if (publication != null) {
            sender.sendMessage(Messages.info("Publisher", formatActor(publication.actor())));
            sender.sendMessage(Messages.info("Published UTC", publication.at().toString()));
            sender.sendMessage(Messages.info("Collision mode", publication.collisionMode().key()));
            sender.sendMessage(Messages.info("Final filename", publication.publishedFilename()));
            sender.sendMessage(Messages.info(
                    "Final UTF-8 bytes",
                    Long.toString(manifest.effectiveFingerprint().utf8Bytes())
            ));
            sender.sendMessage(Messages.copyableInfo(
                    "Final SHA-256",
                    manifest.effectiveFingerprint().sha256()
            ));
            sender.sendMessage(Messages.info(
                    "Archive",
                    publication.archiveFilename() == null ? "pending" : publication.archiveFilename()
            ));
            sender.sendMessage(Messages.info(
                    "Backup",
                    publication.backupFilename() == null ? "none" : publication.backupFilename()
            ));
            if (publication.backupFingerprint() != null) {
                sender.sendMessage(Messages.copyableInfo(
                        "Backup SHA-256",
                        publication.backupFingerprint().sha256()
                ));
            }
            sender.sendMessage(Messages.info("Outcome", manifest.publicationStatus().key()));
        }
    }

    private void sendStaffRow(CommandSender sender, BookExporter.Listing listing, String file) {
        sendStaffActions(sender, file, listing.statuses().get(file), listing.versions().get(file));
    }

    private void sendStaffActions(CommandSender sender, String file, DraftListStatus status, DraftVersion version) {
        boolean publish = sender.hasPermission(PUBLISH)
                && (status != DraftListStatus.RESTORE_APPROVED || sender.hasPermission(REPLACE));
        sender.sendMessage(Messages.stagedFileEntry(file, status, sender.hasPermission(REVIEW),
                sender.hasPermission(APPROVE), publish, version, plugin.settings().strictApproval()));
    }

    private boolean publish(CommandSender sender, String[] args) {
        if (!require(sender, PUBLISH, "publish staged drafts")) {
            return true;
        }
        DraftAction action = DraftAction.parse(args, 2);
        PublishCommandRequest request;
        try {
            request = PublishCommandRequest.parse(action.arguments(), 2);
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(plugin.error(exception.getMessage()));
            return true;
        }

        PublishCollisionMode collisionMode = request.effectiveMode(plugin.settings().publishCollisionMode());
        if (collisionMode == PublishCollisionMode.REPLACE_WITH_BACKUP
                && !require(sender, REPLACE, "replace a published file with a verified backup")) {
            return true;
        }

        DraftManifest.Actor publisher = actor(sender);
        String extra = collisionMode == PublishCollisionMode.REPLACE_WITH_BACKUP ? REPLACE : null;
        DraftVersion expected = selections.expected(reviewerKey(sender), request.stagedFilename(), action.expected());
        plugin.change(sender, PUBLISH, extra, exporter -> {
            if (request.collisionModeOverride() == null && collisionMode == PublishCollisionMode.REPLACE_WITH_BACKUP) {
                DraftReview draft = exporter.reviewDraft(request.stagedFilename());
                if (draft.tracked() && draft.manifest().origin() == DraftOrigin.RESTORED) {
                    throw new BookExportException("Use explicit replace for a verified restore.");
                }
            }
            return exporter.publish(request.stagedFilename(), collisionMode, publisher, expected);
        }, result -> {
            selections.forget(reviewerKey(sender), request.stagedFilename());
            if (result.hasManifestWarning()) {
                plugin.recordFailure(result.manifestWarning());
            } else if (result.hasArchiveWarning()) {
                plugin.recordFailure(result.archiveWarning());
            } else {
                plugin.clearLastFailure();
            }
            sendPublishResult(sender, result);
        });
        return true;
    }

    private void sendPublishResult(CommandSender sender, PublishResult result) {
        String stagedName = result.stagedPath().getFileName().toString();
        String publishedName = result.publishedPath().getFileName().toString();
        if (!result.complete()) {
            sender.sendMessage(Messages.warning("The destination may already contain " + publishedName
                    + ". Publication needs recovery. Inspect the journal before retrying or reloading CMI."));
            if (result.replaced()) {
                sender.sendMessage(Messages.info("Backup", result.backupPath().getFileName().toString()));
            }
        } else if (result.replaced()) {
            sender.sendMessage(Messages.success("Replaced " + publishedName + " with reviewed draft "
                    + stagedName + ". Backup: " + result.backupPath().getFileName() + '.'));
        } else if (!stagedName.equals(publishedName)) {
            sender.sendMessage(Messages.success("Published " + stagedName + " as " + publishedName + '.'));
        } else {
            sender.sendMessage(Messages.success("Published " + publishedName + '.'));
        }

        if (result.archived()) {
            sender.sendMessage(Messages.info("Archive", result.archivedPath().getFileName().toString()));
        }
        if (result.hasArchiveWarning()) {
            sender.sendMessage(Messages.warning(result.archiveWarning()));
        }
        if (result.manifest() != null) {
            sender.sendMessage(Messages.copyableInfo(
                    "Manifest ID",
                    result.manifest().draftId().toString()
            ));
            sender.sendMessage(Messages.copyableInfo(
                    "Published SHA-256",
                    result.manifest().effectiveFingerprint().sha256()
            ));
            sender.sendMessage(Messages.info(
                    "Manifest outcome",
                    result.manifest().publicationStatus().key()
            ));
        }
        if (result.hasManifestWarning()) {
            sender.sendMessage(Messages.warning(result.manifestWarning()));
        }
        if (result.complete() && plugin.getServer().getPluginManager().isPluginEnabled("CMI")) {
            if (plugin.settings().policy().output().requestRefresh() && sender.hasPermission(REFRESH)
                    && plugin.settings().colorMode() == ColorMode.CMI) {
                try {
                    // One fixed, namespaced request. Never interpolate a title, actor, filename or config string.
                    if (plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), "cmi:cmi reload")) {
                        sender.sendMessage(Messages.info("CMI", "Refresh requested. Verify CustomText before announcing it."));
                        return;
                    }
                } catch (org.bukkit.command.CommandException exception) {
                    plugin.getLogger().warning("CMI refresh request failed. Check CMI manually. Do not republish.");
                }
            }
            sender.sendMessage(Messages.info("CMI", "Publication is complete. Run /cmi reload to load it"));
        }
    }

    private boolean reload(CommandSender sender) {
        if (!require(sender, RELOAD, "reload BookExport")) {
            return true;
        }
        plugin.reloadRuntimeSettings(sender, RELOAD);
        return true;
    }

    private boolean debug(CommandSender sender, String[] args, int detailIndex) {
        String detail = args.length > detailIndex ? args[detailIndex].toLowerCase(Locale.ROOT) : "runtime";
        if (!DEBUG_SECTIONS.contains(detail)) {
            return usageError(sender, "Use /bookexport help debug to see available diagnostics.");
        }
        if (!require(sender, DEBUG + detail, "view diagnostics")) return true;
        if (!detail.equals("preview") && args.length > detailIndex + 1) {
            return usageError(
                    sender,
                    "Usage: /bookexport debug [runtime|book|cmi|workflow|preview [title]]"
            );
        }
        return switch (detail) {
            case "runtime" -> showRuntimeDebug(sender);
            case "book" -> showBookDebug(sender);
            case "cmi" -> showCmiDebug(sender);
            case "workflow" -> showWorkflowDebug(sender);
            case "preview" -> preview(sender, join(args, detailIndex + 1));
            default -> {
                sender.sendMessage(plugin.error(
                        "Usage: /bookexport debug [runtime|book|cmi|workflow|preview [title]]"
                ));
                yield true;
            }
        };
    }

    private boolean showRuntimeDebug(CommandSender sender) {
        plugin.query(sender, DEBUG + "runtime", exporter -> WorkflowStatus.writable(exporter.settings().publishedDirectory()),
                writable -> sendRuntimeDebug(sender, writable));
        return true;
    }

    private void sendRuntimeDebug(CommandSender sender, boolean writable) {
        BuildInfo build = plugin.buildInfo();
        sender.sendMessage(Messages.header(label("BookExport runtime diagnostics")));
        sender.sendMessage(Messages.info(label("Plugin"), build.version()));
        sender.sendMessage(Messages.info(label("Build"), build.buildNumber()));
        sender.sendMessage(Messages.info(label("Artifact"), build.artifactFileName()));
        sender.sendMessage(Messages.info(label("Java runtime"), System.getProperty("java.version")
                + " (target " + build.javaTarget() + ')'));
        sender.sendMessage(Messages.info(label("JVM"), System.getProperty("java.vm.name")));
        sender.sendMessage(Messages.info(label("Paper API"), build.paperApiVersion()));
        sender.sendMessage(Messages.info(
                label("Paper release target"),
                build.paperTarget() + ' ' + build.paperChannel().toLowerCase(Locale.ROOT)
                        + " build " + build.paperBuild() + " (" + build.paperServerJarFileName() + ')'
        ));
        sender.sendMessage(Messages.info(label("Server"), plugin.getServer().getVersion()));
        sender.sendMessage(Messages.info(label("Workflow"), plugin.settings().workflowMode().key()));
        sender.sendMessage(Messages.info(label("Published directory writable"),
                Boolean.toString(writable)));
        sender.sendMessage(Messages.info(label("Last failure"), plugin.settings().policy().error(plugin.lastFailure())));
    }

    private boolean showBookDebug(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.error("Book diagnostics require a player-held item."));
            return true;
        }
        ItemStack held = player.getInventory().getItemInMainHand();
        sender.sendMessage(Messages.header(label("Held-book diagnostics")));
        sender.sendMessage(Messages.info(label("Material"), held.getType().getKey().asString()));
        if (!BookSnapshotReader.isSupportedBook(held)) {
            sender.sendMessage(Messages.info(label("Supported book"), "false"));
            return true;
        }
        try {
            BookSnapshot book = BookSnapshotReader.read(held);
            sender.sendMessage(Messages.info(label("Signed"), Boolean.toString(book.signed())));
            sender.sendMessage(Messages.info(label("Has title"), Boolean.toString(!book.plainTitle().isBlank())));
            sender.sendMessage(Messages.info(label("Has author"), Boolean.toString(!book.plainAuthor().isBlank())));
            sender.sendMessage(Messages.info(label("Pages"), Integer.toString(book.pageCount())));
            sender.sendMessage(Messages.info(label("UTF-16 units"), Integer.toString(book.utf16Units())));
        } catch (IllegalArgumentException exception) {
            sender.sendMessage(plugin.error("Unable to read the held book metadata."));
        }
        return true;
    }

    private boolean showCmiDebug(CommandSender sender) {
        ExportSettings settings = plugin.settings();
        sender.sendMessage(Messages.header(label("CMI integration diagnostics")));
        sender.sendMessage(Messages.info(label("CMI"), plugin.pluginVersion("CMI").orElse(label("not installed"))));
        sender.sendMessage(Messages.info(label("CMILib"), plugin.pluginVersion("CMILib").orElse(label("not installed"))));
        sender.sendMessage(Messages.info(label("PlaceholderAPI"),
                plugin.pluginVersion("PlaceholderAPI").orElse(label("not installed (optional)"))));
        sender.sendMessage(Messages.info(label("Published directory"), settings.publishedDirectory().toString()));
        sender.sendMessage(Messages.info(label("Output mode"), settings.colorMode().name().toLowerCase(Locale.ROOT)));
        sender.sendMessage(Messages.info(label("Document header"), settings.cmiDocumentHeader()));
        sender.sendMessage(Messages.info(label("Page marker"), settings.paginationMarkup()));
        if (plugin.getServer().getPluginManager().isPluginEnabled("CMI")) {
            sender.sendMessage(Messages.info(label("Reminder"), label("Run /cmi reload only after publication is complete")));
        }
        return true;
    }

    private boolean showWorkflowDebug(CommandSender sender) {
        plugin.query(sender, DEBUG + "workflow", WorkflowStatus::inspect, status -> sendWorkflowDebug(sender, status));
        return true;
    }

    private void sendWorkflowDebug(CommandSender sender, WorkflowStatus status) {
        ExportSettings settings = plugin.settings();
        sender.sendMessage(Messages.header(label("BookExport workflow diagnostics")));
        sender.sendMessage(Messages.info(label("Config version"), Integer.toString(settings.configVersion())));
        sender.sendMessage(Messages.info(label("Compatibility mode"),
                Boolean.toString(settings.directCompatibilityMode())));
        sender.sendMessage(Messages.info(label("Workflow mode"), settings.workflowMode().key()));
        sender.sendMessage(Messages.info(label("Collision default"), settings.publishCollisionMode().key()));
        showWorkflowHealth(sender, status);
        sender.sendMessage(Messages.info(label("Last failure"), plugin.settings().policy().error(plugin.lastFailure())));
    }

    private boolean preview(CommandSender sender, String requestedTitle) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.error("Export preview requires a player-held book."));
            return true;
        }
        if (requestedTitle != null && !requestedTitle.isBlank()
                && !require(sender, CUSTOM_TITLE, "preview a custom title")) {
            return true;
        }
        try {
            BookSnapshot book = BookSnapshotReader.capture(player.getInventory().getItemInMainHand());
            DraftManifest.Actor author = actor(player);
            String extra = requestedTitle == null ? null : CUSTOM_TITLE;
            plugin.query(sender, DEBUG + "preview", extra, exporter -> exporter.preview(book, author, requestedTitle, false),
                    result -> sendPreview(sender, result));
        } catch (BookExportException exception) {
            sender.sendMessage(plugin.error(exception.getMessage()));
        }
        return true;
    }

    private void sendPreview(CommandSender sender, ExportPreview preview) {
        sender.sendMessage(Messages.header(label("BookExport preview (no file written)")));
        sender.sendMessage(Messages.info(label("Filename candidate"), preview.filenameBase() + ".txt"));
        sender.sendMessage(Messages.info(
                label("Destination"),
                plugin.settings().exportScope(false).displayName()
        ));
        sender.sendMessage(Messages.info(label("Pages"), Integer.toString(preview.book().pageCount())));
        sender.sendMessage(Messages.info(label("UTF-16 units"), Integer.toString(preview.book().utf16Units())));
        sender.sendMessage(Messages.info(label("UTF-8 bytes"), Integer.toString(preview.utf8Bytes())));
    }

    private boolean require(CommandSender sender, String permission, String action) {
        if (sender.hasPermission(permission)) {
            return true;
        }
        sender.sendMessage(plugin.error("You need " + permission + " to " + action + '.'));
        return false;
    }

    private static DraftManifest.Actor actor(CommandSender sender) {
        UUID uuid = sender instanceof Player player ? player.getUniqueId() : null;
        return new DraftManifest.Actor(sender.getName(), uuid);
    }

    private static String formatActor(DraftManifest.Actor actor) {
        return actor.uuid() == null
                ? displayMetadata(actor.name())
                : displayMetadata(actor.name()) + " (" + actor.uuid() + ')';
    }

    private static String displayMetadata(String value) {
        StringBuilder visible = new StringBuilder();
        value.codePoints().limit(96).forEach(codePoint -> {
            int type = Character.getType(codePoint);
            if (codePoint == '\n') {
                visible.append("\\n");
            } else if (codePoint == '\r') {
                visible.append("\\r");
            } else if (codePoint == '\t') {
                visible.append("\\t");
            } else if (Character.isISOControl(codePoint)
                    || type == Character.FORMAT
                    || type == Character.LINE_SEPARATOR
                    || type == Character.PARAGRAPH_SEPARATOR) {
                visible.append("\\u").append(String.format(Locale.ROOT, "%04x", codePoint));
            } else {
                visible.appendCodePoint(codePoint);
            }
        });
        if (value.codePointCount(0, value.length()) > 96) {
            visible.append('…');
        }
        return visible.toString();
    }

    private static String knownNumber(int value) {
        return value < 0 ? "unknown" : Integer.toString(value);
    }

    private static String integrityKey(DraftIntegrity integrity) {
        return integrity.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private static String observationKey(ArtifactObservation observation) {
        return recoveryKey(observation);
    }

    private static String recoveryKey(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private static String shortChecksum(String checksum) {
        return checksum.substring(0, Math.min(12, checksum.length())) + '…';
    }

    private String joinedFilename(CommandSender sender, String[] args, int start, String usage) {
        String filename = join(args, start);
        if (filename == null) {
            sender.sendMessage(plugin.error(usage));
            return null;
        }
        return filename;
    }

    private static String join(String[] args, int start) {
        if (start >= args.length) {
            return null;
        }
        String value = String.join(" ", List.of(args).subList(start, args.length)).trim();
        return value.isEmpty() ? null : value;
    }

    @Override
    public List<String> suggest(CommandSourceStack source, String[] args) {
        if (!plugin.ready()) {
            return List.of();
        }
        return suggestions(source.getSender(), args, plugin.suggestions());
    }

    static List<String> suggestions(CommandSender sender, String[] args, WorkflowSuggestions cache) {
        // BasicCommand receives zero tokens for the first space after a command or alias.
        if (args.length <= 1) {
            List<String> options = new ArrayList<>();
            addIfPermitted(options, sender, EXPORT, "export");
            if (canStage(sender)) {
                options.addAll(List.of("stage", "preview", "mine", "revise"));
            }
            addIfPermitted(options, sender, INFO, "info");
            addIfPermitted(options, sender, INFO, "version");
            addIfPermitted(options, sender, HELP, "help");
            addIfPermitted(options, sender, STATUS, "status");
            if (hasAnyAdminPermission(sender)) {
                options.add("admin");
            }
            if (!debugOptions(sender).isEmpty()) options.add("debug");
            if (!scopeOptions(sender).isEmpty()) {
                options.add("list");
            }
            addIfPermitted(options, sender, RELOAD, "reload");
            return filter(options, args.length == 0 ? "" : args[0]);
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("export") && sender.hasPermission(EXPORT)
                || (args[0].equalsIgnoreCase("stage") || args[0].equalsIgnoreCase("preview")) && canStage(sender))) {
            return filter(List.of("--offhand"), args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("admin")) {
            List<String> options = new ArrayList<>();
            addIfPermitted(options, sender, STATUS, "status");
            if (!scopeOptions(sender).isEmpty()) {
                options.add("list");
            }
            addIfPermitted(options, sender, REVIEW, "review");
            addIfPermitted(options, sender, REVIEW, "revisions");
            addIfPermitted(options, sender, LIST_STAGED, "inbox");
            addIfPermitted(options, sender, PUBLISH, "preview");
            addIfPermitted(options, sender, RELOAD, "validate");
            if (sender.hasPermission(PUBLISH) && sender.hasPermission(REPLACE)) {
                options.add("restore");
            }
            addIfPermitted(options, sender, APPROVE, "approve");
            addIfPermitted(options, sender, APPROVE, "changes");
            addIfPermitted(options, sender, PUBLISH, "publish");
            addIfPermitted(options, sender, HISTORY, "history");
            addIfPermitted(options, sender, DISCARD, "discard");
            addIfPermitted(options, sender, PRUNE, "prune");
            addIfPermitted(options, sender, RECOVERY, "recovery");
            addIfPermitted(options, sender, RELOAD, "reload");
            if (!debugOptions(sender).isEmpty()) options.add("debug");
            return filter(options, args[1]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("help") && sender.hasPermission(HELP)) {
            return filter(suggestions(sender, new String[0], cache), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("admin")) {
            if (args[1].equalsIgnoreCase("discard") && sender.hasPermission(DISCARD) && sender.hasPermission(LIST_STAGED)) {
                return filter(cache.staged(), args[2]);
            }
            if (args[1].equalsIgnoreCase("prune") && sender.hasPermission(PRUNE) && sender.hasPermission(HISTORY)) {
                return filter(cache.history(), args[2]);
            }
            if (args[1].equalsIgnoreCase("inbox") && sender.hasPermission(LIST_STAGED)) {
                return filter(FILTERS, args[2]);
            }
            if (args[1].equalsIgnoreCase("restore") && sender.hasPermission(PUBLISH) && sender.hasPermission(REPLACE)) {
                return filter(List.of("archive", "backups"), args[2]);
            }
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("list")) {
            return filter(scopeOptions(sender), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("admin")
                && args[1].equalsIgnoreCase("list")) {
            return filter(scopeOptions(sender), args[2]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("admin")
                && (args[1].equalsIgnoreCase("review") || args[1].equalsIgnoreCase("revisions"))
                && sender.hasPermission(REVIEW)
                && sender.hasPermission(LIST_STAGED)) {
            return filter(cache.staged(), args[2]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("admin")
                && (args[1].equalsIgnoreCase("approve") || args[1].equalsIgnoreCase("changes"))
                && sender.hasPermission(APPROVE)
                && sender.hasPermission(LIST_STAGED)) {
            return filter(cache.staged(), args[2]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("admin")
                && (args[1].equalsIgnoreCase("publish") || args[1].equalsIgnoreCase("preview"))
                && sender.hasPermission(PUBLISH)
                && sender.hasPermission(LIST_STAGED)) {
            return filter(cache.staged(), args[2]);
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("admin")
                && (args[1].equalsIgnoreCase("publish") || args[1].equalsIgnoreCase("preview")) && sender.hasPermission(PUBLISH)) {
            List<String> modes = new ArrayList<>(List.of("fail", "unique"));
            if (sender.hasPermission(REPLACE)) {
                modes.add("replace");
            }
            return filter(modes, args[3]);
        }
        if (args.length >= 3 && args[0].equalsIgnoreCase("admin")
                && args[1].equalsIgnoreCase("history") && sender.hasPermission(HISTORY)
                && (args.length == 3 || !args[2].equalsIgnoreCase("show"))) {
            List<String> options = new ArrayList<>(List.of("player=", "since=", "until="));
            HistoryCommandRequest.OUTCOMES.forEach(value -> options.add("outcome=" + value));
            if (args.length == 3) {
                options.add("show");
            }
            for (int i = 2; i < args.length - 1; i++) {
                int equals = args[i].indexOf('=');
                if (equals > 0) {
                    String used = args[i].substring(0, equals + 1).toLowerCase(Locale.ROOT);
                    options.removeIf(option -> option.startsWith(used));
                }
            }
            return filter(options, args[args.length - 1]);
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("admin")
                && args[1].equalsIgnoreCase("history")
                && args[2].equalsIgnoreCase("show")
                && sender.hasPermission(HISTORY)) {
            return filter(cache.history(), args[3]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("admin")
                && args[1].equalsIgnoreCase("recovery")
                && sender.hasPermission(RECOVERY)) {
            return filter(List.of("list", "show"), args[2]);
        }
        if (args.length == 4 && args[0].equalsIgnoreCase("admin")
                && args[1].equalsIgnoreCase("recovery")
                && args[2].equalsIgnoreCase("show")
                && sender.hasPermission(RECOVERY)) {
            return filter(cache.recovery(), args[3]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("debug")) {
            return filter(debugOptions(sender), args[1]);
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("admin")
                && args[1].equalsIgnoreCase("debug")) {
            return filter(debugOptions(sender), args[2]);
        }
        return List.of();
    }

    private static List<String> debugOptions(CommandSender sender) {
        return DEBUG_SECTIONS.stream().filter(name -> sender.hasPermission(DEBUG + name)).toList();
    }

    private static List<String> scopeOptions(CommandSender sender) {
        List<String> scopes = new ArrayList<>();
        for (FileScope scope : FileScope.values()) {
            if (sender.hasPermission(permissionForScope(scope))) {
                scopes.add(scope.key());
            }
        }
        return scopes;
    }

    private static boolean hasAnyAdminPermission(CommandSender sender) {
        return sender.hasPermission(STATUS)
                || sender.hasPermission(LIST_PUBLISHED)
                || sender.hasPermission(LIST_STAGED)
                || sender.hasPermission(LIST_ARCHIVE)
                || sender.hasPermission(LIST_BACKUPS)
                || sender.hasPermission(REVIEW)
                || sender.hasPermission(APPROVE)
                || sender.hasPermission(PUBLISH)
                || sender.hasPermission(DISCARD)
                || sender.hasPermission(PRUNE)
                || sender.hasPermission(HISTORY)
                || sender.hasPermission(RECOVERY)
                || sender.hasPermission(RELOAD)
                || !debugOptions(sender).isEmpty();
    }

    private static String permissionForScope(FileScope scope) {
        return switch (scope) {
            case PUBLISHED -> LIST_PUBLISHED;
            case STAGED -> LIST_STAGED;
            case ARCHIVE -> LIST_ARCHIVE;
            case BACKUPS -> LIST_BACKUPS;
        };
    }

    private static String capitalize(String value) {
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private boolean usageError(CommandSender sender, String usage) {
        sender.sendMessage(plugin.error(usage));
        return true;
    }

    private static void addIfPermitted(
            List<String> options,
            CommandSender sender,
            String permission,
            String value
    ) {
        if (sender.hasPermission(permission)) {
            options.add(value);
        }
    }

    private static List<String> filter(List<String> options, String prefix) {
        String normalizedPrefix = prefix.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(normalizedPrefix))
                .toList();
    }
}
