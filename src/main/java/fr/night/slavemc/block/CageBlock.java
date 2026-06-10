package fr.night.slavemc.block;

import fr.night.slavemc.block.entity.CageBlockEntity;
import fr.night.slavemc.capture.CarryManager;
import fr.night.slavemc.registry.ModBlockEntities;
import fr.night.slavemc.registry.ModItems;
import fr.night.slavemc.state.CaptiveStateManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Cage de capture/détention — bloc de 2 blocs de haut, à collision en CADRE
 * CREUX : on téléporte un captif à l'intérieur, les « barreaux » (collision sur
 * les 4 faces) l'empêchent de sortir, mais le centre est vide (pas d'étouffement,
 * il est visible derrière les barreaux). La moitié BASSE porte le BlockEntity.
 */
public class CageBlock extends Block implements EntityBlock {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    private static final VoxelShape WALLS = Shapes.or(
            Block.box(0, 0, 0, 16, 16, 2),
            Block.box(0, 0, 14, 16, 16, 16),
            Block.box(0, 0, 0, 2, 16, 16),
            Block.box(14, 0, 0, 16, 16, 16));
    private static final VoxelShape LOWER_COLLISION = Shapes.or(WALLS, Block.box(0, 0, 0, 16, 2, 16));
    private static final VoxelShape UPPER_COLLISION = Shapes.or(WALLS, Block.box(0, 14, 0, 16, 16, 16));

    public CageBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF);
    }

    // ------------------------------------------------------------------
    // Placement / casse des 2 moitiés
    // ------------------------------------------------------------------

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() < level.getMaxY() && level.getBlockState(pos.above()).canBeReplaced(context)) {
            return defaultBlockState();
        }
        return null; // pas la place pour la moitié haute
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            return true;
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess tickAccess, BlockPos pos,
                                     Direction direction, BlockPos neighborPos, BlockState neighborState,
                                     RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        boolean towardPair = (half == DoubleBlockHalf.LOWER && direction == Direction.UP)
                || (half == DoubleBlockHalf.UPPER && direction == Direction.DOWN);
        if (towardPair && !(neighborState.is(this) && neighborState.getValue(HALF) != half)) {
            return Blocks.AIR.defaultBlockState(); // l'autre moitié a disparu → on s'efface
        }
        return super.updateShape(state, level, tickAccess, pos, direction, neighborPos, neighborState, random);
    }

    // ------------------------------------------------------------------
    // Interactions (encager / libérer / forcer à la lime)
    // ------------------------------------------------------------------

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
            return InteractionResult.SUCCESS;
        }
        CageBlockEntity cage = entityAt(level, pos, state);
        if (cage == null) {
            return InteractionResult.PASS;
        }
        if (stack.is(ModItems.ESCAPE_FILE)) {
            CageLogic.breakWithFile(sl, pos, state, sp);
            return InteractionResult.SUCCESS;
        }
        if (stack.is(ModItems.SLAVE_KEY)) {
            CageLogic.releaseWithKey(sl, cage, sp, stack);
            return InteractionResult.SUCCESS;
        }
        return handleUse(sl, pos, state, sp, cage);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide() || !(player instanceof ServerPlayer sp) || !(level instanceof ServerLevel sl)) {
            return InteractionResult.SUCCESS;
        }
        CageBlockEntity cage = entityAt(level, pos, state);
        if (cage == null) {
            return InteractionResult.PASS;
        }
        return handleUse(sl, pos, state, sp, cage);
    }

    private InteractionResult handleUse(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player,
                                        CageBlockEntity cage) {
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        if (CarryManager.carriedOf(player) != null) {
            CageLogic.cageCarried(level, lower, cage, player);
            return InteractionResult.SUCCESS;
        }
        if (!cage.isEmpty()) {
            // Le proprio de l'occupant le sort ; sinon c'est verrouillé (clé ou lime).
            if (!CageLogic.ejectByOwner(level, lower, cage, player)) {
                player.displayClientMessage(Component.translatable("slavemc.message.cage_locked"), true);
            }
            return InteractionResult.SUCCESS;
        }
        // Accroupi + clic droit : enferme le prisonnier le plus proche, sinon entre soi-même.
        if (player.isShiftKeyDown()) {
            ServerPlayer prisoner = nearestOwnedCaptive(level, player);
            if (prisoner != null) {
                CageLogic.cagePlayer(level, lower, cage, prisoner, player);
            } else {
                player.teleportTo(lower.getX() + 0.5, lower.getY(), lower.getZ() + 0.5);
                player.displayClientMessage(Component.translatable("slavemc.message.cage_entered"), true);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS; // cage vide, rien à faire → laisse passer (placement)
    }

    /** Le captif (prisonnier/esclave) du joueur le plus proche dans 6 blocs, ou null. */
    private static ServerPlayer nearestOwnedCaptive(ServerLevel level, ServerPlayer owner) {
        ServerPlayer best = null;
        double bestSq = 36.0;
        for (ServerPlayer candidate : level.players()) {
            if (candidate == owner
                    || !CaptiveStateManager.isCaptive(candidate)
                    || !CaptiveStateManager.isOwnedBy(candidate, owner)) {
                continue;
            }
            double d = candidate.distanceToSqr(owner);
            if (d < bestSq) {
                bestSq = d;
                best = candidate;
            }
        }
        return best;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl && sl.getServer() != null) {
            CageBlockEntity cage = entityAt(level, pos, state);
            if (cage != null && !cage.isEmpty()) {
                ServerPlayer occupant = sl.getServer().getPlayerList().getPlayer(cage.getOccupant());
                cage.setOccupant(null);
                if (occupant != null) {
                    occupant.teleportTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    // ------------------------------------------------------------------
    // Formes (cadre creux)
    // ------------------------------------------------------------------

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER_COLLISION : UPPER_COLLISION;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.block(); // contour plein → facile à viser/clic droit
    }

    // ------------------------------------------------------------------
    // BlockEntity (moitié basse)
    // ------------------------------------------------------------------

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new CageBlockEntity(pos, state) : null;
    }

    @Override
    @Nullable
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide() || state.getValue(HALF) != DoubleBlockHalf.LOWER || type != ModBlockEntities.CAGE) {
            return null;
        }
        return (BlockEntityTicker<T>) (BlockEntityTicker<CageBlockEntity>) CageBlockEntity::serverTick;
    }

    /** BlockEntity de la cage pour une position (toujours sur la moitié basse). */
    @Nullable
    public static CageBlockEntity entityAt(Level level, BlockPos pos, BlockState state) {
        BlockPos lower = state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        return level.getBlockEntity(lower) instanceof CageBlockEntity cage ? cage : null;
    }
}
