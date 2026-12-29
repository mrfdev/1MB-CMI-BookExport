package com.mrfloris.exportbook;

import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Map;

/** Optional, backwards-compatible version 3 controls. All text is literal, never executable markup. */
record WorkflowPolicy(boolean strictApproval, boolean strictCommands, int cooldownSeconds, int maxExportBytes,
                      int maxFiles, int maxStorageBytes, Map<String, String> messages, OutputPolicy output, boolean dutch) {
    WorkflowPolicy(boolean strictApproval, boolean strictCommands, int cooldownSeconds, int maxExportBytes,
                   int maxFiles, int maxStorageBytes, Map<String, String> messages) {
        this(strictApproval, strictCommands, cooldownSeconds, maxExportBytes, maxFiles,
                maxStorageBytes, messages, OutputPolicy.DEFAULT, false);
    }

    private static final Map<String, String> ENGLISH = Map.ofEntries(
            Map.entry("staged", "Staged draft"), Map.entry("waiting", "Awaiting staff review"),
            Map.entry("copy", "Copy filename"), Map.entry("details", "Details"),
            Map.entry("mine", "My drafts"), Map.entry("revise", "Revise"),
            Map.entry("empty", "No drafts found"), Map.entry("preview", "Draft preview (no file written)"),
            Map.entry("stage", "Stage"), Map.entry("title", "Give this book a title with /bookexport stage My Title"),
            Map.entry("signed", "Hold a signed book or ask staff for custom-title access."),
            Map.entry("pages", "pages"), Map.entry("bytes", "bytes"),
            Map.entry("direct", "Exported directly as"), Map.entry("review", "Review"),
            Map.entry("approved", "Approved"), Map.entry("changes", "Changes requested"),
            Map.entry("changed", "Changed"), Map.entry("superseded", "Superseded")
    );
    private static final Map<String, String> DUTCH = Map.ofEntries(
            Map.entry("staged", "Concept opgeslagen"), Map.entry("waiting", "Wacht op beoordeling"),
            Map.entry("copy", "Kopieer bestandsnaam"), Map.entry("details", "Details"),
            Map.entry("mine", "Mijn concepten"), Map.entry("revise", "Herzien"),
            Map.entry("empty", "Geen concepten gevonden"), Map.entry("preview", "Voorbeeld (niets opgeslagen)"),
            Map.entry("stage", "Concept opslaan"), Map.entry("title", "Geef dit boek een titel met /bookexport stage Mijn Titel"),
            Map.entry("signed", "Houd een ondertekend boek vast of vraag toestemming voor een eigen titel."),
            Map.entry("pages", "pagina’s"), Map.entry("bytes", "bytes"),
            Map.entry("direct", "Direct geëxporteerd als"), Map.entry("review", "Beoordelen"),
            Map.entry("approved", "Goedgekeurd"), Map.entry("changes", "Wijzigingen gevraagd"),
            Map.entry("changed", "Gewijzigd"), Map.entry("superseded", "Vervangen")
    );
    static final WorkflowPolicy DEFAULT = new WorkflowPolicy(false, false, 0, 0, 0, 0, ENGLISH);

    WorkflowPolicy {
        messages = Map.copyOf(messages);
    }

    String translate(String label) {
        return dutch ? Dutch.label(label) : label;
    }

    String error(String message) {
        return dutch ? Dutch.error(message) : message;
    }

    String text(String key) {
        return messages.getOrDefault(key, ENGLISH.get(key));
    }

    static WorkflowPolicy read(ConfigurationSection config) {
        String language = config.getString("language", "en");
        Map<String, String> labels = new HashMap<>(switch (language) {
            case "en" -> ENGLISH;
            case "nl" -> DUTCH;
            default -> throw new IllegalArgumentException("language must be en or nl.");
        });
        if (config.contains("messages")) {
            ConfigurationSection section = config.getConfigurationSection("messages");
            if (section == null) {
                throw new IllegalArgumentException("messages must be a mapping.");
            }
            for (String key : section.getKeys(false)) {
                Object value = section.get(key);
                if (!ENGLISH.containsKey(key) || !(value instanceof String text) || text.isBlank()
                        || text.length() > 160 || text.codePoints().anyMatch(Character::isISOControl)) {
                    throw new IllegalArgumentException("Invalid message key or value in messages.");
                }
                labels.put(key, text);
            }
        }
        return new WorkflowPolicy(flag(config, "strict-approval"), flag(config, "strict-commands"),
                limit(config, "cooldown-seconds"), limit(config, "max-export-bytes"),
                limit(config, "max-files"), limit(config, "max-storage-bytes"), labels, OutputPolicy.read(config), language.equals("nl"));
    }

    static boolean flag(ConfigurationSection config, String key) {
        if (config.contains(key) && !config.isBoolean(key)) {
            throw new IllegalArgumentException(key + " must be true or false.");
        }
        return config.getBoolean(key, false);
    }

    static int limit(ConfigurationSection config, String key) {
        if (config.contains(key) && (!config.isInt(key) || config.getInt(key) < 0)) {
            throw new IllegalArgumentException(key + " must be a nonnegative integer.");
        }
        return config.getInt(key, 0);
    }
}
