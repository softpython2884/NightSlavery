package fr.night.slavemc.block.entity;

import fr.night.slavemc.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * État d'une cage (porté par la moitié BASSE uniquement) : qui est enfermé et
 * depuis combien de ticks (progression vers l'asservissement). La logique de
 * confinement/asservissement est branchée en Phase 2c via {@link #serverTick}.
 */
public class CageBlockEntity extends BlockEntity {
    @Nullable
    private UUID occupant;
    private int captureTicks;

    public CageBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CAGE, pos, state);
    }

    @Nullable
    public UUID getOccupant() {
        return occupant;
    }

    public void setOccupant(@Nullable UUID occupant) {
        this.occupant = occupant;
        this.captureTicks = 0;
        setChanged();
    }

    public boolean isEmpty() {
        return occupant == null;
    }

    public int getCaptureTicks() {
        return captureTicks;
    }

    public void setCaptureTicks(int ticks) {
        this.captureTicks = ticks;
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (occupant != null) {
            output.store("occupant", UUIDUtil.CODEC, occupant);
        }
        output.putInt("capture_ticks", captureTicks);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.occupant = input.read("occupant", UUIDUtil.CODEC).orElse(null);
        this.captureTicks = input.getIntOr("capture_ticks", 0);
    }

    /** Tick serveur — logique de cage branchée en Phase 2c. */
    public static void serverTick(Level level, BlockPos pos, BlockState state, CageBlockEntity be) {
        fr.night.slavemc.block.CageLogic.tick(level, pos, state, be);
    }
}
