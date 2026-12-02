package com.createmultisteam.shaft;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.stress.BlockStressValues;

import net.minecraft.world.level.block.Block;

/**
 * Per-engine power state tracked by a shared PoweredShaftBlockEntity.
 */
public record EngineData(int direction, float efficiency, @Nullable Block capacityKey) {

    public boolean isActive() {
        return efficiency > 0f && capacityKey != null;
    }

    public double combinedCapacity() {
        return capacityKey == null || efficiency <= 0f
                ? 0.0
                : efficiency * BlockStressValues.getCapacity(capacityKey);
    }

    public int speedModifier() {
        return (int) (1 + (efficiency >= 1f ? 3 : Math.min(2, Math.floor(efficiency * 4f))));
    }

    public float generatedSpeed() {
        return combinedCapacity() > 0.0 ? direction * 16f * speedModifier() : 0f;
    }

    public float stressCapacityPerRpm() {
        return isActive() ? (float) (combinedCapacity() / speedModifier()) : 0f;
    }

    public float generatedSpeedMagnitude() {
        return isActive() ? 16f * speedModifier() : 0f;
    }

    public double totalStressUnits() {
        return (double) stressCapacityPerRpm() * generatedSpeedMagnitude();
    }
}
