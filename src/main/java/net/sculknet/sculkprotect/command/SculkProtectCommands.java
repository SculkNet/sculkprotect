package net.sculknet.sculkprotect.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import me.lucko.fabric.api.permissions.v0.Permissions;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.sculknet.sculkprotect.SculkProtect;
import net.sculknet.sculkprotect.action.ActionRecord;
import net.sculknet.sculkprotect.action.ActionType;
import net.sculknet.sculkprotect.api.SearchParams;
import net.sculknet.sculkprotect.api.SearchResult;
import net.sculknet.sculkprotect.core.SculkProtectRuntime;
import net.sculknet.sculkprotect.database.ActionDatabase;
import net.sculknet.sculkprotect.hook.HookContext;
import net.sculknet.sculkprotect.message.Messages;
import net.sculknet.sculkprotect.preview.PreviewService;
import net.sculknet.sculkprotect.util.SerializationHelper;
import org.slf4j.Logger;

public final class SculkProtectCommands {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int REVERSAL_BATCH_LIMIT = 256;
    private static final long REVERSAL_TICK_BUDGET_NANOS = 15_000_000L;
    private final SculkProtectRuntime runtime;
    private final Messages messages;
    private final QueryParser queries;
    private final PreviewService previews;
    private final Set<UUID> inspecting = ConcurrentHashMap.newKeySet();
    private final Map<String, SearchParams> cachedSearch = new ConcurrentHashMap<>();
    private CompletableFuture<Void> reversalTail = CompletableFuture.completedFuture(null);
    private PendingReversal activeReversal;
    private ResultOutput networkOutput = (player, result) -> false;

    public SculkProtectCommands(SculkProtectRuntime runtime, Messages messages, QueryParser queries, PreviewService previews) {
        this.runtime = runtime;
        this.messages = messages;
        this.queries = queries;
        this.previews = previews;
    }

    public void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> register(dispatcher));
        AttackBlockCallback.EVENT.register((player, world, hand, pos, direction) -> inspectClick(player, pos));
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> hand == InteractionHand.MAIN_HAND
                ? inspectClick(player, hit.getBlockPos().relative(hit.getDirection())) : InteractionResult.PASS);
        ServerTickEvents.END_SERVER_TICK.register(server -> tickReversal());
    }

    public void clear() {
        inspecting.clear();
        cachedSearch.clear();
        PendingReversal pending = activeReversal;
        activeReversal = null;
        if (pending != null) {
            pending.completion.complete(List.copyOf(pending.successful));
        }
    }

    public void setNetworkOutput(ResultOutput output) {
        networkOutput = output;
    }

    public void cache(CommandSourceStack source, SearchParams params) {
        cachedSearch.put(source.getTextName(), params);
    }

    private void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        int purgeLevel = runtime.config().values().search().purgePermissionLevel();
        var root = Commands.literal("sculkprotect").requires(source -> allowed(source, "root", 3));
        add(root, protectedCommand("inspect", "inspect", 3)
                .executes(context -> inspectToggle(context.getSource(), null))
                .then(Commands.literal("on").executes(context -> inspectToggle(context.getSource(), true)))
                .then(Commands.literal("off").executes(context -> inspectToggle(context.getSource(), false)))
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(context -> inspect(context.getSource(), BlockPosArgument.getBlockPos(context, "pos")))), "i");
        add(root, protectedCommand("search", "search", 3).then(query((source, params) -> search(source, params, null))), "s");
        root.then(protectedCommand("near", "search", 3)
                .executes(context -> near(context.getSource(), 5))
                .then(Commands.argument("range", IntegerArgumentType.integer(1))
                        .executes(context -> near(context.getSource(), IntegerArgumentType.getInteger(context, "range")))));
        add(root, Commands.literal("page").then(Commands.argument("number", IntegerArgumentType.integer(1))
                .executes(context -> page(context.getSource(), IntegerArgumentType.getInteger(context, "number")))), "pg");
        add(root, protectedCommand("rollback", "rollback", 3).then(query((source, params) -> reverseCommand(source, params, false))), "rb");
        add(root, protectedCommand("preview", "preview", 3)
                .then(Commands.literal("rollback").then(query((source, params) -> preview(source, params, false))))
                .then(Commands.literal("restore").then(query((source, params) -> preview(source, params, true))))
                .then(Commands.literal("apply").executes(context -> previewEnd(context.getSource(), true)))
                .then(Commands.literal("cancel").executes(context -> previewEnd(context.getSource(), false))), "pv");
        root.then(protectedCommand("restore", "rollback", 3).then(query((source, params) -> reverseCommand(source, params, true))));
        root.then(protectedCommand("status", "status", 3).executes(context -> status(context.getSource())));
        root.then(protectedCommand("tp", "tp", 3).then(Commands.argument("world", DimensionArgument.dimension())
                .then(Commands.argument("location", BlockPosArgument.blockPos()).executes(this::teleport))));
        root.then(protectedCommand("purge", "purge", purgeLevel).then(query(this::purge)));
        root.then(protectedCommand("player", "player", 3).then(Commands.argument("profiles", StringArgumentType.greedyString())
                .executes(this::player)));
        LiteralCommandNode<CommandSourceStack> node = dispatcher.register(root);
        dispatcher.register(Commands.literal("sp").requires(node.getRequirement()).redirect(node));
        for (var extension : SculkProtect.getApi().extensions().commandExtensions()) {
            for (var builder : extension.registerSubcommands()) node.addChild(builder.build());
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> protectedCommand(String name, String permission, int fallback) {
        return Commands.literal(name).requires(source -> allowed(source, permission, fallback));
    }

    private static boolean allowed(CommandSourceStack source, String permission, int fallback) {
        return Permissions.check(source, "sculkprotect.commands." + permission, fallback);
    }

    private static void add(LiteralArgumentBuilder<CommandSourceStack> root,
                            LiteralArgumentBuilder<CommandSourceStack> original, String alias) {
        var target = original.build();
        root.then(target);
        var copy = new LiteralCommandNode<>(alias, target.getCommand(), target.getRequirement(),
                target.getRedirect(), target.getRedirectModifier(), target.isFork());
        target.getChildren().forEach(copy::addChild);
        root.then(copy);
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> query(QueryCommand command) {
        return Commands.argument("params", StringArgumentType.greedyString()).suggests(queries::suggest)
                .executes(context -> {
                    CommandSourceStack source = context.getSource();
                    return command.run(source, queries.parse(source, StringArgumentType.getString(context, "params")));
                });
    }

    private InteractionResult inspectClick(Player player, BlockPos pos) {
        if (player instanceof ServerPlayer serverPlayer && inspecting.contains(player.getUUID())) {
            inspect(serverPlayer.createCommandSourceStack(), pos);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private int inspectToggle(CommandSourceStack source, Boolean requested) throws CommandSyntaxException {
        UUID player = source.getPlayerOrException().getUUID();
        boolean enable = requested == null ? !inspecting.contains(player) : requested;
        if (enable) inspecting.add(player);
        else inspecting.remove(player);
        String key = enable ? "text.sculkprotect.inspect.on" : "text.sculkprotect.inspect.off";
        Component mode = messages.text(source, key).copy().withStyle(enable ? ChatFormatting.GREEN : ChatFormatting.RED);
        feedback(source, "text.sculkprotect.inspect.toggle", false, mode);
        return 1;
    }

    private int inspect(CommandSourceStack source, BlockPos pos) {
        ServerLevel world = source.getLevel();
        BlockPos other = otherHalf(world.getBlockState(pos), pos);
        SearchParams params = SearchParams.builder().bounds(BoundingBox.fromCorners(pos, other))
                .worlds(Set.of(SearchParams.allow(world.dimension().location()))).build();
        return search(source, params, pos);
    }

    private static BlockPos otherHalf(BlockState state, BlockPos pos) {
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            return pos.relative(ChestBlock.getConnectedDirection(state));
        }
        if (state.getBlock() instanceof DoorBlock) {
            return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        }
        if (state.getBlock() instanceof BedBlock) {
            var facing = state.getValue(BedBlock.FACING);
            return pos.relative(state.getValue(BedBlock.PART) == BedPart.FOOT ? facing : facing.getOpposite());
        }
        return pos;
    }

    private int near(CommandSourceStack source, int range) throws CommandSyntaxException {
        int maxRange = runtime.config().values().search().maxRange();
        if (maxRange > 0 && range > maxRange) {
            throw new SimpleCommandExceptionType(
                    messages.text(source, "error.sculkprotect.unspecific.range_to_big", maxRange)).create();
        }
        var pos = source.getPosition();
        int extent = range - 1;
        int x = (int) Math.floor(pos.x());
        int y = (int) Math.floor(pos.y());
        int z = (int) Math.floor(pos.z());
        BoundingBox bounds = new BoundingBox(x - extent, y - extent, z - extent, x + extent, y + extent, z + extent);
        SearchParams params = SearchParams.builder()
                .bounds(bounds)
                .worlds(Set.of(SearchParams.allow(source.getLevel().dimension().location())))
                .build();
        return search(source, params, null);
    }

    private int search(CommandSourceStack source, SearchParams params, BlockPos position) {
        cache(source, params);
        complete(source, db().search(params, 1, pageSize()), result -> {
            if (result.actions().isEmpty()) failure(source, "error.sculkprotect.command.no_results");
            else results(source, result, position);
        });
        return 1;
    }

    private int page(CommandSourceStack source, int page) {
        SearchParams params = cachedSearch.get(source.getTextName());
        if (params == null) {
            failure(source, "error.sculkprotect.no_cached_params");
            return -1;
        }
        complete(source, db().search(params, page, pageSize()), result -> {
            if (page > result.totalPages()) failure(source, "error.sculkprotect.no_more_pages");
            else results(source, result, null);
        });
        return 1;
    }

    public void chatResults(CommandSourceStack source, SearchResult result, BlockPos position) {
        source.sendSuccess(() -> messages.searchHeader(source, position), false);
        for (ActionRecord action : result.actions()) {
            ItemStack stack = ItemStack.EMPTY;
            if (action.identifier().startsWith("item-")) {
                stack = SerializationHelper.loadItemStack(action.extraData(), source.registryAccess());
            } else if (action.identifier().equals("entity-change")) {
                stack = SerializationHelper.loadEntityChangeItem(action.extraData(), source.registryAccess());
            }
            Component line = messages.actionLine(source, action, stack);
            source.sendSuccess(() -> line, false);
        }
        int page = result.page();
        source.sendSuccess(() -> messages.searchFooter(source, page, result.totalPages(),
                page > 1 ? page - 1 : 0, page < result.totalPages() ? page + 1 : 0), false);
    }

    private void results(CommandSourceStack source, SearchResult result, BlockPos position) {
        if (source.getEntity() instanceof ServerPlayer player && networkOutput.send(player, result)) return;
        chatResults(source, result, position);
    }

    private int reverseCommand(CommandSourceStack source, SearchParams params, boolean restore) throws CommandSyntaxException {
        queries.checkSpecificity(source, params);
        reverse(source, params, restore, true);
        return 1;
    }

    public synchronized CompletableFuture<Void> reverse(CommandSourceStack source, SearchParams params,
                                                        boolean restore, boolean announce) {
        ActionDatabase database = db();
        CompletableFuture<Void> operation = reversalTail.handle((ignored, error) -> null)
                .thenCompose(ignored -> database.selectReversal(params, restore))
                .thenCompose(records -> startReversal(source, records, restore, announce))
                .thenCompose(ids -> ids.isEmpty() ? CompletableFuture.completedFuture(null)
                        : database.setRolledBack(ids, !restore));
        reversalTail = operation;
        if (announce) complete(source, operation, ignored -> { });
        return operation;
    }

    private CompletableFuture<List<Integer>> startReversal(CommandSourceStack source, List<ActionRecord> records,
                                                           boolean restore, boolean announce) {
        CompletableFuture<List<Integer>> completion = new CompletableFuture<>();
        source.getServer().execute(() -> {
            if (records.isEmpty()) {
                if (announce) {
                    failure(source, "error.sculkprotect.command.no_results");
                }
                completion.complete(List.of());
                return;
            }
            String key = restore ? "text.sculkprotect.restore." : "text.sculkprotect.rollback.";
            if (announce) {
                feedback(source, key + "start", true, records.size());
            }
            activeReversal = new PendingReversal(source, records, restore, announce, key, completion);
            tickReversal();
        });
        return completion;
    }

    private void tickReversal() {
        PendingReversal job = activeReversal;
        if (job == null) {
            return;
        }
        long deadline = System.nanoTime() + REVERSAL_TICK_BUDGET_NANOS;
        int processed = 0;
        while (job.index < job.records.size() && processed < REVERSAL_BATCH_LIMIT) {
            ActionRecord record = job.records.get(job.index++);
            ActionType action = runtime.actions().get(record.identifier());
            boolean success = false;
            if (action != null) {
                try {
                    success = HookContext.withoutCapture(() -> job.restore
                            ? action.restore(record, job.source.getServer())
                            : action.rollback(record, job.source.getServer()));
                } catch (RuntimeException error) {
                    LOGGER.warn("Could not reverse action {}", record.id(), error);
                }
            }
            if (success) {
                job.successful.add(record.id());
            } else {
                job.failed.merge(record.identifier(), 1, Integer::sum);
            }
            processed++;
            if (System.nanoTime() >= deadline) {
                break;
            }
        }
        if (job.index >= job.records.size()) {
            activeReversal = null;
            if (job.announce) {
                job.failed.forEach((type, count) -> feedback(job.source, job.key + "fail", true, type, count));
                feedback(job.source, job.key + "finish", true, job.records.size());
            }
            job.completion.complete(List.copyOf(job.successful));
        }
    }

    private int preview(CommandSourceStack source, SearchParams params, boolean restore) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        queries.checkSpecificity(source, params);
        complete(source, db().selectReversal(params, restore), records -> {
            if (!previews.show(player, params, restore, records)) failure(source, "error.sculkprotect.command.no_results");
        });
        return 1;
    }

    private int previewEnd(CommandSourceStack source, boolean apply) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (apply) {
            PreviewService.Pending preview = previews.takeForApply(player);
            if (preview != null) {
                reverse(source, preview.params(), preview.restore(), true);
                return 1;
            }
        } else if (previews.cancel(player)) return 1;
        failure(source, "error.sculkprotect.no_preview");
        return -1;
    }

    private int purge(CommandSourceStack source, SearchParams params) throws CommandSyntaxException {
        if (!queries.hasFilters(params)) {
            throw new SimpleCommandExceptionType(Component.literal("Specify at least one filter to purge actions.")).create();
        }
        feedback(source, "text.sculkprotect.purge.starting", true);
        complete(source, db().purge(params), count -> feedback(source, "text.sculkprotect.purge.complete", true));
        return 1;
    }

    private int status(CommandSourceStack source) {
        feedback(source, "text.sculkprotect.header.status", false);
        feedback(source, "text.sculkprotect.status.queue", false, runtime.queue().size());
        feedback(source, "text.sculkprotect.status.version", false, version());
        feedback(source, "text.sculkprotect.status.db_type", false, db().databaseType());
        return 1;
    }

    public static String version() {
        return FabricLoader.getInstance().getModContainer("sculkprotect").orElseThrow().getMetadata()
                .getVersion().getFriendlyString();
    }

    private int teleport(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel world = DimensionArgument.getDimension(context, "world");
        BlockPos pos = BlockPosArgument.getBlockPos(context, "location");
        player.teleportTo(world, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), player.getXRot());
        return 1;
    }

    private int player(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        String input = StringArgumentType.getString(context, "profiles").strip();
        if (input.startsWith("@")) {
            var argument = GameProfileArgument.gameProfile().parse(new StringReader(input));
            Set<UUID> ids = argument.getNames(source).stream().map(GameProfile::getId).collect(Collectors.toUnmodifiableSet());
            if (ids.isEmpty()) {
                playerResults(source, List.of());
                return 1;
            }
            complete(source, db().players(ids), rows -> playerResults(source, rows));
            return 1;
        }
        try {
            complete(source, db().players(Set.of(UUID.fromString(input))), rows -> playerResults(source, rows));
        } catch (IllegalArgumentException notUuid) {
            var records = db().playersNamed(input).thenCompose(profiles -> {
                if (profiles.isEmpty()) return CompletableFuture.completedFuture(List.<ActionDatabase.PlayerRecord>of());
                Set<UUID> ids = profiles.stream().map(GameProfile::getId).collect(Collectors.toUnmodifiableSet());
                return db().players(ids);
            });
            complete(source, records, rows -> playerResults(source, rows));
        }
        return 1;
    }

    private void playerResults(CommandSourceStack source, List<ActionDatabase.PlayerRecord> rows) {
        if (rows.isEmpty()) {
            feedback(source, "error.sculkprotect.command.no_results", false);
            return;
        }
        feedback(source, "text.sculkprotect.header.search", false);
        for (ActionDatabase.PlayerRecord row : rows) {
            source.sendSuccess(() -> messages.playerLine(source, row.profile().getName(), row.firstJoin(), row.lastJoin()), false);
        }
    }

    private ActionDatabase db() { return runtime.database(); }
    private int pageSize() { return runtime.config().values().search().pageSize(); }

    private void feedback(CommandSourceStack source, String key, boolean broadcast, Object... args) {
        source.sendSuccess(() -> messages.text(source, key, args), broadcast);
    }

    private void failure(CommandSourceStack source, String key) {
        source.sendFailure(messages.text(source, key));
    }

    private static <T> void complete(CommandSourceStack source, CompletableFuture<T> task, Consumer<T> success) {
        task.whenComplete((value, error) -> source.getServer().execute(() -> {
            if (error == null) success.accept(value);
            else {
                LOGGER.warn("SculkProtect command failed", error);
                source.sendFailure(Component.literal("SculkProtect could not finish this request. Check the server log."));
            }
        }));
    }

    @FunctionalInterface
    private interface QueryCommand {
        int run(CommandSourceStack source, SearchParams params) throws CommandSyntaxException;
    }

    private static final class PendingReversal {
        final CommandSourceStack source;
        final List<ActionRecord> records;
        final boolean restore;
        final boolean announce;
        final String key;
        final CompletableFuture<List<Integer>> completion;
        final List<Integer> successful = new ArrayList<>();
        final Map<String, Integer> failed = new HashMap<>();
        int index;

        PendingReversal(CommandSourceStack source, List<ActionRecord> records, boolean restore,
                        boolean announce, String key, CompletableFuture<List<Integer>> completion) {
            this.source = source;
            this.records = records;
            this.restore = restore;
            this.announce = announce;
            this.key = key;
            this.completion = completion;
        }
    }

    @FunctionalInterface
    public interface ResultOutput {
        boolean send(ServerPlayer player, SearchResult result);
    }
}
