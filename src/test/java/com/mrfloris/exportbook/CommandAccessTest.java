package com.mrfloris.exportbook;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CommandAccessTest {
    private static final String ADMIN = "bookexport.admin.";
    private final Set<String> grants = new HashSet<>();
    private final List<String> messages = new ArrayList<>();
    private final CommandSender sender = (CommandSender) Proxy.newProxyInstance(
            CommandSender.class.getClassLoader(), new Class<?>[]{CommandSender.class}, (proxy, method, args) -> {
                if (method.getName().equals("hasPermission")) return grants.contains(args[0]);
                if (method.getName().equals("sendMessage") && args[0] instanceof Component message) {
                    messages.add(PlainTextComponentSerializer.plainText().serialize(message));
                    return null;
                }
                throw new AssertionError(method.getName());
            });

    private List<String> options(String... args) {
        return BookExportCommand.suggestions(sender, args, new WorkflowSuggestions(
                List.of("secret.txt"), List.of("manifest"), List.of("transaction")));
    }

    @Test
    void offhandIsAlwaysAnExplicitOptInForHeldBookCommands() {
        AuthorRequest offhand = AuthorRequest.parse(new String[]{"stage", "--offhand", "Rules"});
        assertTrue(offhand.offhand());
        assertEquals("/bookexport stage --offhand Rules", offhand.stageSuggestion());
        AuthorRequest literal = AuthorRequest.parse(new String[]{"stage", "--", "--offhand"});
        assertFalse(literal.offhand());
        assertEquals("/bookexport stage -- --offhand", literal.stageSuggestion());
        grants.add("bookexport.stage");
        assertTrue(options("stage", "--").contains("--offhand"));
        assertTrue(options("preview", "--").contains("--offhand"));
        assertFalse(options("export", "--").contains("--offhand"));
        assertFalse(options("admin", "publish", "--").contains("--offhand"));
    }

    @Test
    void cleanupNeedsAnIndependentGrantAndNeverEnumeratesNamesThroughIt() {
        grants.add("bookexport.admin");
        assertFalse(options("admin", "").contains("discard"));
        grants.add(ADMIN + "discard");
        assertTrue(options("admin", "").contains("discard"));
        assertTrue(options("admin", "discard", "").isEmpty());
        grants.add(ADMIN + "list.staged");
        assertEquals(List.of("secret.txt"), options("admin", "discard", ""));
        grants.add(ADMIN + "prune");
        assertTrue(options("admin", "prune", "").isEmpty());
        grants.add(ADMIN + "history");
        assertEquals(List.of("manifest"), options("admin", "prune", ""));
    }

    @Test
    void privateSuggestionsAndHelpHonorChildDenialsEvenWithAnAdminGrant() {
        grants.addAll(Set.of("bookexport.admin", "bookexport.help", ADMIN + "review",
                ADMIN + "publish", ADMIN + "debug.book"));
        assertTrue(options("admin", "review", "").isEmpty());
        assertTrue(options("admin", "publish", "").isEmpty());
        assertTrue(options("admin", "history", "show", "").isEmpty());
        assertEquals(List.of("book"), options("debug", ""));
        assertEquals(List.of("book"), options("admin", "debug", ""));
        assertFalse(options("admin", "publish", "secret.txt", "").contains("replace"));
        BookExportCommand.showHelp(sender, WorkflowMode.STAGED);
        String help = String.join("\n", messages);
        assertTrue(help.contains("admin review") && help.contains("debug [book]"));
        assertFalse(help.contains("admin approve") || help.contains("admin history")
                || help.contains("admin restore") || help.contains("runtime"));
        grants.add(ADMIN + "list.staged");
        assertEquals(List.of("secret.txt"), options("admin", "review", ""));
        assertTrue(options("admin", "approve", "").isEmpty());
        grants.add(ADMIN + "approve");
        assertEquals(List.of("secret.txt"), options("admin", "approve", ""));
        grants.add(ADMIN + "history");
        assertEquals(List.of("manifest"), options("admin", "history", "show", ""));
        assertTrue(options("admin", "recovery", "show", "").isEmpty());
        grants.add(ADMIN + "replace");
        assertTrue(options("admin", "publish", "secret.txt", "").contains("replace"));
    }

    @Test
    void diagnosticsAreSeparatelyDeniableAndDestructivePermissionsAreIndependent() throws Exception {
        try (var in = new InputStreamReader(getClass().getResourceAsStream("/plugin.yml"), StandardCharsets.UTF_8)) {
            var yaml = new YamlConfiguration();
            yaml.options().pathSeparator('/');
            yaml.load(in);
            var perms = yaml.getConfigurationSection("permissions");
            var debug = perms.getConfigurationSection("bookexport.admin.debug/children");
            assertNotNull(debug);
            for (String section : List.of("runtime", "workflow", "book", "cmi", "preview")) {
                assertTrue(debug.getBoolean(ADMIN + "debug." + section));
            }
            for (String key : List.of("replace", "discard", "prune", "refresh")) {
                assertEquals(false, perms.get(ADMIN + key + "/default"));
                assertFalse(perms.getBoolean("bookexport.admin/children/" + ADMIN + key));
            }
        }
    }
}
