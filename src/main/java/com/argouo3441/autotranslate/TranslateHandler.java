package com.argouo3441.autotranslate;

import meteordevelopment.meteorclient.events.game.ReceiveMessageEvent;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public class TranslateHandler {
    private static final String TAG = "[Translated]";

    private static final Pattern TIMESTAMP = Pattern.compile("^<\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s?[AaPp][Mm])?>\\s*");
    private static final Pattern SPAM_SUFFIX = Pattern.compile("\\s\\(x\\d+\\)\\s*$");
    private static final Pattern SENDER_SPLIT = Pattern.compile("^.{1,48}?[>:»›]\\s+(.+)$", Pattern.DOTALL);

    @EventHandler(priority = EventPriority.LOWEST)
    private void onReceiveMessage(ReceiveMessageEvent event) {
        if (event.isCancelled() || !AutoTranslateSettings.isActive()) return;

        String raw = event.getMessage().getString();
        if (raw.contains(TAG) || raw.startsWith("[Meteor]")) return;

        String text = SPAM_SUFFIX.matcher(TIMESTAMP.matcher(raw).replaceFirst("")).replaceFirst("");

        if (AutoTranslateSettings.ignoreSelf.get() && isOwnMessage(text)) return;

        String body = extractBody(text).trim();
        if (body.length() < 2) return;

        String from = AutoTranslateSettings.fromLanguage.get().trim();
        if (from.isEmpty()) from = "auto";
        String target = AutoTranslateSettings.toLanguage.get().trim();
        if (target.isEmpty()) target = "en";

        if (from.equalsIgnoreCase(target)) return;

        Translator.translateAsync(body, from, target).thenAccept(result -> {
            if (result == null) return;

            Component line = Component.literal(TAG + " ")
                .withStyle(ChatFormatting.DARK_AQUA)
                .append(Component.literal(result.text()).withStyle(ChatFormatting.GRAY))
                .append(Component.literal(" (" + result.sourceLang() + ")").withStyle(ChatFormatting.DARK_GRAY));

            mc.execute(() -> ChatUtils.sendMsg(line));
        });
    }

    private static boolean isOwnMessage(String text) {
        if (mc.player == null) return false;
        String name = mc.player.getName().getString();
        if (name.isEmpty()) return false;

        Pattern own = Pattern.compile(
            "^(?:\\[[^\\]]*\\]\\s*)*<?(?:\\[[^\\]]*\\]\\s*)*" + Pattern.quote(name) + "\\b",
            Pattern.CASE_INSENSITIVE
        );
        return own.matcher(text).find();
    }

    private static String extractBody(String text) {
        Matcher m = SENDER_SPLIT.matcher(text);
        return m.matches() ? m.group(1) : text;
    }
}
