package fr.lapapeterie.casino.table;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * Grande table posée sur plusieurs blocs. FACING = direction regardée par le joueur qui la pose :
 * la table s'étend vers l'avant (croupier au fond) et vers la droite.
 */
public class BigTableBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 31);
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 14, 16);

    public final TableKind kind;
    private final Supplier<BlockEntityType<? extends TableBlockEntity>> type;

    public BigTableBlock(TableKind kind, Supplier<BlockEntityType<? extends TableBlockEntity>> type, Properties p) {
        super(p);
        this.kind = kind;
        this.type = type;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, kind.masterPart()));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, PART);
    }

    // ------------------------------------------------------------- géométrie

    /** Position monde de la case (x, z) de la table, x vers la droite, z vers le fond. */
    public BlockPos cell(BlockPos master, Direction facing, int x, int z) {
        Direction right = facing.getClockWise();
        return master.relative(right, x - kind.masterX).relative(facing, z);
    }

    public BlockPos masterOf(BlockPos pos, BlockState state) {
        int part = state.getValue(PART);
        Direction f = state.getValue(FACING);
        int x = part % kind.width, z = part / kind.width;
        return pos.relative(f.getClockWise(), kind.masterX - x).relative(f, -z);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction f = ctx.getHorizontalDirection();
        BlockPos master = ctx.getClickedPos();
        Level level = ctx.getLevel();
        for (int z = 0; z < kind.depth; z++) {
            for (int x = 0; x < kind.width; x++) {
                BlockPos p = cell(master, f, x, z);
                if (!level.getBlockState(p).canBeReplaced(ctx) || !level.getWorldBorder().isWithinBounds(p)) return null;
            }
        }
        return defaultBlockState().setValue(FACING, f).setValue(PART, kind.masterPart());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (level.isClientSide) return;
        Direction f = state.getValue(FACING);
        for (int z = 0; z < kind.depth; z++) {
            for (int x = 0; x < kind.width; x++) {
                int part = x + z * kind.width;
                if (part == kind.masterPart()) continue;
                level.setBlock(cell(pos, f, x, z), state.setValue(PART, part), 3);
            }
        }
        if (placer instanceof Player p && level.getBlockEntity(pos) instanceof TableBlockEntity be) {
            be.setOwner(p.getUUID());
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) {
            if (state.getValue(PART) == kind.masterPart() && level.getBlockEntity(pos) instanceof TableBlockEntity be) {
                be.refundAll();
            }
            super.onRemove(state, level, pos, newState, moved);
            BlockPos master = masterOf(pos, state);
            Direction f = state.getValue(FACING);
            for (int z = 0; z < kind.depth; z++) {
                for (int x = 0; x < kind.width; x++) {
                    BlockPos p = cell(master, f, x, z);
                    BlockState s = level.getBlockState(p);
                    if (s.is(this) && s.getValue(FACING) == f && !p.equals(pos)) {
                        level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 35);
                    }
                }
            }
        } else {
            super.onRemove(state, level, pos, newState, moved);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos master = masterOf(pos, state);
        if (!level.isClientSide && level.getBlockEntity(master) instanceof TableBlockEntity be) {
            be.open((ServerPlayer) player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == kind.masterPart() ? type.get().create(pos, state) : null;
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> t) {
        if (level.isClientSide || t != type.get()) return null;
        return (l, p, s, be) -> ((TableBlockEntity) be).serverTick();
    }
}
