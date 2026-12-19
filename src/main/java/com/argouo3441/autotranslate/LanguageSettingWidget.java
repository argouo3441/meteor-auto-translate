package com.argouo3441.autotranslate;

import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import meteordevelopment.meteorclient.gui.renderer.GuiRenderer;
import meteordevelopment.meteorclient.gui.utils.SettingsWidgetFactory;
import meteordevelopment.meteorclient.gui.widgets.WLabel;
import meteordevelopment.meteorclient.gui.widgets.containers.WHorizontalList;
import meteordevelopment.meteorclient.gui.widgets.containers.WTable;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public final class LanguageSettingWidget {
    private LanguageSettingWidget() {}

    public static void register() {
        SettingsWidgetFactory.registerCustomFactory(
            LanguageSetting.class,
            theme -> (table, setting) -> create(theme, table, (LanguageSetting<?>) setting)
        );
    }

    private static <T extends Enum<?> & LanguageOption> void create(GuiTheme theme, WTable table, LanguageSetting<T> setting) {
        WHorizontalList list = table.add(theme.horizontalList()).expandX().widget();

        WLabel current = list.add(theme.label(setting.get().toString())).widget();

        WButton select = list.add(theme.button("Select")).expandCellX().widget();
        select.action = () -> {
            WidgetScreen screen = new LanguageSelectScreen<>(theme, setting);
            screen.onClosed(() -> current.set(setting.get().toString()));

            mc.gui.setScreen(screen);
        };

        WButton reset = list.add(theme.button(GuiRenderer.RESET)).widget();
        reset.action = () -> {
            setting.reset();
            current.set(setting.get().toString());
        };
        reset.tooltip = "Reset";
    }
}
