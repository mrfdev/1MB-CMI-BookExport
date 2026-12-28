package com.mrfloris.exportbook;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Clock;
import java.util.logging.Logger;

/** Build a complete replacement on the worker before changing the active configuration. */
record WorkflowRuntime(BuildInfo build, BookExporter exporter, PublicationRecoveryReport recovery,
                       WorkflowSuggestions suggestions) {
    static WorkflowRuntime load(Path folder, Logger logger, boolean firstStart) throws IOException {
        BuildInfo build = BuildInfo.load();
        ExportSettings settings = loadSettings(folder, logger, firstStart);
        BookExporter exporter = new BookExporter(settings, logger, Clock.systemDefaultZone());
        PublicationRecoveryReport recovery = exporter.recoveryReport();
        return new WorkflowRuntime(build, exporter, recovery, WorkflowSuggestions.read(exporter, recovery));
    }

    static ExportSettings loadSettings(Path folder, Logger logger, boolean firstStart) throws IOException {
        return readSettings(folder, logger, firstStart, true);
    }

    static ExportSettings validate(Path folder, Logger logger) throws IOException {
        return readSettings(folder, logger, false, false);
    }

    private static ExportSettings readSettings(Path folder, Logger logger, boolean firstStart, boolean initialize)
            throws IOException {
        Path config = folder.resolve("config.yml");
        if (Files.isSymbolicLink(folder)) {
            throw new IOException("BookExport data directory may not be a symbolic link.");
        }
        byte[] template;
        try (InputStream input = WorkflowRuntime.class.getResourceAsStream("/config.yml")) {
            if (input == null) {
                throw new IOException("The packaged config.yml resource is missing.");
            }
            template = input.readAllBytes();
        }
        if (firstStart && Files.notExists(config, LinkOption.NOFOLLOW_LINKS)) {
            Files.createDirectories(folder);
            new AtomicMetadataFileStore().create(config, template);
        }
        if (!Files.isRegularFile(config, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("BookExport config.yml must be a regular file.");
        }
        // Both YAML objects are local to this job. Never share a mutable configuration with Paper.
        YamlConfiguration candidate = new YamlConfiguration();
        YamlConfiguration defaults = new YamlConfiguration();
        try {
            candidate.loadFromString(Files.readString(config, StandardCharsets.UTF_8));
            defaults.loadFromString(new String(template, StandardCharsets.UTF_8));
        } catch (InvalidConfigurationException exception) {
            throw new IOException("config.yml contains invalid YAML.", exception);
        }
        if (candidate.getKeys(false).isEmpty()) {
            throw new IOException("config.yml is empty. Refusing to enable direct exports.");
        }
        if (candidate.contains("config-version", true) && !candidate.isInt("config-version")) {
            throw new IOException("config-version must be an integer.");
        }
        int rawVersion = candidate.getInt("config-version", 1);
        candidate.setDefaults(defaults);
        return ExportSettings.load(folder, logger, candidate, rawVersion, initialize);
    }
}
