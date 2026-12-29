package com.mrfloris.exportbook;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Paper lifecycle entry point for BookExport. */
public final class ExportBookPlugin extends JavaPlugin {
    private WorkflowQueue queue;
    private WorkflowRuntime runtime;
    private WorkflowSuggestions suggestions = WorkflowSuggestions.EMPTY;
    private boolean refreshRequested;
    private long refreshedAt;
    private String lastFailure = "none";

    /** Constructor used by Paper's plugin loader. */
    public ExportBookPlugin() {
        super();
    }

    @Override
    public void onEnable() {
        queue = new WorkflowQueue();
        registerCommand("bookexport", "Stage or export the held book, or inspect and administer BookExport.",
                List.of("bexport"), new BookExportCommand(this));
        Path folder = getDataFolder().toPath();
        Logger logger = getLogger();
        queue.submit(() -> true, () -> WorkflowRuntime.load(folder, logger, true), this::start, failure -> {
            logger.log(Level.SEVERE, "BookExport configuration is invalid. Disabling the plugin.", failure);
            getServer().getPluginManager().disablePlugin(this);
        });
        getServer().getScheduler().runTaskTimer(this, this::tick, 1L, 1L);
    }

    private void start(WorkflowRuntime loaded) {
        install(loaded);
        BuildInfo buildInfo = buildInfo();
        ExportSettings settings = settings();
        getLogger().info(() -> "Enabled BookExport " + buildInfo.version()
                + " build " + buildInfo.buildNumber()
                + " (Java " + buildInfo.javaTarget()
                + ", Paper " + buildInfo.paperTarget()
                + " " + buildInfo.paperChannel().toLowerCase(java.util.Locale.ROOT)
                + " build " + buildInfo.paperBuild()
                + ", API " + buildInfo.paperApiVersion()
                + ", artifact=" + buildInfo.artifactFileName()
                + ", workflow=" + settings.workflowMode().key()
                + ", staging=" + settings.stagingDirectory()
                + ", published=" + settings.publishedDirectory() + ")");
    }

    private void install(WorkflowRuntime loaded) {
        runtime = loaded;
        updateSuggestions(loaded.suggestions());
        logRecoverySummary(loaded.recovery());
        clearLastFailure();
    }

    @Override
    public void onDisable() {
        runtime = null;
        suggestions = WorkflowSuggestions.EMPTY;
        if (queue != null && !queue.shutdown(Duration.ofSeconds(5))) {
            getLogger().severe("Workflow worker did not stop cleanly. Inspect the recovery journal before retrying.");
        }
        getLogger().info("BookExport disabled.");
    }

    private void tick() {
        queue.tick();
        if (ready() && refreshRequested && queue.idle()) {
            refreshRequested = false;
            BookExporter exporter = runtime.exporter();
            queue.submit(() -> true, () -> WorkflowSuggestions.read(exporter, exporter.recoveryReport()),
                    this::updateSuggestions, error -> {
                        updateSuggestions(WorkflowSuggestions.EMPTY);
                        getLogger().log(Level.WARNING, "Unable to refresh command suggestions.", error);
                    });
        }
    }

    private void updateSuggestions(WorkflowSuggestions updated) {
        suggestions = updated;
        refreshedAt = System.nanoTime();
    }

    WorkflowSuggestions suggestions() {
        // Coalesce tab requests. An external edit becomes visible on the next
        // refresh without a directory walk or checksum computation on this thread.
        if (System.nanoTime() - refreshedAt >= Duration.ofSeconds(3).toNanos()) {
            refreshRequested = true;
        }
        return suggestions;
    }

    boolean ready() {
        return runtime != null;
    }

    ExportSettings settings() {
        return runtime.exporter().settings();
    }

    BuildInfo buildInfo() {
        return runtime.build();
    }

    @FunctionalInterface
    interface Operation<T> {
        T run(BookExporter exporter) throws BookExportException;
    }

    <T> void query(CommandSender sender, String permission, Operation<T> operation, Consumer<T> success) {
        submit(sender, permission, null, false, operation, success);
    }

    <T> void query(CommandSender sender, String permission, String extraPermission,
                   Operation<T> operation, Consumer<T> success) {
        submit(sender, permission, extraPermission, false, operation, success);
    }

    <T> void change(CommandSender sender, String permission, String extraPermission,
                    Operation<T> operation, Consumer<T> success) {
        submit(sender, permission, extraPermission, true, operation, success);
    }

    private <T> void submit(CommandSender sender, String permission, String extraPermission, boolean mutation,
                            Operation<T> operation, Consumer<T> success) {
        submitChecked(sender, permission, extraPermission == null ? List.of() : List.of(extraPermission),
                mutation, operation, success);
    }

    <T> void changeBook(CommandSender sender, String permission, String titlePermission, BookSnapshot book,
                        Operation<T> operation, Consumer<T> success) {
        List<String> required = AuthorRequest.requirements(book, settings(), titlePermission);
        for (String node : required) {
            if (!sender.hasPermission(node)) {
                sender.sendMessage(error("You need " + node + " to export this markup."));
                return;
            }
        }
        submitChecked(sender, permission, required, true, operation, success);
    }

    private <T> void submitChecked(CommandSender sender, String permission, List<String> required, boolean mutation,
                                   Operation<T> operation, Consumer<T> success) {
        BookExporter exporter = runtime.exporter();
        enqueue(sender, permission, required, () -> operation.run(exporter), success, failure -> {
            String message;
            if (failure instanceof BookExportException) {
                message = failure.getMessage();
            } else {
                message = "Workflow operation failed. Inspect the server log and recovery journal before retrying.";
                getLogger().log(Level.SEVERE, message, failure);
            }
            recordFailure(message);
            sender.sendMessage(error(message));
        });
        if (mutation) {
            refreshRequested = true;
        }
    }

    void validateRuntimeSettings(CommandSender sender, String permission) {
        Path folder = getDataFolder().toPath();
        Logger logger = getLogger();
        enqueue(sender, permission, List.of(), () -> WorkflowRuntime.validate(folder, logger), candidate ->
                sender.sendMessage(Messages.success("Configuration validated. No settings applied or files written. "
                        + "Workflow " + candidate.workflowMode().key() + ", strict approval " + candidate.strictApproval()
                        + ". Reload performs final write probes.")), failure -> {
            String detail = failure instanceof IllegalArgumentException || failure instanceof java.io.IOException
                    ? failure.getMessage() : "Check the server log.";
            sender.sendMessage(error("Validation failed. " + detail));
            logger.warning("Configuration validation failed. " + detail);
        });
    }

    void reloadRuntimeSettings(CommandSender sender, String permission) {
        Path folder = getDataFolder().toPath();
        Logger logger = getLogger();
        enqueue(sender, permission, List.of(), () -> WorkflowRuntime.load(folder, logger, false), loaded -> {
            install(loaded);
            sender.sendMessage(Messages.success("Configuration reloaded and validated."));
        }, failure -> {
            recordFailure("Configuration reload failed: " + failure.getMessage());
            logger.warning("Configuration reload rejected: " + failure.getMessage());
            sender.sendMessage(error(
                    "Configuration reload failed; the previous runtime settings remain active."
            ));
        });
    }

    private <T> void enqueue(CommandSender sender, String permission, List<String> required,
                             Callable<T> operation, Consumer<T> success, Consumer<Throwable> failure) {
        WorkflowRuntime expected = runtime;
        boolean queued = queue.submit(() -> {
            if (sender instanceof Player player && (!player.isOnline()
                    || getServer().getPlayer(player.getUniqueId()) != player)) {
                return false;
            }
            if (!sender.hasPermission(permission) || !required.stream().allMatch(sender::hasPermission)) {
                return false;
            }
            if (expected != runtime) {
                sender.sendMessage(error("Configuration changed. Repeat the command with the new settings."));
                return false;
            }
            return true;
        }, operation, success, failure);
        if (!queued) {
            sender.sendMessage(error("BookExport is busy. Please try again later."));
        }
    }

    Optional<String> pluginVersion(String pluginName) {
        Plugin runtimePlugin = getServer().getPluginManager().getPlugin(pluginName);
        if (runtimePlugin == null) {
            return Optional.empty();
        }
        return Optional.of(runtimePlugin.getPluginMeta().getVersion());
    }

    String lastFailure() {
        return lastFailure;
    }

    net.kyori.adventure.text.Component error(String message) {
        return Messages.error(ready() ? settings().policy().error(message) : message);
    }

    void recordFailure(String failure) {
        lastFailure = failure == null || failure.isBlank() ? "unknown failure" : failure;
    }

    void clearLastFailure() {
        lastFailure = "none";
    }

    private void logRecoverySummary(PublicationRecoveryReport report) {
        if (report.entries().isEmpty()) {
            getLogger().info("Publication recovery journal is clear.");
            return;
        }
        String summary = "Publication recovery journal requires review: total="
                + report.entries().size()
                + ", info=" + report.infoCount()
                + ", warning=" + report.warningCount()
                + ", critical=" + report.criticalCount()
                + ". No automatic recovery was attempted; run /bookexport admin recovery list.";
        if (report.criticalCount() > 0) {
            getLogger().severe(summary);
        } else {
            getLogger().warning(summary);
        }
    }
}
