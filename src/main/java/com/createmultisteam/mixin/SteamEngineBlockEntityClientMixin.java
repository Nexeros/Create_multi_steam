package com.createmultisteam.mixin;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.createmultisteam.shaft.MultiSteamShaftAccess;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(SteamEngineBlockEntity.class)
public abstract class SteamEngineBlockEntityClientMixin extends SmartBlockEntity {

    protected SteamEngineBlockEntityClientMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Redirect(
            method = "spawnParticles",
            at = @At(
                    value = "FIELD",
                    target = "Lcom/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity;engineEfficiency:F",
                    opcode = Opcodes.GETFIELD
            )
    )
    private float cms$getOwnEfficiency(PoweredShaftBlockEntity shaft) {
        return ((MultiSteamShaftAccess) shaft).cms$getEngineEfficiency(this.worldPosition);
    }
}
