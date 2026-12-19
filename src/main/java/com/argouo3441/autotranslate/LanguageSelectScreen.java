package com.argouo3441.autotranslate;

import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.WindowScreen;
import meteordevelopment.meteorclient.gui.widgets.containers.WTable;
import meteordevelopment.meteorclient.gui.widgets.input.WTextBox;
import meteordevelopment.meteorclient.gui.widgets.pressable.WButton;

import java.util.Locale;

public class LanguageSelectScreen<T extends Enum<?> & LanguageOption> extends WindowScreen {
    private final LanguageSetting<T> setting;

    private WTable table;
    private String filterText = "";

    public LanguageSelectScreen(GuiTheme theme, LanguageSetting<T> setting) {
        super(theme, "Select Language");

        this.setting = setting;
    }

    @Override
    public void initWidgets() {
        WTextBox filter = add(theme.textBox("")).minWidth(400).expandX().widget();
        filter.setFocused(true);
        filter.action = () -> {
            filterText = filter.get().trim().toLowerCase(Locale.ROOT);

            table.clear();
            fillTable();
        };

        table = add(theme.table()).expandX().widget();

        fillTable();
    }

    private void fillTable() {
        for (T value : setting.options()) {
            String name = value.toString();

            if (!filterText.isEmpty()
                && !name.toLowerCase(Locale.ROOT).contains(filterText)
                && !value.code().toLowerCase(Locale.ROOT).contains(filterText)) {
                continue;
            }

            table.add(theme.label(name));

            WButton select = table.add(theme.button("Select")).expandCellX().right().widget();
            select.action = () -> {
                setting.set(value);
                onClose();
            };

            table.row();
        }
    }
}
