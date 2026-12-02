package com.createmultisteam.mixin;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.createmultisteam.shaft.EngineData;
import com.createmultisteam.shaft.MultiSteamShaftAccess;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlock;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;

import net.createmod.catnip.nbt.NBTHelper;
import net.createmod.catnip.registry.RegisteredObjectsHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(PoweredShaftBlockEntity.class)
public abstract class PoweredShaftBlockEntityMixin extends GeneratingKineticBlockEntity implements MultiSteamShaftAccess {

    @Shadow
    public BlockPos enginePos;

    @Shadow
    public float engineEfficiency;

    @Shadow
    public int movementDirection;

    @Shadow
    public int initialTicks;

    @Shadow
    public Block capacityKey;

    @Unique
    private static final String CMS_ENGINES_TAG = "MultiSteamEngines";

    @Unique
    private final Map<BlockPos, EngineData> cms$engines = new LinkedHashMap<>();

    @Unique
    private boolean cms$pendingNetworkRefresh = false;

    protected PoweredShaftBlockEntityMixin(BlockEntityType<?> typeIn, BlockPos pos, BlockState state) {
        super(typeIn, pos, state);
    }

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void cms$onUpdate(BlockPos sourcePos, int direction, float efficiency, CallbackInfo ci) {
        ci.cancel();
        if (this.level == null) {
            return;
        }

        BlockPos key = this.worldPosition.subtract(sourcePos);
        EngineData prevEntry = this.cms$engines.get(key);

        Block sourceBlock = this.level.getBlockState(sourcePos).getBlock();
        if (sourceBlock == Blocks.AIR) {
            sourceBlock = null;
        }
        if ((efficiency <= 0f || sourceBlock == null) && prevEntry != null && prevEntry.capacityKey() != null) {
            sourceBlock = prevEntry.capacityKey();
        }

        double prevTotalSU = this.cms$getTotalStressUnits();
        int prevSpeedMod = this.cms$getAggregateSpeedModifier();
        int prevDirection = this.movementDirection;
        float prevAddedCapacity = this.lastCapacityProvided;
        boolean hadOtherActive = this.cms$hasActiveEngineOtherThan(key);

        int effectiveDir = (direction == 0 && prevEntry != null) ? prevEntry.direction() : direction;
        EngineData nextEntry = new EngineData(effectiveDir, efficiency, sourceBlock);

        boolean entryChanged = prevEntry == null
                || prevEntry.direction() != nextEntry.direction()
                || !Mth.equal(prevEntry.efficiency(), nextEntry.efficiency())
                || prevEntry.capacityKey() != nextEntry.capacityKey();

        this.cms$engines.put(key, nextEntry);

        if (this.movementDirection == 0 && efficiency > 0f && effectiveDir != 0) {
            this.movementDirection = effectiveDir;
        } else if (this.cms$engines.size() == 1 && effectiveDir != 0) {
            this.movementDirection = effectiveDir;
        } else if (!hadOtherActive && efficiency > 0f && effectiveDir != 0) {
            // Do not let an inactive/default direction lock out the sole active engine.
            this.movementDirection = effectiveDir;
        } else if (this.hasSource() && efficiency > 0f && effectiveDir != 0) {
            this.movementDirection = effectiveDir;
        }

        this.cms$syncLegacyFields();

        double newTotalSU = this.cms$getTotalStressUnits();
        int newSpeedMod = this.cms$getAggregateSpeedModifier();
        int newDirection = this.movementDirection;
        float expectedSpeedMag = (newTotalSU > 0.0 && newDirection != 0) ? 16f * newSpeedMod : 0f;
        float newAddedCapacity = expectedSpeedMag > 0f ? (float) (newTotalSU / expectedSpeedMag) : 0f;
        boolean networkOutOfSync = !this.hasSource()
                && ((expectedSpeedMag > 0f
                        && (!this.hasNetwork() || !Mth.equal(this.speed, newDirection * expectedSpeedMag)))
                        || (expectedSpeedMag == 0f && this.speed != 0f));

        if (!Mth.equal((float) prevTotalSU, (float) newTotalSU)
                || prevSpeedMod != newSpeedMod
                || prevDirection != newDirection
                || !Mth.equal(prevAddedCapacity, newAddedCapacity)
                || networkOutOfSync) {
            if (!this.level.isClientSide && this.hasNetwork() && !this.getOrCreateNetwork().initialized) {
                // Defer until KineticBlockEntity.initialize() completes on the first tick after chunk load.
                this.cms$pendingNetworkRefresh = true;
            } else {
                this.cms$refreshKineticNetwork();
            }
        } else if (entryChanged && !this.level.isClientSide) {
            this.sendData();
        }
    }

    @Inject(method = "remove", at = @At("HEAD"), cancellable = true)
    private void cms$onRemove(BlockPos sourcePos, CallbackInfo ci) {
        ci.cancel();
        BlockPos key = this.worldPosition.subtract(sourcePos);
        if (this.cms$engines.remove(key) == null) {
            return;
        }
        this.cms$syncLegacyFields();
        this.cms$refreshKineticNetwork();
        if (this.cms$engines.isEmpty()
                && this.level != null
                && !this.level.isClientSide
                && AllBlocks.POWERED_SHAFT.has(this.getBlockState())) {
            this.level.scheduleTick(this.worldPosition, this.getBlockState().getBlock(), 1);
        }
    }

    @Inject(method = "isPoweredBy", at = @At("HEAD"), cancellable = true)
    private void cms$onIsPoweredBy(BlockPos globalPos, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(this.cms$engines.containsKey(this.worldPosition.subtract(globalPos)));
    }

    @Inject(method = "canBePoweredBy", at = @At("HEAD"), cancellable = true)
    private void cms$onCanBePoweredBy(BlockPos globalPos, CallbackInfoReturnable<Boolean> cir) {
        if (this.initialTicks != 0) {
            cir.setReturnValue(false);
            return;
        }
        if (this.cms$isPoweredBy(globalPos)) {
            cir.setReturnValue(true);
            return;
        }
        BlockState shaftState = this.getBlockState();
        if (!shaftState.hasProperty(PoweredShaftBlock.AXIS)) {
            cir.setReturnValue(false);
            return;
        }
        Axis shaftAxis = shaftState.getValue(PoweredShaftBlock.AXIS);
        BlockPos diff = this.worldPosition.subtract(globalPos);
        int dx = Math.abs(diff.getX());
        int dy = Math.abs(diff.getY());
        int dz = Math.abs(diff.getZ());
        boolean validOffset = shaftAxis.choose(dx, dy, dz) == 0
                && (dx + dy + dz == 2)
                && (dx == 2 || dy == 2 || dz == 2);
        cir.setReturnValue(validOffset);
    }

    @Inject(method = "getGeneratedSpeed", at = @At("HEAD"), cancellable = true)
    private void cms$onGetGeneratedSpeed(CallbackInfoReturnable<Float> cir) {
        if (this.cms$getTotalStressUnits() <= 0.0 || this.movementDirection == 0) {
            cir.setReturnValue(0f);
            return;
        }
        cir.setReturnValue((float) (this.movementDirection * 16 * this.cms$getAggregateSpeedModifier()));
    }

    @Inject(method = "calculateAddedStressCapacity", at = @At("HEAD"), cancellable = true)
    private void cms$onCalculateAddedStressCapacity(CallbackInfoReturnable<Float> cir) {
        float generatedSpeed = Math.abs(this.getGeneratedSpeed());
        double totalSU = this.cms$getTotalStressUnits();
        float capacity = (generatedSpeed > 0f && totalSU > 0.0) ? (float) (totalSU / generatedSpeed) : 0f;
        this.lastCapacityProvided = capacity;
        cir.setReturnValue(capacity);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void cms$onTickTail(CallbackInfo ci) {
        if (this.level == null || this.level.isClientSide) {
            return;
        }

        BlockState shaftState = this.getBlockState();
        boolean changed = false;
        if (this.initialTicks == 0 && !this.cms$engines.isEmpty()) {
            Iterator<Map.Entry<BlockPos, EngineData>> it = this.cms$engines.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<BlockPos, EngineData> entry = it.next();
                BlockPos globalPos = this.worldPosition.subtract(entry.getKey());
                if (!this.level.isLoaded(globalPos)) {
                    continue;
                }
                BlockState engineState = this.level.getBlockState(globalPos);
                if (!(engineState.getBlock() instanceof SteamEngineBlock)
                        || !SteamEngineBlock.getShaftPos(engineState, globalPos).equals(this.worldPosition)
                        || !SteamEngineBlock.isShaftValid(engineState, shaftState)) {
                    it.remove();
                    changed = true;
                }
            }
        }

        if (changed) {
            this.cms$syncLegacyFields();
            this.cms$refreshKineticNetwork();
            if (this.cms$engines.isEmpty() && AllBlocks.POWERED_SHAFT.has(shaftState)) {
                this.level.scheduleTick(this.worldPosition, shaftState.getBlock(), 1);
            }
        } else if (this.cms$pendingNetworkRefresh) {
            this.cms$refreshKineticNetwork();
        }
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void cms$onWrite(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (this.cms$engines.isEmpty()) {
            return;
        }
        ListTag list = new ListTag();
        for (Map.Entry<BlockPos, EngineData> entry : this.cms$engines.entrySet()) {
            CompoundTag tag = new CompoundTag();
            tag.put("Pos", NbtUtils.writeBlockPos(entry.getKey()));
            tag.putInt("Direction", entry.getValue().direction());
            tag.putFloat("Power", entry.getValue().efficiency());
            if (entry.getValue().capacityKey() != null) {
                tag.putString("Type", RegisteredObjectsHelper.getKeyOrThrow(entry.getValue().capacityKey()).toString());
            }
            list.add(tag);
        }
        compound.put(CMS_ENGINES_TAG, list);
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void cms$onRead(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket, CallbackInfo ci) {
        if (!clientPacket) {
            this.cms$pendingNetworkRefresh = false;
        }
        this.cms$engines.clear();
        if (compound.contains(CMS_ENGINES_TAG, Tag.TAG_LIST)) {
            ListTag list = compound.getList(CMS_ENGINES_TAG, Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag tag = list.getCompound(i);
                if (!tag.contains("Pos")) {
                    continue;
                }
                BlockPos pos = NBTHelper.readBlockPos(tag, "Pos");
                int dir = tag.getInt("Direction");
                float power = tag.getFloat("Power");
                Block capKey = null;
                if (tag.contains("Type", Tag.TAG_STRING)) {
                    ResourceLocation rl = ResourceLocation.tryParse(tag.getString("Type"));
                    if (rl != null) {
                        capKey = BuiltInRegistries.BLOCK.get(rl);
                        if (capKey == Blocks.AIR) {
                            capKey = null;
                        }
                    }
                }
                this.cms$engines.put(pos, new EngineData(dir, power, capKey));
            }
        } else if (this.enginePos != null && this.capacityKey != null) {
            this.cms$engines.put(this.enginePos, new EngineData(this.movementDirection, this.engineEfficiency, this.capacityKey));
        }
        this.cms$syncLegacyFields();
    }

    @Unique
    private double cms$getTotalStressUnits() {
        double total = 0.0;
        for (EngineData entry : this.cms$engines.values()) {
            total += entry.totalStressUnits();
        }
        return total;
    }

    @Unique
    private void cms$refreshKineticNetwork() {
        this.cms$pendingNetworkRefresh = false;
        this.updateGeneratedRotation();
        float generatedSpeed = this.getGeneratedSpeed();
        if (generatedSpeed == 0f) {
            this.lastCapacityProvided = 0f;
        }
        if (this.level != null && !this.level.isClientSide && this.hasNetwork()) {
            float addedCapacity = generatedSpeed != 0f ? this.calculateAddedStressCapacity() : 0f;
            KineticNetwork network = this.getOrCreateNetwork();
            network.updateCapacityFor(this, addedCapacity);
            network.updateNetwork();
            this.sendData();
        }
    }

    @Unique
    private int cms$getAggregateSpeedModifier() {
        int maxMod = 1;
        for (EngineData entry : this.cms$engines.values()) {
            if (entry.isActive()) {
                maxMod = Math.max(maxMod, entry.speedModifier());
            }
        }
        return maxMod;
    }

    @Unique
    private boolean cms$hasActiveEngineOtherThan(BlockPos excludedKey) {
        for (Map.Entry<BlockPos, EngineData> entry : this.cms$engines.entrySet()) {
            if (!entry.getKey().equals(excludedKey) && entry.getValue().isActive()) {
                return true;
            }
        }
        return false;
    }

    @Unique
    private void cms$syncLegacyFields() {
        if (this.cms$engines.isEmpty()) {
            this.enginePos = null;
            this.engineEfficiency = 0f;
            this.movementDirection = 0;
            this.capacityKey = null;
            return;
        }

        float maxEfficiency = 0f;
        Map.Entry<BlockPos, EngineData> representative = null;
        for (Map.Entry<BlockPos, EngineData> entry : this.cms$engines.entrySet()) {
            EngineData data = entry.getValue();
            if (data.efficiency() > maxEfficiency) {
                maxEfficiency = data.efficiency();
            }
            if (representative == null || (!representative.getValue().isActive() && data.isActive())) {
                representative = entry;
            }
        }

        this.enginePos = representative.getKey();
        this.capacityKey = representative.getValue().capacityKey();
        this.engineEfficiency = maxEfficiency;
        if (this.movementDirection == 0 && representative.getValue().isActive()) {
            this.movementDirection = representative.getValue().direction();
        }
    }

    @Override
    public boolean cms$isPoweredBy(BlockPos engineGlobalPos) {
        return this.cms$engines.containsKey(this.worldPosition.subtract(engineGlobalPos));
    }

    @Override
    public float cms$getEngineEfficiency(BlockPos engineGlobalPos) {
        EngineData data = this.cms$engines.get(this.worldPosition.subtract(engineGlobalPos));
        return data != null ? data.efficiency() : 0f;
    }

    @Override
    public int cms$getActiveDirectionOtherThan(BlockPos engineGlobalPos) {
        BlockPos excludedKey = this.worldPosition.subtract(engineGlobalPos);
        int firstActiveDir = 0;
        for (Map.Entry<BlockPos, EngineData> entry : this.cms$engines.entrySet()) {
            if (entry.getKey().equals(excludedKey)) {
                continue;
            }
            EngineData data = entry.getValue();
            if (data.isActive() && data.direction() != 0) {
                firstActiveDir = data.direction();
                break;
            }
        }
        if (firstActiveDir == 0) {
            return 0;
        }
        // Prefer the shaft's established direction so user flips propagate uniformly across 3+ engines.
        return this.movementDirection != 0 ? this.movementDirection : firstActiveDir;
    }

    @Override
    public void cms$setPreferredDirection(int direction) {
        if (direction != 0 && this.movementDirection != direction) {
            this.movementDirection = direction;
            this.cms$refreshKineticNetwork();
        }
    }

    @Override
    public int cms$getAttachedEngineCount() {
        return this.cms$engines.size();
    }
}
