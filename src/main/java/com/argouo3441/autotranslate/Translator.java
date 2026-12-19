package com.argouo3441.autotranslate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.*;

public final class Translator {
    private static final int MAX_CACHE = 500;
    private static final int MAX_QUEUED = 20;
    private static final long BACKOFF_MS = 60_000;

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build();

    private static final ExecutorService EXECUTOR = new ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS,
        new ArrayBlockingQueue<>(MAX_QUEUED),
        r -> {
            Thread t = new Thread(r, "auto-translate");
            t.setDaemon(true);
            return t;
        },
        new ThreadPoolExecutor.AbortPolicy()
    );

    private static final Map<String, Result> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Result> eldest) {
            return size() > MAX_CACHE;
        }
    };

    private static volatile long blockedUntil = 0;

    private Translator() {}

    public record Result(String text, String sourceLang) {}

    public static final class TranslateException extends Exception {
        private final String tag;
        private final boolean silent;

        public TranslateException(String tag, String reason, boolean silent) {
            super(reason);
            this.tag = tag;
            this.silent = silent;
        }

        public String tag() {
            return tag;
        }

        public boolean silent() {
            return silent;
        }
    }

    public static CompletableFuture<Result> translateAsync(String text, String sourceLang, String targetLang) {
        CompletableFuture<Result> future = new CompletableFuture<>();
        try {
            EXECUTOR.execute(() -> {
                try {
                    future.complete(translate(text, sourceLang, targetLang));
                } catch (Throwable t) {
                    future.completeExceptionally(classify(t));
                }
            });
        } catch (RejectedExecutionException e) {
            future.completeExceptionally(new TranslateException("Queue", "Too many pending translations", false));
        }
        return future;
    }

    private static Result translate(String text, String sourceLang, String targetLang) throws Exception {
        String key = sourceLang + '\0' + targetLang + '\0' + text;
        synchronized (CACHE) {
            if (CACHE.containsKey(key)) return CACHE.get(key);
        }

        if (System.currentTimeMillis() < blockedUntil) {
            throw new TranslateException("Paused", "Translation is paused after a rate limit", true);
        }

        String url = "https://translate.googleapis.com/translate_a/single"
            + "?client=gtx&dt=t"
            + "&sl=" + URLEncoder.encode(sourceLang, StandardCharsets.UTF_8)
            + "&tl=" + URLEncoder.encode(targetLang, StandardCharsets.UTF_8)
            + "&q=" + URLEncoder.encode(text, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .header("User-Agent", "Mozilla/5.0")
            .timeout(Duration.ofSeconds(5))
            .GET()
            .build();

        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());

        int status = response.statusCode();
        if (status != 200) {
            String reason = reasonFor(status);
            if (status == 429 || status == 503) {
                blockedUntil = System.currentTimeMillis() + BACKOFF_MS;
                reason += " (pausing for " + (BACKOFF_MS / 1000) + "s)";
            }
            throw new TranslateException("HTTP " + status, reason, false);
        }

        JsonArray root = JsonParser.parseString(response.body()).getAsJsonArray();

        String detected = "";
        if (root.size() > 2 && root.get(2).isJsonPrimitive()) detected = root.get(2).getAsString();

        Result result;
        if (sameLanguage(detected, targetLang)) {
            result = null;
        } else {
            StringBuilder out = new StringBuilder();
            for (JsonElement chunk : root.get(0).getAsJsonArray()) {
                JsonArray parts = chunk.getAsJsonArray();
                if (!parts.isEmpty() && parts.get(0).isJsonPrimitive()) out.append(parts.get(0).getAsString());
            }
            String translated = out.toString().trim();
            result = translated.isEmpty() || translated.equalsIgnoreCase(text.trim())
                ? null
                : new Result(translated, detected);
        }

        synchronized (CACHE) {
            CACHE.put(key, result);
        }
        return result;
    }

    private static String reasonFor(int status) {
        return switch (status) {
            case 400 -> "Bad request";
            case 403 -> "Request was blocked";
            case 429 -> "Too many HTTP requests";
            case 503 -> "Translation service unavailable";
            default -> "Unexpected response";
        };
    }

    private static TranslateException classify(Throwable t) {
        if (t instanceof TranslateException e) return e;
        if (t instanceof InterruptedException) {
            Thread.currentThread().interrupt();
            return new TranslateException("Interrupted", "Translation was interrupted", true);
        }
        if (t instanceof HttpTimeoutException) {
            return new TranslateException("Timeout", "The translation request timed out", false);
        }
        if (t instanceof IOException) {
            return new TranslateException("Network", "Could not reach the translation service", false);
        }
        if (t instanceof JsonParseException || t instanceof IllegalStateException
            || t instanceof IndexOutOfBoundsException || t instanceof ClassCastException) {
            return new TranslateException("Parse", "Unexpected response from the translation service", false);
        }
        return new TranslateException("Error", t.getClass().getSimpleName(), false);
    }

    private static boolean sameLanguage(String detected, String target) {
        if (detected.isEmpty()) return false;
        if (detected.contains("-") && target.contains("-")) return detected.equalsIgnoreCase(target);
        String a = detected.toLowerCase().split("-")[0];
        String b = target.toLowerCase().split("-")[0];
        return a.equals(b);
    }
}
