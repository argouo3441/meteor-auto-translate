package com.argouo3441.autotranslate.mixin;

import com.argouo3441.autotranslate.AutoTranslateSettings;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.settings.StringSetting;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.systems.modules.misc.BetterChat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BetterChat.class, remap = false)
public abstract class BetterChatMixin extends Module {
    public BetterChatMixin(Category category, String name, String description) {
        super(category, name, description);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void autotranslate$addSettings(CallbackInfo ci) {
        SettingGroup sgTranslate = this.settings.createGroup("Auto Translate");

        AutoTranslateSettings.enabled = sgTranslate.add(new BoolSetting.Builder()
            .name("auto-translate")
            .description("Translates incoming chat messages and shows the translation under them.")
            .defaultValue(false)
            .build()
        );

        AutoTranslateSettings.ignoreSelf = sgTranslate.add(new BoolSetting.Builder()
            .name("ignore-self")
            .description("Does not translate your own messages.")
            .defaultValue(true)
            .visible(() -> AutoTranslateSettings.enabled.get())
            .build()
        );

        AutoTranslateSettings.fromLanguage = sgTranslate.add(new StringSetting.Builder()
            .name("from")
            .description("Language to translate from, e.g. de, tr, es. Use \"auto\" to detect it.")
            .defaultValue("auto")
            .visible(() -> AutoTranslateSettings.enabled.get())
            .build()
        );

        AutoTranslateSettings.toLanguage = sgTranslate.add(new StringSetting.Builder()
            .name("to")
            .description("Language to translate into, e.g. en, tr, de, es, zh-CN.")
            .defaultValue("en")
            .visible(() -> AutoTranslateSettings.enabled.get())
            .build()
        );

        AutoTranslateSettings.debug = sgTranslate.add(new BoolSetting.Builder()
            .name("debug")
            .description("Shows a chat message when a translation fails, for example when you are rate limited.")
            .defaultValue(false)
            .visible(() -> AutoTranslateSettings.enabled.get())
            .build()
        );
    }
}
