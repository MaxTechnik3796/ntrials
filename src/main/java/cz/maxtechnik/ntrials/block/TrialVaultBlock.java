package cz.maxtechnik.ntrials.block;

import cz.maxtechnik.ntrials.block.entity.TrialVaultBlockEntity;
import cz.maxtechnik.ntrials.init.basic.NTrialsModItems;
import cz.maxtechnik.ntrials.init.other.NTrialsModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@SuppressWarnings("deprecation")
public class TrialVaultBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<VaultType> TYPE = EnumProperty.create("vault_type", VaultType.class);
    public static final EnumProperty<VaultState> STATE = EnumProperty.create("vault_state", VaultState.class);

    public TrialVaultBlock() {
        super(Properties.of()
                .sound(SoundType.METAL)
                .strength(50F, 50F)
                .noOcclusion()
                .mapColor(MapColor.COLOR_BLACK)
                .isRedstoneConductor((bs, br, bp) -> false)
                .noLootTable()
                .pushReaction(PushReaction.BLOCK));
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(TYPE, VaultType.NORMAL)
                .setValue(STATE, VaultState.INACTIVE));
    }

    public enum VaultType implements StringRepresentable {
        NORMAL("normal"),
        OMINOUS("ominous"),
        BOSS("boss");

        private final String name;

        VaultType(String name) {
            this.name = name;
        }

        @Override
        public @NotNull String getSerializedName() {
            return this.name;
        }
    }

    public enum VaultState implements StringRepresentable {
        INACTIVE("inactive"),
        EJECTING("ejecting"),
        ACTIVE("active"),
        UNLOCKING("unlocking");

        private final String name;

        VaultState(String name) {
            this.name = name;
        }

        @Override
        public @NotNull String getSerializedName() {
            return this.name;
        }
    }

    public String getDefaultLootTable(BlockState state) {
        return switch (state.getValue(TYPE)) {
            case NORMAL -> "ntrials:chests/reward";
            case OMINOUS -> "ntrials:chests/reward_ominous";
            case BOSS -> "ntrials:chests/reward_boss";
        };
    }

    public Item getDefaultKey(BlockState state) {
        return switch (state.getValue(TYPE)) {
            case NORMAL -> NTrialsModItems.TRIAL_KEY.get();
            case OMINOUS -> NTrialsModItems.OMINOUS_TRIAL_KEY.get();
            case BOSS -> NTrialsModItems.BOSS_TRIAL_KEY.get();
        };
    }

    @Override
    public @NotNull InteractionResult use(
            @NotNull BlockState state,
            Level level,
            @NotNull BlockPos pos,
            @NotNull Player player,
            @NotNull InteractionHand hand,
            @NotNull BlockHitResult hit
    ) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof TrialVaultBlockEntity vaultEntity) {
            return vaultEntity.tryUnlock(serverLevel, state, player, player.getItemInHand(hand));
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
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TrialVaultBlockEntity vaultEntity) {
            CompoundTag tag = stack.getTagElement("BlockEntityTag");
            if (tag == null) tag = stack.getTag();
            if (tag != null) {
                vaultEntity.applyPlacementNbt(tag);
            }
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TYPE, STATE, FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public @NotNull BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    public @NotNull BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public int getLightBlock(@NotNull BlockState state, @NotNull BlockGetter level, @NotNull BlockPos pos) {
        return 0;
    }

    @Override
    public int getLightEmission(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(STATE) == VaultState.INACTIVE ? 6 : 12;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level,
            @NotNull BlockState state,
            @NotNull BlockEntityType<T> type
    ) {
        return createTickerHelper(
                type,
                NTrialsModBlockEntities.VAULT_BLOCK_ENTITY.get(),
                level.isClientSide
                        ? (lvl, pos, st, be) -> be.tickClient(st)
                        : TrialVaultBlockEntity::serverTick
        );
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(@NotNull BlockPos pos, @NotNull BlockState state) {
        return new TrialVaultBlockEntity(pos, state);
    }

    @Override
    public @NotNull RenderShape getRenderShape(@NotNull BlockState state) {
        return RenderShape.MODEL;
    }
}
