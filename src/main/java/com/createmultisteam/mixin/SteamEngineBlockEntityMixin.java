package com.createmultisteam.mixin;

import java.lang.ref.WeakReference;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.createmultisteam.shaft.MultiSteamShaftAccess;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity.RotationDirection;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(SteamEngineBlockEntity.class)
public abstract class SteamEngineBlockEntityMixin extends SmartBlockEntity {

    @Shadow
    protected ScrollOptionBehaviour<RotationDirection> movementDirection;

    @Shadow
    public WeakReference<PoweredShaftBlockEntity> target;

    @Unique
    private boolean cms$userChangedDirection = false;

    @Unique
    private boolean cms$syncingDirection = false;

    protected SteamEngineBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "onDirectionChanged", at = @At("HEAD"))
    private void cms$onDirectionChanged(CallbackInfo ci) {
        if (!this.cms$syncingDirection && this.level != null && !this.level.isClientSide) {
            this.cms$userChangedDirection = true;
        }
    }

    @Inject(method = "getShaft", at = @At("HEAD"), cancellable = true)
    private void cms$getShaft(CallbackInfoReturnable<PoweredShaftBlockEntity> cir) {
        if (this.level == null) {
            cir.setReturnValue(null);
            return;
        }
        BlockState engineState = this.getBlockState();
        if (!AllBlocks.STEAM_ENGINE.has(engineState)) {
            cir.setReturnValue(null);
            return;
        }
        PoweredShaftBlockEntity shaft = this.target.get();
        if (shaft == null
                || shaft.isRemoved()
                || !SteamEngineBlock.isShaftValid(engineState, shaft.getBlockState())
                || !shaft.canBePoweredBy(this.worldPosition)) {
            if (shaft != null) {
                this.target = new WeakReference<>(null);
            }
            shaft = null;
            Direction facing = SteamEngineBlock.getFacing(engineState);
            BlockEntity anyShaftAt = this.level.getBlockEntity(this.worldPosition.relative(facing, 2));
            if (anyShaftAt instanceof PoweredShaftBlockEntity ps
                    && SteamEngineBlock.isShaftValid(engineState, ps.getBlockState())
                    && ps.canBePoweredBy(this.worldPosition)) {
                this.target = new WeakReference<>(shaft = ps);
            }
        }
        cir.setReturnValue(shaft);
    }

    @Inject(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity;getBlockPos()Lnet/minecraft/core/BlockPos;"
            ),
            cancellable = true
    )
    private void cms$onTickInvalidShaft(CallbackInfo ci) {
        PoweredShaftBlockEntity shaft = this.target.get();
        if (shaft instanceof MultiSteamShaftAccess multiShaft) {
            if (!multiShaft.cms$isPoweredBy(this.worldPosition)
                    || multiShaft.cms$getEngineEfficiency(this.worldPosition) == 0f) {
                ci.cancel();
                return;
            }
            Direction facing = SteamEngineBlock.getFacing(this.getBlockState());
            if (this.level != null && this.level.isLoaded(this.worldPosition.relative(facing.getOpposite()))) {
                shaft.update(this.worldPosition, 0, 0);
            }
            ci.cancel();
        }
    }

    @Redirect(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/simibubi/create/content/kinetics/steamEngine/PoweredShaftBlockEntity;update(Lnet/minecraft/core/BlockPos;IF)V",
                    ordinal = 1
            )
    )
    private void cms$redirectShaftUpdate(PoweredShaftBlockEntity shaft, BlockPos sourcePos, int conveyedSpeedLevel, float efficiency) {
        boolean userFlipped = this.cms$userChangedDirection;
        this.cms$userChangedDirection = false;
        if (shaft instanceof MultiSteamShaftAccess multiShaft && efficiency > 0f && conveyedSpeedLevel != 0 && !shaft.hasSource()) {
            if (userFlipped) {
                multiShaft.cms$setPreferredDirection(conveyedSpeedLevel);
            } else {
                int otherDir = multiShaft.cms$getActiveDirectionOtherThan(sourcePos);
                if (otherDir != 0 && (otherDir > 0) != (conveyedSpeedLevel > 0)) {
                    if (this.level != null && !this.level.isClientSide && this.movementDirection != null) {
                        this.cms$syncingDirection = true;
                        try {
                            this.movementDirection.setValue(1 - this.movementDirection.get().ordinal());
                        } finally {
                            this.cms$syncingDirection = false;
                        }
                    }
                    conveyedSpeedLevel = -conveyedSpeedLevel;
                }
            }
        }
        shaft.update(sourcePos, conveyedSpeedLevel, efficiency);
    }

    @Inject(method = "remove", at = @At("HEAD"))
    private void cms$onRemove(CallbackInfo ci) {
        PoweredShaftBlockEntity cached = this.target.get();
        if (cached != null && !cached.isRemoved()) {
            cached.remove(this.worldPosition);
        }
    }
}
