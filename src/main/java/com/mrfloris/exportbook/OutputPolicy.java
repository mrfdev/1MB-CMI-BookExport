package com.mrfloris.exportbook;

import org.bukkit.configuration.ConfigurationSection;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Optional rendering choices. Existing configurations retain their exact output. */
record OutputPolicy(boolean trimTrailingLines, String emptyPage, String pageLabel, boolean escapeReserved,
                    boolean restrictMarkup, boolean componentSidecar, int retentionDays, boolean requestRefresh) {
    static final OutputPolicy DEFAULT = new OutputPolicy(false, "", "", false, false, false, 0, false);

    String pageLabelLine(int page, int count) {
        return "<pageLabel:" + pageLabel.replace("%pageNumber%", Integer.toString(page))
                .replace("%pages%", Integer.toString(count)) + ">";
    }

    static OutputPolicy read(ConfigurationSection config) {
        int days = WorkflowPolicy.limit(config, "retention-days");
        if (days > 36500) {
            throw new IllegalArgumentException("retention-days must be between 0 and 36500.");
        }
        return new OutputPolicy(WorkflowPolicy.flag(config, "trim-trailing-page-lines"),
                literal(config, "empty-page-text", false), literal(config, "cmi-page-label", true),
                WorkflowPolicy.flag(config, "escape-cmi-tags"), WorkflowPolicy.flag(config, "restrict-markup"),
                WorkflowPolicy.flag(config, "component-sidecar"), days, WorkflowPolicy.flag(config, "cmi-refresh"));
    }

    private static String literal(ConfigurationSection config, String key, boolean labels) {
        Object value = config.get(key, "");
        if (!(value instanceof String text) || text.length() > 80
                || !(labels ? text.replace("%pageNumber%", "").replace("%pages%", "") : text)
                .matches("[\\p{L}\\p{M}\\p{N} _.,!?()/'-]*")) {
            throw new IllegalArgumentException(key + " must be short, single-line literal text.");
        }
        return text;
    }

    static String header(ConfigurationSection config) {
        List<?> directives = config.getList("cmi-directives");
        if (directives == null || directives.isEmpty() || new HashSet<>(directives).size() != directives.size()
                || !Set.of("AutoPage", "AutoAlias", "Hidden", "ReqPermission").containsAll(directives)) {
            throw new IllegalArgumentException("cmi-directives needs a nonempty list of distinct supported names.");
        }
        StringBuilder header = new StringBuilder();
        directives.forEach(directive -> header.append('<').append(directive).append('>'));
        return header.toString();
    }
}
