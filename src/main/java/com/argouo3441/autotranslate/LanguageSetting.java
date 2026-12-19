package com.argouo3441.autotranslate;

import meteordevelopment.meteorclient.settings.EnumSetting;
import meteordevelopment.meteorclient.settings.IVisible;
import meteordevelopment.meteorclient.settings.Setting;

import java.util.function.Consumer;

public class LanguageSetting<T extends Enum<?> & LanguageOption> extends EnumSetting<T> {
    private final T[] options;

    @SuppressWarnings("unchecked")
    public LanguageSetting(String name, String description, T defaultValue, Consumer<T> onChanged, Consumer<Setting<T>> onModuleActivated, IVisible visible) {
        super(name, description, defaultValue, onChanged, onModuleActivated, visible);

        options = (T[]) (Object) defaultValue.getDeclaringClass().getEnumConstants();
    }

    public T[] options() {
        return options;
    }

    public static class Builder<T extends Enum<?> & LanguageOption> extends SettingBuilder<Builder<T>, T, LanguageSetting<T>> {
        public Builder() {
            super(null);
        }

        @Override
        public LanguageSetting<T> build() {
            return new LanguageSetting<>(name, description, defaultValue, onChanged, onModuleActivated, visible);
        }
    }
}
