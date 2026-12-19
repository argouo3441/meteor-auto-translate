package com.argouo3441.autotranslate;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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
        new ThreadPoolExecutor.DiscardPolicy()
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

    public static CompletableFuture<Result> translateAsync(String text, String sourceLang, String targetLang) {
        CompletableFuture<Result> future = new CompletableFuture<>();
        try {
            EXECUTOR.execute(() -> {
                try {
                    future.complete(translate(text, sourceLang, targetLang));
                } catch (Throwable t) {
                    future.complete(null);
                }
            });
        } catch (RejectedExecutionException e) {
            future.complete(null);
        }
        return future;
    }

    private static Result translate(String text, String sourceLang, String targetLang) throws Exception {
        String key = sourceLang + '\0' + targetLang + '\0' + text;
        synchronized (CACHE) {
            if (CACHE.containsKey(key)) return CACHE.get(key);
        }

        if (System.currentTimeMillis() < blockedUntil) return null;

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

        if (response.statusCode() == 429 || response.statusCode() == 503) {
            blockedUntil = System.currentTimeMillis() + BACKOFF_MS;
            return null;
        }
        if (response.statusCode() != 200) return null;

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

    private static boolean sameLanguage(String detected, String target) {
        if (detected.isEmpty()) return false;
        String a = detected.toLowerCase().split("-")[0];
        String b = target.toLowerCase().split("-")[0];
        return a.equals(b);
    }
}
