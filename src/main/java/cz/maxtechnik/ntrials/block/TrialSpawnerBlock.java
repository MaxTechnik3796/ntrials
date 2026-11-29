package cz.maxtechnik.ntrials.block;

import cz.maxtechnik.ntrials.block.entity.TrialSpawnerBlockEntity;
import cz.maxtechnik.ntrials.init.other.NTrialsModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class TrialSpawnerBlock extends BaseEntityBlock {
    public static final EnumProperty<SpawnerType> TYPE = EnumProperty.create("type", SpawnerType.class);
    public static final BooleanProperty OMINOUS = BooleanProperty.create("ominous");
    public static final EnumProperty<TrialSpawnerState> STATE = EnumProperty.create("trial_spawner_state", TrialSpawnerState.class);

    public TrialSpawnerBlock() {
        super(Properties.of()
                .sound(SoundType.METAL)
                .strength(50F, 50F)
                .noOcclusion()
                .mapColor(MapColor.COLOR_BLACK)
                .isRedstoneConductor((bs, br, bp) -> false)
                .noLootTable()
                .pushReaction(PushReaction.BLOCK));
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(TYPE, SpawnerType.NORMAL)
                .setValue(OMINOUS, false)
                .setValue(STATE, TrialSpawnerState.INACTIVE));
    }

    @Override
    public @NotNull InteractionResult use(
            @NotNull BlockState state,
            @NotNull Level level,
            @NotNull BlockPos pos,
            @NotNull Player player,
            @NotNull InteractionHand hand,
            @NotNull BlockHitResult hit
    ) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof TrialSpawnerBlockEntity spawner) {
            return spawner.tryUse(serverLevel, player, player.getItemInHand(hand));
        }
        return InteractionResult.PASS;
    }

    @Override
    public void setPlacedBy(
            @NotNull Level level,
            @NotNull BlockPos pos,
            @NotNull BlockState state,
            @Nullable LivingEntity placer,
            @NotNull ItemStack stack
    ) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TrialSpawnerBlockEntity spawner) {
            CompoundTag tag = stack.getTagElement("BlockEntityTag");
            if (tag == null) tag = stack.getTag();
            if (tag != null) {
                spawner.applyPlacementNbt(tag);
            }
        }
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return switch (state.getValue(STATE)) {
            case EJECTING_REWARD -> 8;
            case WAITING_FOR_PLAYERS, ACTIVE -> 4;
            case INACTIVE, COOLDOWN -> 0;
        };
    }

    @Override
    public int getLightBlock(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return 0;
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new TrialSpawnerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            @NotNull Level level,
            @NotNull BlockState state,
            @NotNull BlockEntityType<T> blockEntityType
    ) {
        return createTickerHelper(
                blockEntityType,
                NTrialsModBlockEntities.TRIAL_SPAWNER_BLOCK_ENTITY.get(),
                level.isClientSide
                        ? (lvl, pos, st, be) -> be.tickClient(lvl, pos, st)
                        : (lvl, pos, st, be) -> be.tickServer(lvl)
        );
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TYPE, OMINOUS, STATE);
    }

    public enum SpawnerType implements StringRepresentable {
        NORMAL("normal"),
        BOSS("boss");

        private final String name;

        SpawnerType(String name) {
            this.name = name;
        }

        @Override
        public @NotNull String getSerializedName() {
            return this.name;
        }
    }

    public enum TrialSpawnerState implements StringRepresentable {
        INACTIVE("inactive"),
        COOLDOWN("cooldown"),
        EJECTING_REWARD("ejecting_reward"),
        ACTIVE("active"),
        WAITING_FOR_PLAYERS("waiting_for_players");

        private final String name;

        TrialSpawnerState(String name) {
            this.name = name;
        }

        @Override
        public @NotNull String getSerializedName() {
            return this.name;
        }
    }
}
