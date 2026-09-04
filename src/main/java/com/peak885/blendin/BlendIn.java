package com.peak885.blendin;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod(BlendIn.MOD_ID)
public class BlendIn {

    public static final String MOD_ID = "blendin";
    public static final Logger LOGGER = LogUtils.getLogger();

    private BlendIn() {
        LOGGER.info("Blendin is finished loading...");
    }
}