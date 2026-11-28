package com.nolanbaker.pgmodernized.device.fixture;

import com.nolanbaker.pgmodernized.conduit.ChasewayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;

/**
 * A recessed light's block entity: a custom fixture whose design is fixed by its kind, with the
 * block it was set into kept alongside so the model can wear it and breaking can give it back.
 * Everything else, the bulb, the filament, the glow it throws on the floor, the splices behind
 * its three knockouts, is the fixture's.
 */
public class RecessedLightBlockEntity extends CustomFixtureBlockEntity {
    // No initialisers: the superclass constructor builds the circuit first.
    @Nullable
    private BlockState material;

    public RecessedLightBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    private RecessedLightBlock.Kind kind() {
        return getBlockState().getBlock() instanceof RecessedLightBlock block ? block.kind() : RecessedLightBlock.Kind.CAN;
    }

    /** The light's own geometry, by kind; never a player's design. */
    @Override
    public FixtureDesign design() {
        return kind().design();
    }

    @Override
    public ItemStack toItem() {
        return new ItemStack(getBlockState().getBlock());
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return new AABB(worldPosition).inflate(1);
    }

    // ---- the block it was set into ----

    @Nullable
    public BlockState material() {
        return material;
    }

    public void setMaterial(BlockState state) {
        material = state;
        setChanged();
        if(level != null && !level.isClientSide)
            sendData();
    }

    @Override
    public ModelData getModelData() {
        return material == null ? ModelData.EMPTY : ModelData.builder().with(ChasewayBlockEntity.MATERIAL, material).build();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if(material != null)
            tag.put("Material", NbtUtils.writeBlockState(material));
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        var was = material;
        material = null;
        if(tag.contains("Material")) {
            var read = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), tag.getCompound("Material"));
            if(!read.isAir())
                material = read;
        }
        if(clientPacket && level != null && level.isClientSide && material != was) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }
}
