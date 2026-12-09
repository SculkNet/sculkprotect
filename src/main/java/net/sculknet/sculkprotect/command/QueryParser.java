package net.sculknet.sculkprotect.command;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.core.SculkProtectRuntime;
import net.sculknet.sculkprotect.message.Messages;

public final class QueryParser {
    private static final List<String> KEYS = List.of(
            "action", "source", "object", "world", "range", "before", "after", "rolledback");
    private static final Set<String> NEGATABLE = Set.of("action", "source", "object", "world");
    private static final Pattern DURATION = Pattern.compile("([0-9]+)([smhdw])");
    private static final SimpleCommandExceptionType INVALID = new SimpleCommandExceptionType(
            Component.literal("Invalid query parameter"));
    private final SculkProtectRuntime runtime;
    private final Messages messages;

    public QueryParser(SculkProtectRuntime runtime, Messages messages) {
        this.runtime = runtime;
        this.messages = messages;
    }

    public SearchParams parse(CommandSourceStack source, String text) throws CommandSyntaxException {
        ParsedQuery query = new ParsedQuery();
        StringReader reader = new StringReader(text);
        boolean parsedAny = false;
        while (reader.canRead()) {
            skipSpaces(reader);
            if (!reader.canRead()) {
                if (!parsedAny) {
                    throw INVALID.createWithContext(reader);
                }
                break;
            }
            parsedAny = true;
            String key = readKey(reader, text);
            boolean allowed = readAllowedFlag(reader, key);
            String value = readValue(reader, text);
            applyParameter(source, reader, query, key, value, allowed);
        }
        if (query.localRange) {
            query.worlds.add(SearchParams.allow(source.getLevel().dimension().location()));
        }
        return query.toSearchParams();
    }

    private static void skipSpaces(StringReader reader) {
        while (reader.canRead() && reader.peek() == ' ') {
            reader.skip();
        }
    }

    private static String readKey(StringReader reader, String text) throws CommandSyntaxException {
        int start = reader.getCursor();
        StringBuilder keyText = new StringBuilder();
        while (reader.canRead() && reader.peek() != ':') {
            char c = reader.read();
            if (c == '\\') {
                if (!reader.canRead()) {
                    throw INVALID.createWithContext(reader);
                }
                char escaped = reader.read();
                if (escaped != ':' && escaped != '\\') {
                    throw INVALID.createWithContext(reader);
                }
                keyText.append(escaped);
            } else {
                keyText.append(c);
            }
        }
        if (!reader.canRead()) {
            throw INVALID.createWithContext(reader);
        }
        reader.skip();
        String key = keyText.toString().strip();
        if (!KEYS.contains(key)) {
            throw new CommandSyntaxException(INVALID, Component.literal("Unknown property value: " + key), text, start);
        }
        return key;
    }

    private static boolean readAllowedFlag(StringReader reader, String key) {
        if (NEGATABLE.contains(key) && reader.canRead() && reader.peek() == '!') {
            reader.skip();
            return false;
        }
        return true;
    }

    private static String readValue(StringReader reader, String text) throws CommandSyntaxException {
        int valueStart = reader.getCursor();
        while (reader.canRead() && reader.peek() != ' ') {
            reader.skip();
        }
        String value = text.substring(valueStart, reader.getCursor());
        if (value.isEmpty()) {
            throw INVALID.createWithContext(reader);
        }
        return value;
    }

    private static void applyParameter(CommandSourceStack source, StringReader reader, ParsedQuery query,
                                       String key, String value, boolean allowed) throws CommandSyntaxException {
        try {
            switch (key) {
                case "action" -> parseAction(reader, query, value, allowed);
                case "source" -> parseSource(source, query, value, allowed);
                case "object" -> parseObject(source, reader, query, value, allowed);
                case "world" -> query.worlds.add(new SearchParams.Filter<>(id(value), allowed));
                case "range" -> parseRange(source, reader, query, value);
                case "before" -> query.before = parseDuration(value);
                case "after" -> query.after = parseDuration(value);
                case "rolledback" -> query.rolled = parseRolledBack(reader, value);
            }
        } catch (IllegalArgumentException | ArithmeticException ex) {
            throw INVALID.createWithContext(reader);
        }
    }

    private static void parseAction(StringReader reader, ParsedQuery query, String value, boolean allowed)
            throws CommandSyntaxException {
        if (!value.matches("[A-Za-z0-9_+.\\-]+")) {
            throw INVALID.createWithContext(reader);
        }
        query.actions.add(new SearchParams.Filter<>(value, allowed));
    }

    private static void parseSource(CommandSourceStack source, ParsedQuery query, String value, boolean allowed) {
        if (value.startsWith("@")) {
            query.names.add(new SearchParams.Filter<>(value.replaceAll("^@+|@+$", ""), allowed));
            return;
        }
        var cache = source.getServer().getProfileCache();
        var profile = cache.get(value);
        UUID id = profile.map(p -> p.getId()).orElseGet(UUID::randomUUID);
        query.players.add(new SearchParams.Filter<>(id, allowed));
    }

    private static void parseObject(CommandSourceStack source, StringReader reader, ParsedQuery query,
                                    String value, boolean allowed) throws CommandSyntaxException {
        if (!value.startsWith("#")) {
            query.objects.add(new SearchParams.Filter<>(id(value), allowed));
            return;
        }
        ResourceLocation tagId = id(value.substring(1));
        RegistryAccess access = source.getLevel().getServer().registryAccess();
        boolean matched = addTagEntries(access, Registries.BLOCK, BuiltInRegistries.BLOCK, tagId, allowed, query.objects);
        matched |= addTagEntries(access, Registries.ITEM, BuiltInRegistries.ITEM, tagId, allowed, query.objects);
        matched |= addTagEntries(access, Registries.ENTITY_TYPE, BuiltInRegistries.ENTITY_TYPE, tagId, allowed, query.objects);
        if (!matched) {
            throw INVALID.createWithContext(reader);
        }
    }

    private static <T> boolean addTagEntries(RegistryAccess access, ResourceKey<Registry<T>> key,
                                             Registry<T> builtin, ResourceLocation tagId, boolean allowed,
                                             Set<SearchParams.Filter<ResourceLocation>> target) {
        var tag = access.registryOrThrow(key).getTag(TagKey.create(key, tagId));
        if (tag.isEmpty()) {
            return false;
        }
        for (var entry : tag.get()) {
            target.add(new SearchParams.Filter<>(builtin.getKey(entry.value()), allowed));
        }
        return true;
    }

    private static void parseRange(CommandSourceStack source, StringReader reader, ParsedQuery query, String value)
            throws CommandSyntaxException {
        if (value.equals("@global")) {
            query.bounds = new BoundingBox(-Integer.MAX_VALUE, -Integer.MAX_VALUE, -Integer.MAX_VALUE,
                    Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
            query.localRange = false;
            return;
        }
        int range = Integer.parseInt(value);
        if (range < 1) {
            throw INVALID.createWithContext(reader);
        }
        var pos = source.getPosition();
        int extent = range - 1;
        int x = (int) Math.floor(pos.x());
        int y = (int) Math.floor(pos.y());
        int z = (int) Math.floor(pos.z());
        query.bounds = new BoundingBox(
                Math.subtractExact(x, extent), Math.subtractExact(y, extent), Math.subtractExact(z, extent),
                Math.addExact(x, extent), Math.addExact(y, extent), Math.addExact(z, extent));
        query.localRange = true;
    }

    private static Boolean parseRolledBack(StringReader reader, String value) throws CommandSyntaxException {
        if (!value.equals("true") && !value.equals("false")) {
            throw INVALID.createWithContext(reader);
        }
        return Boolean.valueOf(value);
    }

    private static ResourceLocation id(String value) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocation.tryParse(value);
        if (id == null || id.getPath().isEmpty()) {
            throw INVALID.create();
        }
        return id;
    }

    private static Instant parseDuration(String value) throws CommandSyntaxException {
        Matcher matcher = DURATION.matcher(value);
        long seconds = 0;
        int end = 0;
        while (matcher.find()) {
            if (matcher.start() != end) {
                throw INVALID.create();
            }
            end = matcher.end();
            long n = Long.parseLong(matcher.group(1));
            seconds = Math.addExact(seconds, Math.multiplyExact(n, unitSeconds(matcher.group(2).charAt(0))));
        }
        if (end == 0 || end != value.length()) {
            throw INVALID.create();
        }
        try {
            return Instant.now().minusSeconds(seconds);
        } catch (RuntimeException ex) {
            throw INVALID.create();
        }
    }

    private static long unitSeconds(char unit) {
        return switch (unit) {
            case 's' -> 1;
            case 'm' -> 60;
            case 'h' -> 3600;
            case 'd' -> 86400;
            default -> 604800;
        };
    }

    public void checkSpecificity(CommandSourceStack source, SearchParams params) throws CommandSyntaxException {
        int max = runtime.config().values().search().maxRange();
        String error = specificityError(params, max);
        if (error == null) {
            return;
        }
        if (error.equals("error.sculkprotect.unspecific.range_to_big")) {
            throw new CommandSyntaxException(INVALID, messages.text(source, error, max));
        }
        throw new CommandSyntaxException(INVALID, messages.text(source, error));
    }

    /** Returns the message key for a query that is too broad for a reversal, or null if it is specific enough. */
    public static String specificityError(SearchParams params, int maxRange) {
        BoundingBox bounds = params.bounds();
        if (bounds == null) {
            return "error.sculkprotect.unspecific.range";
        }
        if (!isGlobal(bounds)) {
            long span = Math.max((long) bounds.maxX() - bounds.minX() + 1,
                    Math.max((long) bounds.maxY() - bounds.minY() + 1,
                            (long) bounds.maxZ() - bounds.minZ() + 1));
            if ((span + 1) / 2 > maxRange) {
                return "error.sculkprotect.unspecific.range_to_big";
            }
        }
        if (!nonempty(params.sourceNames()) && !nonempty(params.sourcePlayerIds())
                && params.before() == null && params.after() == null) {
            return "error.sculkprotect.unspecific.source_or_time";
        }
        return null;
    }

    private static boolean isGlobal(BoundingBox box) {
        return box.minX() == -Integer.MAX_VALUE && box.minY() == -Integer.MAX_VALUE
                && box.minZ() == -Integer.MAX_VALUE && box.maxX() == Integer.MAX_VALUE
                && box.maxY() == Integer.MAX_VALUE && box.maxZ() == Integer.MAX_VALUE;
    }

    public boolean hasFilters(SearchParams p) {
        return p.before() != null || p.after() != null || p.rolledBack() != null
                || nonempty(p.actions()) || nonempty(p.objects())
                || nonempty(p.sourceNames()) || nonempty(p.sourcePlayerIds()) || nonempty(p.worlds());
    }

    private static boolean nonempty(Set<?> set) {
        return set != null && !set.isEmpty();
    }

    public CompletableFuture<Suggestions> suggest(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        String input = builder.getInput();
        int colon = findActiveColon(input);
        if (colon < 0) {
            String tail = input.substring(input.lastIndexOf(' ') + 1);
            return keys(builder, tail.toLowerCase(Locale.ROOT), input.length() - tail.length());
        }
        int keyStart = input.lastIndexOf(' ', colon) + 1;
        String key = input.substring(keyStart, colon);
        String arg = input.substring(colon + 1);
        if (!KEYS.contains(key)) {
            return builder.buildFuture();
        }
        int argStart = colon + 1;
        if (NEGATABLE.contains(key) && arg.startsWith("!")) {
            arg = arg.substring(1);
            argStart++;
        }
        int lastSpace = arg.lastIndexOf(' ');
        if (lastSpace >= 0) {
            String tail = input.substring(colon + 1 + lastSpace + 1);
            return keys(builder, tail.toLowerCase(Locale.ROOT), colon + 2 + lastSpace);
        }
        return suggestValues(context, builder.createOffset(argStart), key, arg);
    }

    private static int findActiveColon(String input) {
        int colon = -1;
        for (int i = input.length() - 1; i >= 0; i--) {
            if (input.charAt(i) == ':') {
                colon = i;
            }
            if (input.charAt(i) == ' ' && colon >= 0) {
                break;
            }
        }
        return colon;
    }

    private CompletableFuture<Suggestions> suggestValues(CommandContext<CommandSourceStack> context,
                                                         SuggestionsBuilder out, String key, String arg) {
        String prefix = arg.toLowerCase(Locale.ROOT);
        switch (key) {
            case "action" -> runtime.actions().identifiers().forEach(v -> suggestMatch(out, v, prefix));
            case "source" -> {
                return suggestSources(context, out, prefix);
            }
            case "object" -> suggestObjects(context, out, prefix);
            case "world" -> context.getSource().getServer().registryAccess()
                    .registryOrThrow(Registries.DIMENSION).keySet()
                    .forEach(v -> suggestMatch(out, v.toString(), prefix));
            case "rolledback" -> List.of("true", "false").forEach(v -> suggestMatch(out, v, prefix));
            case "range" -> suggestRange(out, arg, prefix);
            case "before", "after" -> suggestDuration(out, arg, prefix);
        }
        return out.buildFuture();
    }

    private CompletableFuture<Suggestions> suggestSources(CommandContext<CommandSourceStack> context,
                                                          SuggestionsBuilder out, String prefix) {
        context.getSource().getServer().getPlayerList().getPlayers()
                .forEach(p -> suggestMatch(out, p.getGameProfile().getName(), prefix));
        var db = runtime.database();
        if (db == null) {
            return out.buildFuture();
        }
        return db.knownSources().thenApply(set -> {
            set.forEach(v -> suggestMatch(out, "@" + v, prefix));
            return out.build();
        });
    }

    private static void suggestObjects(CommandContext<CommandSourceStack> context,
                                       SuggestionsBuilder out, String prefix) {
        boolean tag = prefix.startsWith("#");
        String query = tag ? prefix.substring(1) : prefix;
        if (tag) {
            var access = context.getSource().getServer().registryAccess();
            for (var reg : List.of(Registries.BLOCK, Registries.ITEM, Registries.ENTITY_TYPE)) {
                access.registryOrThrow(reg).getTagNames()
                        .forEach(t -> suggestMatch(out, "#" + t.location(), query));
            }
            return;
        }
        for (var reg : List.of(BuiltInRegistries.ITEM, BuiltInRegistries.BLOCK, BuiltInRegistries.ENTITY_TYPE)) {
            reg.keySet().forEach(v -> suggestMatch(out, v.toString(), query));
        }
    }

    private static void suggestRange(SuggestionsBuilder out, String arg, String prefix) {
        suggestMatch(out, "@global", prefix);
        if (prefix.isEmpty() || prefix.matches("[0-9]+")) {
            for (char c = '1'; c <= '9'; c++) {
                out.suggest(arg + c);
            }
        }
    }

    private static void suggestDuration(SuggestionsBuilder out, String arg, String prefix) {
        char[] units = {'s', 'm', 'h', 'd', 'w'};
        if (prefix.isEmpty()) {
            for (char c = '1'; c <= '9'; c++) {
                for (char u : units) {
                    out.suggest("" + c + u);
                }
            }
        } else if (prefix.matches(".*[1-9]$")) {
            for (char u : units) {
                out.suggest(arg + u);
            }
        }
    }

    private CompletableFuture<Suggestions> keys(SuggestionsBuilder builder, String prefix, int offset) {
        SuggestionsBuilder out = builder.createOffset(Math.max(builder.getStart(), offset));
        for (String key : KEYS) {
            if (key.startsWith(prefix.toLowerCase(Locale.ROOT))) {
                out.suggest(key + ":", messages.text(null, "text.sculkprotect.parameter." + key + ".description"));
            }
        }
        return out.buildFuture();
    }

    private static void suggestMatch(SuggestionsBuilder b, String value, String prefix) {
        String lower = value.toLowerCase(Locale.ROOT);
        String[] parts = lower.split("[_./]");
        if (lower.startsWith(prefix) || (parts.length > 1 && Arrays.stream(parts).anyMatch(s -> s.startsWith(prefix)))) {
            b.suggest(value);
        }
    }

    private static final class ParsedQuery {
        final Set<SearchParams.Filter<String>> actions = new LinkedHashSet<>();
        final Set<SearchParams.Filter<ResourceLocation>> objects = new LinkedHashSet<>();
        final Set<SearchParams.Filter<String>> names = new LinkedHashSet<>();
        final Set<SearchParams.Filter<UUID>> players = new LinkedHashSet<>();
        final Set<SearchParams.Filter<ResourceLocation>> worlds = new LinkedHashSet<>();
        BoundingBox bounds;
        boolean localRange;
        Instant before;
        Instant after;
        Boolean rolled;

        SearchParams toSearchParams() {
            return new SearchParams(bounds, before, after, rolled, actions, objects, names, players, worlds);
        }
    }
}
