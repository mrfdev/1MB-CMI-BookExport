package com.mrfloris.exportbook;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

/** Immutable Adventure values only. Keep interactions in the optional private JSON, never execute them. */
record BookComponents(Component title, Component author, List<Component> pages) {
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    BookComponents {
        pages = List.copyOf(pages);
    }

    static String render(BookSnapshot book, int index, ColorMode mode) {
        String source = book.pages().get(index);
        BookComponents rich = book.components();
        if (rich == null) {
            return literal(source, mode);
        }
        Component page = rich.pages().get(index);
        return switch (mode) {
            case PLAIN -> ColorCodeTransformer.transform(PLAIN.serialize(page), ColorMode.STRIP);
            case MINI -> MiniMessage.miniMessage().serialize(visual(page));
            case MARKDOWN -> markdown(page, Style.empty());
            default -> ColorCodeTransformer.transform(source, mode);
        };
    }

    static String literal(String text, ColorMode mode) {
        // Encode authored text before introducing our own formatting tags.
        if (mode == ColorMode.MINI) {
            text = MiniMessage.miniMessage().serialize(Component.text(text));
        }
        String rendered = ColorCodeTransformer.transform(text, mode);
        return mode == ColorMode.MARKDOWN ? escapeMarkdown(rendered) : rendered;
    }

    private static Component visual(Component input) {
        return Component.text(PLAIN.serialize(input.children(List.of())))
                .mergeStyle(input, Style.Merge.COLOR, Style.Merge.DECORATIONS)
                .children(input.children().stream().map(BookComponents::visual).toList());
    }

    private static String markdown(Component input, Style parent) {
        Style style = parent.merge(input.style());
        String value = escapeMarkdown(ColorCodeTransformer.transform(
                PLAIN.serialize(input.children(List.of())), ColorMode.STRIP));
        String body = value.strip();
        if (!body.isEmpty()) {
            int start = value.indexOf(body);
            int end = start + body.length();
            if (style.hasDecoration(TextDecoration.BOLD)) body = "**" + body + "**";
            if (style.hasDecoration(TextDecoration.ITALIC)) body = "_" + body + "_";
            if (style.hasDecoration(TextDecoration.STRIKETHROUGH)) body = "~~" + body + "~~";
            value = value.substring(0, start) + body + value.substring(end);
        }
        StringBuilder result = new StringBuilder(value);
        for (Component child : input.children()) {
            result.append(markdown(child, style));
        }
        return result.toString();
    }

    private static String escapeMarkdown(String text) {
        return text.replaceAll("([\\\\\u0060*_{}\\[\\]()#+.!|>~\\-])", "\\\\$1")
                .replace("&", "&amp;").replace("<", "&lt;");
    }

    static java.nio.file.Path path(java.nio.file.Path directory, java.util.UUID id) {
        return directory.resolve(".bookexport-components-" + id + ".json");
    }

    static byte[] encode(BookSnapshot snapshot) {
        GsonComponentSerializer serializer = GsonComponentSerializer.gson();
        BookComponents rich = snapshot.components();
        Component title = rich == null ? Component.text(snapshot.plainTitle()) : rich.title();
        Component author = rich == null ? Component.text(snapshot.plainAuthor()) : rich.author();
        List<Component> pages = rich == null ? snapshot.pages().stream().<Component>map(Component::text).toList()
                : rich.pages();
        String json = "{\"schema\":1,\"signed\":" + snapshot.signed()
                + ",\"title\":" + (title == null ? "null" : serializer.serialize(title))
                + ",\"author\":" + (author == null ? "null" : serializer.serialize(author))
                + ",\"pages\":" + pages.stream().map(serializer::serialize).collect(Collectors.joining(",", "[", "]"))
                + "}\n";
        return json.getBytes(StandardCharsets.UTF_8);
    }

    @Override public String toString() {
        return "BookComponents[pages=" + pages.size() + "]";
    }
}
