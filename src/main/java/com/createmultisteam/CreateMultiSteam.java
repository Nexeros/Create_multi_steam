package com.createmultisteam;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.fml.common.Mod;

@Mod(CreateMultiSteam.MOD_ID)
public class CreateMultiSteam {
    public static final String MOD_ID = "create_multi_steam";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CreateMultiSteam() {
        LOGGER.info("Create: Multi-Steam initialized");
    }
}
