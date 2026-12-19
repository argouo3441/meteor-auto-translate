package com.argouo3441.autotranslate;

import com.mojang.logging.LogUtils;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import org.slf4j.Logger;

public class AutoTranslateAddon extends MeteorAddon {
    public static final Logger LOG = LogUtils.getLogger();

    @Override
    public void onInitialize() {
        LOG.info("Initializing Auto Translate (BetterChat addon)");

        LanguageSettingWidget.register();

        MeteorClient.EVENT_BUS.subscribe(new TranslateHandler());
    }

    @Override
    public String getPackage() {
        return "com.argouo3441.autotranslate";
    }
}
