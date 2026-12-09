package net.sculknet.sculkprotect.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.core.SculkProtectRuntime;
import net.sculknet.sculkprotect.message.Messages;

public final class QueryParser {
    private static final List<String> KEYS = List.of("action", "source", "object", "world", "range", "before", "after", "rolledback");
    private static final Set<String> NEGATABLE = Set.of("action", "source", "object", "world");
    private static final Pattern DURATION = Pattern.compile("([0-9]+)([smhdw])");
    private static final SimpleCommandExceptionType INVALID = new SimpleCommandExceptionType(Component.literal("Invalid query parameter"));
    private final SculkProtectRuntime runtime;
    private final Messages messages;

    public QueryParser(SculkProtectRuntime runtime, Messages messages) { this.runtime = runtime; this.messages = messages; }

    public SearchParams parse(CommandSourceStack source, String text) throws CommandSyntaxException {
        var actions = new LinkedHashSet<SearchParams.Filter<String>>();
        var objects = new LinkedHashSet<SearchParams.Filter<ResourceLocation>>();
        var names = new LinkedHashSet<SearchParams.Filter<String>>();
        var players = new LinkedHashSet<SearchParams.Filter<UUID>>();
        var worlds = new LinkedHashSet<SearchParams.Filter<ResourceLocation>>();
        BoundingBox bounds = null;
        boolean localRange = false;
        Instant before = null, after = null;
        Boolean rolled = null;
        StringReader reader = new StringReader(text);
        boolean parsedAny = false;
        while (reader.canRead()) {
            while (reader.canRead() && reader.peek() == ' ') reader.skip();
            if (!reader.canRead()) {
                if (!parsedAny) throw INVALID.createWithContext(reader);
                break;
            }
            parsedAny = true;
            int start = reader.getCursor();
            StringBuilder keyText = new StringBuilder();
            while (reader.canRead() && reader.peek() != ':') {
                char c = reader.read();
                if (c == '\\') {
                    if (!reader.canRead()) throw INVALID.createWithContext(reader);
                    char escaped = reader.read();
                    if (escaped != ':' && escaped != '\\') throw INVALID.createWithContext(reader);
                    keyText.append(escaped);
                } else keyText.append(c);
            }
            if (!reader.canRead()) throw INVALID.createWithContext(reader);
            reader.skip();
            String key = keyText.toString().strip();
            if (!KEYS.contains(key)) throw new CommandSyntaxException(INVALID, Component.literal("Unknown property value: " + key), text, start);
            boolean allowed = true;
            if (NEGATABLE.contains(key) && reader.canRead() && reader.peek() == '!') { allowed = false; reader.skip(); }
            int valueStart = reader.getCursor();
            while (reader.canRead() && reader.peek() != ' ') reader.skip();
            String value = text.substring(valueStart, reader.getCursor());
            if (value.isEmpty()) throw INVALID.createWithContext(reader);
            try {
                switch (key) {
                    case "action" -> { if (!value.matches("[A-Za-z0-9_+.\\-]+")) throw INVALID.createWithContext(reader); actions.add(new SearchParams.Filter<>(value, allowed)); }
                    case "source" -> {
                        if (value.startsWith("@")) names.add(new SearchParams.Filter<>(value.replaceAll("^@+|@+$", ""), allowed));
                        else {
                            var cache = source.getServer().getProfileCache();
                            var profile = cache.get(value);
                            players.add(new SearchParams.Filter<>(profile.map(p -> p.getId()).orElseGet(UUID::randomUUID), allowed));
                        }
                    }
                    case "object" -> {
                        if (value.startsWith("#")) {
                            ResourceLocation id = id(value.substring(1));
                            var access = source.getLevel().getServer().registryAccess();
                            boolean matched = false;
                            var blockTag = access.registryOrThrow(Registries.BLOCK).getTag(TagKey.create(Registries.BLOCK, id));
                            if (blockTag.isPresent()) {
                                matched = true;
                                for (var entry : blockTag.get()) objects.add(new SearchParams.Filter<>(BuiltInRegistries.BLOCK.getKey(entry.value()), allowed));
                            }
                            var itemTag = access.registryOrThrow(Registries.ITEM).getTag(TagKey.create(Registries.ITEM, id));
                            if (itemTag.isPresent()) {
                                matched = true;
                                for (var entry : itemTag.get()) objects.add(new SearchParams.Filter<>(BuiltInRegistries.ITEM.getKey(entry.value()), allowed));
                            }
                            var entityTag = access.registryOrThrow(Registries.ENTITY_TYPE).getTag(TagKey.create(Registries.ENTITY_TYPE, id));
                            if (entityTag.isPresent()) {
                                matched = true;
                                for (var entry : entityTag.get()) objects.add(new SearchParams.Filter<>(BuiltInRegistries.ENTITY_TYPE.getKey(entry.value()), allowed));
                            }
                            if (!matched) throw INVALID.createWithContext(reader);
                        } else objects.add(new SearchParams.Filter<>(id(value), allowed));
                    }
                    case "world" -> worlds.add(new SearchParams.Filter<>(id(value), allowed));
                    case "range" -> {
                        if (value.equals("@global")) {
                            bounds = new BoundingBox(-Integer.MAX_VALUE, -Integer.MAX_VALUE, -Integer.MAX_VALUE,
                                    Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
                            localRange = false;
                        }
                        else {
                            int range = Integer.parseInt(value);
                            if (range < 1) throw INVALID.createWithContext(reader);
                            var pos = source.getPosition(); int extent = range - 1;
                            int x = (int)Math.floor(pos.x()), y = (int)Math.floor(pos.y()), z = (int)Math.floor(pos.z());
                            bounds = new BoundingBox(Math.subtractExact(x, extent), Math.subtractExact(y, extent),
                                    Math.subtractExact(z, extent), Math.addExact(x, extent), Math.addExact(y, extent),
                                    Math.addExact(z, extent));
                            localRange = true;
                        }
                    }
                    case "before", "after" -> { Instant instant = parseDuration(value); if (key.equals("before")) before = instant; else after = instant; }
                    case "rolledback" -> { if (!value.equals("true") && !value.equals("false")) throw INVALID.createWithContext(reader); rolled = Boolean.valueOf(value); }
                }
            } catch (IllegalArgumentException | ArithmeticException ex) { throw INVALID.createWithContext(reader); }
        }
        if (localRange) worlds.add(SearchParams.allow(source.getLevel().dimension().location()));
        return new SearchParams(bounds, before, after, rolled, actions, objects, names, players, worlds);
    }

    private static ResourceLocation id(String value) throws CommandSyntaxException {
        ResourceLocation id = ResourceLocation.tryParse(value);
        if (id == null || id.getPath().isEmpty()) throw INVALID.create();
        return id;
    }

    private static Instant parseDuration(String value) throws CommandSyntaxException {
        Matcher matcher = DURATION.matcher(value);
        long seconds = 0;
        int end = 0;
        while (matcher.find()) {
            if (matcher.start() != end) throw INVALID.create();
            end = matcher.end();
            long n = Long.parseLong(matcher.group(1));
            seconds = Math.addExact(seconds, Math.multiplyExact(n, switch (matcher.group(2).charAt(0)) {
                case 's' -> 1; case 'm' -> 60; case 'h' -> 3600; case 'd' -> 86400; default -> 604800;
            }));
        }
        if (end == 0 || end != value.length()) throw INVALID.create();
        try { return Instant.now().minusSeconds(seconds); }
        catch (RuntimeException ex) { throw INVALID.create(); }
    }

    public void checkSpecificity(CommandSourceStack source, SearchParams params) throws CommandSyntaxException {
        int max = runtime.config().values().search().maxRange();
        String error = params.specificityError(max);
        if (error == null) return;
        if (error.equals("error.sculkprotect.unspecific.range_to_big"))
            throw new CommandSyntaxException(INVALID, messages.text(source, error, max));
        throw new CommandSyntaxException(INVALID, messages.text(source, error));
    }

    public boolean hasFilters(SearchParams p) {
        return p.before()!=null || p.after()!=null || p.rolledBack()!=null || nonempty(p.actions()) || nonempty(p.objects()) || nonempty(p.sourceNames()) || nonempty(p.sourcePlayerIds()) || nonempty(p.worlds());
    }
    private static boolean nonempty(Set<?> set) { return set != null && !set.isEmpty(); }

    public CompletableFuture<Suggestions> suggest(CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        String input = builder.getInput(); int start = builder.getStart();
        int colon = -1;
        for (int i=input.length()-1;i>=0;i--) { if (input.charAt(i)==':') colon=i; if (input.charAt(i)==' ' && colon>=0) break; }
        if (colon<0) return keys(builder, input.substring(input.lastIndexOf(' ')+1).toLowerCase(Locale.ROOT), input.length()-input.substring(input.lastIndexOf(' ')+1).length());
        int keyStart=input.lastIndexOf(' ',colon)+1; String key=input.substring(keyStart,colon); String arg=input.substring(colon+1);
        if (!KEYS.contains(key)) return builder.buildFuture();
        int argStart=colon+1; boolean deny=NEGATABLE.contains(key)&&arg.startsWith("!"); if(deny){arg=arg.substring(1);argStart++;}
        int lastSpace=arg.lastIndexOf(' ');
        if(lastSpace>=0) return keys(builder,input.substring(colon+1+lastSpace+1).toLowerCase(Locale.ROOT),colon+2+lastSpace);
        SuggestionsBuilder out=builder.createOffset(argStart);
        String prefix=arg.toLowerCase(Locale.ROOT);
        switch(key){
            case "action" -> runtime.actions().identifiers().forEach(v->suggestMatch(out,v,prefix));
            case "source" -> { context.getSource().getServer().getPlayerList().getPlayers().forEach(p->suggestMatch(out,p.getGameProfile().getName(),prefix)); var db = runtime.database(); if (db != null) return db.knownSources().thenApply(set->{set.forEach(v->suggestMatch(out,"@"+v,prefix)); return out.build();}); }
            case "object" -> { boolean tag=prefix.startsWith("#"); String p=tag?prefix.substring(1):prefix; var regs=List.of(BuiltInRegistries.ITEM,BuiltInRegistries.BLOCK,BuiltInRegistries.ENTITY_TYPE); if(tag){for(var reg:List.of(net.minecraft.core.registries.Registries.BLOCK,net.minecraft.core.registries.Registries.ITEM,net.minecraft.core.registries.Registries.ENTITY_TYPE)) context.getSource().getServer().registryAccess().registryOrThrow(reg).getTagNames().forEach(t->suggestMatch(out,"#"+t.location(),p));} else regs.forEach(r->r.keySet().forEach(v->suggestMatch(out,v.toString(),p))); }
            case "world" -> context.getSource().getServer().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DIMENSION).keySet().forEach(v->suggestMatch(out,v.toString(),prefix));
            case "rolledback" -> List.of("true","false").forEach(v->suggestMatch(out,v,prefix));
            case "range" -> { suggestMatch(out,"@global",prefix); if(prefix.isEmpty()||prefix.matches("[0-9]+")) for(char c='1';c<='9';c++) out.suggest(arg+c); }
            case "before","after" -> { if(prefix.isEmpty()) for(char c='1';c<='9';c++) for(char u:new char[]{'s','m','h','d','w'}) out.suggest(""+c+u); else if(prefix.matches(".*[1-9]$")) for(char u:new char[]{'s','m','h','d','w'}) out.suggest(arg+u); }
        }
        return out.buildFuture();
    }
    private CompletableFuture<Suggestions> keys(SuggestionsBuilder builder,String prefix,int offset){ SuggestionsBuilder out=builder.createOffset(Math.max(builder.getStart(),offset)); for(String key:KEYS) if(key.startsWith(prefix.toLowerCase(Locale.ROOT))) out.suggest(key+":",messages.text(null,"text.sculkprotect.parameter."+key+".description")); return out.buildFuture(); }
    private static void suggestMatch(SuggestionsBuilder b,String value,String prefix){ String v=value.toLowerCase(Locale.ROOT); if(v.startsWith(prefix)||v.split("[_./]").length>1&&java.util.Arrays.stream(v.split("[_./]")).anyMatch(s->s.startsWith(prefix))) b.suggest(value); }
}
