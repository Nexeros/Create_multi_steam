package com.createmultisteam.shaft;

import net.minecraft.core.BlockPos;

/**
 * Duck interface exposed on PoweredShaftBlockEntity via Mixin for multi-engine coordination.
 */
public interface MultiSteamShaftAccess {
    boolean cms$isPoweredBy(BlockPos engineGlobalPos);
    float cms$getEngineEfficiency(BlockPos engineGlobalPos);
    int cms$getActiveDirectionOtherThan(BlockPos engineGlobalPos);
    void cms$setPreferredDirection(int direction);
    int cms$getAttachedEngineCount();
}
