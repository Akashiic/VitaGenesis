package com.akashiic.netherbench;

import java.util.Map;

import cpw.mods.fml.relauncher.IFMLLoadingPlugin;

/** Loads {@link ProbeTransformer} after FML has renamed the game's methods. */
@IFMLLoadingPlugin.Name("NetherBench")
@IFMLLoadingPlugin.MCVersion("1.7.10")
@IFMLLoadingPlugin.SortingIndex(1100)
@IFMLLoadingPlugin.TransformerExclusions("com.akashiic.netherbench.ProbeTransformer")
public final class NetherBenchPlugin implements IFMLLoadingPlugin {

    @Override
    public String[] getASMTransformerClass() {
        return new String[] { "com.akashiic.netherbench.ProbeTransformer" };
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {}

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
