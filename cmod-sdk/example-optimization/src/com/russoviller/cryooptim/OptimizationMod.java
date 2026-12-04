package com.russoviller.cryooptim;

import com.russoviller.cryogenic.cmod.api.CryoMod;
import com.russoviller.cryogenic.cmod.api.CryoModApi;
import com.russoviller.cryogenic.cmod.api.CryoModpack;

/**
 * API 3 showcase: modpacks in the "Optimization" tab (Download > Optimization).
 * A mod doesn't need a CryoMods page button to do this: it only adds the modpacks.
 * Tapping one opens its page in the launcher (CurseForge/Modrinth) and the launcher installs it.
 * For a file you host yourself, use CryoModpack.url("id", "https://.../pack.mrpack").
 */
public final class OptimizationMod implements CryoMod {

    @Override
    public void onEnable(CryoModApi api) {
        api.addModpack(CryoModpack.modrinth("fo", "fabulously-optimized")
                .title("Fabulously Optimized")
                .description("Popular performance modpack (Sodium and friends).")
                .loader("Fabric"));
        api.addModpack(CryoModpack.modrinth("so", "simply-optimized")
                .title("Simply Optimized")
                .description("Light optimization modpack with no visual changes.")
                .loader("Fabric"));
    }

    @Override
    public void onDisable() {
        // the modpacks are removed automatically
    }
}
