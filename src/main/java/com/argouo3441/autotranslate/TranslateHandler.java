package com.argouo3441.autotranslate;

import meteordevelopment.meteorclient.events.game.ReceiveMessageEvent;
import meteordevelopment.meteorclient.events.game.SendMessageEvent;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletionException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public class TranslateHandler {
    private static final String TAG = "[Translated]";
    private static final long SENT_WINDOW_MS = 30_000;
    private static final int SENT_MAX = 10;
    private static final int SHORT_MESSAGE = 4;
    private static final int MAX_SHOWN = 20;

    private static final Pattern DEBUG_LINE = Pattern.compile("^\\[[^\\]]+\\]\\s+Could not translate message");

    private static final Pattern TIMESTAMP = Pattern.compile("^<\\d{1,2}:\\d{2}(?::\\d{2})?(?:\\s?[AaPp][Mm])?>\\s*");
    private static final Pattern SPAM_SUFFIX = Pattern.compile("\\s\\(x\\d+\\)\\s*$");
    private static final Pattern SENDER_SPLIT = Pattern.compile("^.{1,48}?[>:»›]\\s+(.+)$", Pattern.DOTALL);

    private record Sent(List<String> candidates, long time) {}

    private final Deque<Sent> sent = new ArrayDeque<>();

    @EventHandler(priority = EventPriority.LOWEST)
    private void onSendMessage(SendMessageEvent event) {
        if (event.isCancelled() || !AutoTranslateSettings.isActive() || !AutoTranslateSettings.ignoreSelf.get()) return;

        List<String> candidates = candidatesFor(event.message);
        if (candidates.isEmpty()) return;

        synchronized (sent) {
            sent.addLast(new Sent(candidates, System.currentTimeMillis()));
            while (sent.size() > SENT_MAX) sent.removeFirst();
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    private void onReceiveMessage(ReceiveMessageEvent event) {
        if (event.isCancelled() || !AutoTranslateSettings.isActive()) return;

        String raw = event.getMessage().getString();
        if (raw.contains(TAG) || raw.startsWith("[Meteor]")) return;

        String text = SPAM_SUFFIX.matcher(TIMESTAMP.matcher(raw).replaceFirst("")).replaceFirst("");
        if (DEBUG_LINE.matcher(text).find()) return;

        Matcher sender = SENDER_SPLIT.matcher(text);
        boolean hasSender = sender.matches();
        String body = (hasSender ? sender.group(1) : text).trim();
        String prefix = hasSender ? text.substring(0, sender.start(1)) : text;

        if (AutoTranslateSettings.ignoreSelf.get() && isOwnMessage(text, prefix, body)) return;

        if (body.length() < 2) return;

        String from = AutoTranslateSettings.fromLanguage.get().trim();
        if (from.isEmpty()) from = "auto";
        String target = AutoTranslateSettings.toLanguage.get().trim();
        if (target.isEmpty()) target = "en";

        if (from.equalsIgnoreCase(target)) return;

        Translator.translateAsync(body, from, target).whenComplete((result, error) -> {
            if (error != null) {
                reportFailure(error, body);
                return;
            }
            if (result == null) return;

            Component line = Component.literal(TAG + " ")
                .withStyle(ChatFormatting.DARK_AQUA)
                .append(Component.literal(result.text()).withStyle(ChatFormatting.GRAY))
                .append(Component.literal(" (" + result.sourceLang() + ")").withStyle(ChatFormatting.DARK_GRAY));

            mc.execute(() -> ChatUtils.sendMsg(line));
        });
    }

    private static void reportFailure(Throwable error, String body) {
        Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
        if (!(cause instanceof Translator.TranslateException failure) || failure.silent()) return;

        String flat = body.replaceAll("\\s+", " ");
        boolean truncated = flat.length() > MAX_SHOWN;
        String shown = truncated ? flat.substring(0, MAX_SHOWN) + "…" : flat;

        String message = "Could not translate message " + shown + (truncated ? " " : ". ") + failure.getMessage();
        Component line = Component.literal("[" + failure.tag() + "] ")
            .withStyle(ChatFormatting.RED)
            .append(Component.literal(message).withStyle(ChatFormatting.GRAY));

        mc.execute(() -> {
            if (AutoTranslateSettings.debug != null && AutoTranslateSettings.debug.get()) ChatUtils.sendMsg(line);
        });
    }

    private boolean isOwnMessage(String text, String prefix, String body) {
        if (mc.player == null) return true;
        String name = mc.player.getName().getString();
        if (name.isEmpty()) return true;

        Pattern nameInPrefix = Pattern.compile(
            "(?<!\\w)" + Pattern.quote(name) + "(?!\\w)",
            Pattern.CASE_INSENSITIVE
        );
        if (nameInPrefix.matcher(prefix).find()) return true;

        return matchesRecentlySent(text.toLowerCase(Locale.ROOT), body.toLowerCase(Locale.ROOT));
    }

    private boolean matchesRecentlySent(String lowerText, String lowerBody) {
        long now = System.currentTimeMillis();
        synchronized (sent) {
            sent.removeIf(s -> now - s.time() > SENT_WINDOW_MS);
            for (Sent s : sent) {
                for (String candidate : s.candidates()) {
                    if (candidate.length() >= SHORT_MESSAGE) {
                        if (lowerText.contains(candidate)) return true;
                    } else if (lowerBody.equals(candidate)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static List<String> candidatesFor(String message) {
        String msg = message.trim();
        if (msg.isEmpty()) return List.of();

        List<String> out = new ArrayList<>();
        out.add(msg.toLowerCase(Locale.ROOT));

        if (msg.startsWith("/")) {
            String[] parts = msg.split("\\s+");
            for (int drop = 1; drop <= 2 && drop < parts.length; drop++) {
                String tail = String.join(" ", Arrays.copyOfRange(parts, drop, parts.length));
                out.add(tail.toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }
}
