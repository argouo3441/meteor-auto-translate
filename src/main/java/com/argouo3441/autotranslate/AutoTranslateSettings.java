package com.argouo3441.autotranslate;

import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.misc.BetterChat;

public final class AutoTranslateSettings {
    public static Setting<Boolean> enabled;
    public static Setting<Boolean> ignoreSelf;
    public static Setting<SourceLanguage> fromLanguage;
    public static Setting<Language> toLanguage;
    public static Setting<Boolean> debug;

    private AutoTranslateSettings() {}

    public static boolean isActive() {
        return enabled != null
            && enabled.get()
            && Modules.get().isActive(BetterChat.class);
    }
}
