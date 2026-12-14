package net.sculknet.sculkprotect.message;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.sculknet.sculkprotect.api.ActionRecord;
import net.sculknet.sculkprotect.config.SculkProtectConfig;

public final class Messages {
    private static final Pattern PLACEHOLDER = Pattern.compile("%(?:(\\d+)\\$)?[sd]");
    private final SculkProtectConfig config;
    private final Map<String, String> english = new HashMap<>();
    private final Map<String, Map<String, String>> locales = new ConcurrentHashMap<>();

    public Messages(SculkProtectConfig config) {
        this.config = config;
        try (var input = Messages.class.getResourceAsStream("/data/sculkprotect/lang/en_us.json")) {
            if (input != null) {
                var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(input,
                        java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                json.entrySet().forEach(entry -> english.put(entry.getKey(), entry.getValue().getAsString()));
            }
        } catch (Exception ignored) {
            // The built-in strings below remain available when the language resource cannot load.
        }
        locales.put("en_us", english);
    }

    public MutableComponent text(CommandSourceStack source, String key, Object... args) {
        String language = source != null && source.getEntity() instanceof ClientLocale client
                ? client.sculkprotect$language() : Locale.getDefault().toLanguageTag();
        String locale = language.replace('-', '_').toLowerCase(Locale.ROOT);
        String pattern = locales.computeIfAbsent(locale, this::loadLocale).getOrDefault(key,
                english.getOrDefault(key, key));
        Matcher matcher = PLACEHOLDER.matcher(pattern);
        MutableComponent result = Component.empty();
        int cursor = 0;
        int sequential = 0;
        while (matcher.find()) {
            result.append(Component.literal(pattern.substring(cursor, matcher.start())));
            int index = matcher.group(1) == null ? sequential++ : Integer.parseInt(matcher.group(1)) - 1;
            if (index >= 0 && index < args.length) {
                Object value = args[index];
                result.append(value instanceof Component component ? component : Component.literal(String.valueOf(value)));
            } else {
                result.append(Component.literal(matcher.group()));
            }
            cursor = matcher.end();
        }
        result.append(Component.literal(pattern.substring(cursor)));
        return result;
    }

    private Map<String, String> loadLocale(String locale) {
        if (!locale.matches("[a-z0-9_]+")) return Map.of();
        try (var input = Messages.class.getResourceAsStream("/data/sculkprotect/lang/" + locale + ".json")) {
            if (input == null) return Map.of();
            var json = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(input,
                    java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, String> values = new HashMap<>();
            json.entrySet().forEach(entry -> values.put(entry.getKey(), entry.getValue().getAsString()));
            return Map.copyOf(values);
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    public Component actionLine(CommandSourceStack viewer, ActionRecord record, ItemStack stack) {
        MutableComponent time = timeAgo(viewer, record.timestamp()).withStyle(style(null).withHoverEvent(
                new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(exactTime(record.timestamp())))));
        String sourceName = record.sourceProfile() == null ? "@" + record.sourceName()
                : "player".equals(record.sourceName()) ? record.sourceProfile().getName()
                : "@" + record.sourceName() + " (" + record.sourceProfile().getName() + ")";
        Component source = Component.literal(sourceName).withStyle(style("secondary"));
        Component verb = text(viewer, "text.sculkprotect.action." + record.identifier())
                .withStyle(style(null).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Component.literal(record.identifier()))));
        Component object = objectPart(viewer, record, stack);
        BlockPos pos = record.position();
//? if <1.21 {
        ResourceLocation world = record.world() == null ? new ResourceLocation("minecraft", "overworld") : record.world();
//?} else {
/*
        ResourceLocation world = record.world() == null ? ResourceLocation.fromNamespaceAndPath("minecraft", "overworld") : record.world();
*/
//?}
        Component location = Component.literal(pos.getX() + " " + pos.getY() + " " + pos.getZ())
                .withStyle(style("secondary").withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                        Component.literal(record.world() == null ? "" : world + "\n").append(text(viewer, "text.sculkprotect.action_message.location.hover"))))
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,
                                "/sculkprotect tp " + world + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ())));
        MutableComponent line = text(viewer, "text.sculkprotect.action_message", time, source, verb, object, location);
        return line.withStyle(style("light").withStrikethrough(record.rolledBack()));
    }

    private MutableComponent objectPart(CommandSourceStack viewer, ActionRecord record, ItemStack stack) {
        if ("player-join".equals(record.identifier()) || "player-quit".equals(record.identifier())) {
            return text(viewer, "text.sculkprotect.session.server").withStyle(style("secondaryVariant"));
        }
        if ("player-chat".equals(record.identifier()) || "player-command".equals(record.identifier())) {
            String full = record.extraData() == null ? "" : record.extraData();
            String line = full.replace('\n', ' ').replace('\r', ' ');
            if (line.codePointCount(0, line.length()) > 80) {
                line = line.substring(0, line.offsetByCodePoints(0, 80)) + "…";
            }
            return Component.literal(line).withStyle(style("secondaryVariant").withHoverEvent(
                    new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(full))));
        }
        if (record.identifier().startsWith("item-") && stack != null && !stack.isEmpty()) {
            return Component.literal(stack.getCount() + " ").append(stack.getHoverName())
                    .withStyle(style("secondaryVariant").withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_ITEM,
                            new HoverEvent.ItemStackInfo(stack))));
        }
        ResourceLocation selected = switch (record.identifier()) {
            case "block-break", "block-change" -> record.oldObject() == null ? record.object() : record.oldObject();
            default -> record.object();
        };
        MutableComponent result = registryName(selected, kind(record.identifier()));
        if ("block-change".equals(record.identifier()) && record.object() != null
                && !record.object().equals(record.oldObject())) {
            result.append(" → ").append(registryName(record.object(), "block"));
        }
        if ("entity-change".equals(record.identifier()) && stack != null && !stack.isEmpty()) {
            result = Component.empty().append(result).append(" ")
                    .append(text(viewer, "text.sculkprotect.action_message.with")).append(" ")
                    .append(stack.getHoverName().copy().withStyle(style("secondaryVariant").withHoverEvent(
                            new HoverEvent(HoverEvent.Action.SHOW_ITEM, new HoverEvent.ItemStackInfo(stack)))));
        }
        return result;
    }

    private MutableComponent registryName(ResourceLocation id, String kind) {
//? if <1.21 {
        if (id == null) id = new ResourceLocation("minecraft", "air");
//?} else {
/*
        if (id == null) id = ResourceLocation.fromNamespaceAndPath("minecraft", "air");
*/
//?}
        String key = kind + "." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        return Component.translatableWithFallback(key, id.getPath().replace('_', ' '))
                .withStyle(style("secondaryVariant").withHoverEvent(
                        new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(id.toString()))));
    }

    private static String kind(String action) {
        if (action.startsWith("block-")) return "block";
        if (action.startsWith("item-")) return "item";
        return "entity";
    }

    public Component searchHeader(CommandSourceStack source, BlockPos position) {
        if (position == null) {
            return text(source, "text.sculkprotect.header.search").withStyle(style("primary"));
        }
        String coordinates = position.getX() + " " + position.getY() + " " + position.getZ();
        return text(source, "text.sculkprotect.header.search.pos", coordinates).withStyle(style("primary"));
    }

    public Component searchFooter(CommandSourceStack source, int page, int pageCount, int previousPage, int nextPage) {
        return text(source, "text.sculkprotect.footer.search", pageArrow(source, "backward", previousPage),
                Component.literal(Integer.toString(page)).withStyle(style("primaryVariant")),
                Component.literal(Integer.toString(pageCount)).withStyle(style("primaryVariant")),
                pageArrow(source, "forward", nextPage)).withStyle(style("primary"));
    }

    private Component pageArrow(CommandSourceStack source, String direction, int targetPage) {
        String key = "text.sculkprotect.footer.page_" + direction;
        MutableComponent arrow = text(source, key);
        if (targetPage > 0) {
            arrow.withStyle(style("primaryVariant").withHoverEvent(new HoverEvent(
                    HoverEvent.Action.SHOW_TEXT, text(source, key + ".hover"))).withClickEvent(new ClickEvent(
                    ClickEvent.Action.RUN_COMMAND, "/sculkprotect page " + targetPage)));
        }
        return arrow;
    }

    public Component playerLine(CommandSourceStack source, String name, Instant first, Instant last) {
        return text(source, "text.sculkprotect.player.result", Component.literal(name).withStyle(style("light")),
                timeAgo(source, first).withStyle(style("primaryVariant")),
                timeAgo(source, last).withStyle(style("primaryVariant"))).withStyle(style("secondary"));
    }

    private MutableComponent timeAgo(CommandSourceStack source, Instant instant) {
        long seconds = Duration.between(instant, Instant.now()).getSeconds();
        long days = seconds / 86400;
        long hours = seconds / 3600;
        long minutes = seconds / 60;
        String amount = days > 0 ? days + "d" : hours > 0 ? hours + "h" : minutes > 0 ? minutes + "m" : seconds + "s";
        return text(source, "text.sculkprotect.action_message.time_diff", amount);
    }

    private String exactTime(Instant instant) {
        ZoneId zone = config.values().search().timeZone();
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM).withLocale(Locale.getDefault())
                .withZone(zone).format(instant);
    }

    private Style style(String palette) {
        if (palette == null) return Style.EMPTY;
        SculkProtectConfig.Colors colors = config.values().colors();
        int value = switch (palette) {
            case "primary" -> colors.primary();
            case "primaryVariant" -> colors.primaryVariant();
            case "secondary" -> colors.secondary();
            case "secondaryVariant" -> colors.secondaryVariant();
            default -> colors.light();
        };
        return Style.EMPTY.withColor(TextColor.fromRgb(value));
    }
}
