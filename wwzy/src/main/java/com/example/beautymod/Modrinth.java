package com.example.beautymod;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Каталог ресурс-паков с официального API Modrinth. */
public final class Modrinth {
    public record Pack(String id, String title, String author, int downloads) {}

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final String API = "https://api.modrinth.com/v2/";

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    public static volatile String starterStatus = "";
    private static final int STARTER_COUNT = 8;

    /** При первом запуске скачивает самые популярные паки. */
    public static void downloadStarter() {
        Path marker = FabricLoader.getInstance().getConfigDir().resolve("beautymod.starter");
        if (Files.exists(marker)) return;
        starterStatus = "Скачиваю стартовый набор паков...";
        search("").thenCompose(list -> {
            CompletableFuture<?> chain = CompletableFuture.completedFuture(null);
            int count = Math.min(STARTER_COUNT, list.size());
            for (int i = 0; i < count; i++) {
                Pack p = list.get(i);
                int n = i + 1;
                chain = chain.thenCompose(x -> {
                    starterStatus = "Стартовый набор " + n + "/" + count + ": " + p.title();
                    return download(p);
                });
            }
            return chain;
        }).whenComplete((x, error) -> {
            if (error != null) {
                starterStatus = "Набор скачан не весь. Перезапусти игру с интернетом";
                return;
            }
            try {
                Files.writeString(marker, "ok");
                starterStatus = "Стартовый набор скачан. Нажми «Обновить»";
            } catch (Exception e) {
                starterStatus = "Паки скачаны";
            }
        });
    }

    private static HttpRequest request(String url) {
        return HttpRequest.newBuilder(URI.create(url)).header("User-Agent", "beautymod/1.0").build();
    }

    private static CompletableFuture<JsonElement> json(String url) {
        return HTTP.sendAsync(request(url), HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
            return JsonParser.parseString(r.body());
        });
    }

    public static CompletableFuture<List<Pack>> search(String query) {
        String facets = "[[\"project_type:resourcepack\"],[\"versions:1.21.1\"]]";
        String url = API + "search?limit=50&index=" + (query.isBlank() ? "downloads" : "relevance")
                + "&query=" + enc(query) + "&facets=" + enc(facets);
        return json(url).thenApply(root -> {
            List<Pack> list = new ArrayList<>();
            for (JsonElement e : root.getAsJsonObject().getAsJsonArray("hits")) {
                JsonObject o = e.getAsJsonObject();
                list.add(new Pack(o.get("project_id").getAsString(), o.get("title").getAsString(),
                        o.get("author").getAsString(), o.get("downloads").getAsInt()));
            }
            return list;
        });
    }

    /** Скачивает свежую версию пака и возвращает имя файла. */
    public static CompletableFuture<String> download(Pack pack) {
        String url = API + "project/" + pack.id() + "/version?game_versions=" + enc("[\"1.21.1\"]");
        return json(url).thenCompose(root -> {
            var files = root.getAsJsonArray().get(0).getAsJsonObject().getAsJsonArray("files");
            JsonObject file = files.get(0).getAsJsonObject();
            for (JsonElement e : files)
                if (e.getAsJsonObject().get("primary").getAsBoolean()) file = e.getAsJsonObject();
            String name = Path.of(file.get("filename").getAsString()).getFileName().toString();
            Path dir = FabricLoader.getInstance().getGameDir().resolve("resourcepacks");
            if (Files.exists(dir.resolve(name))) return CompletableFuture.completedFuture(name);
            Path part = dir.resolve(name + ".part");
            try { Files.createDirectories(dir); } catch (Exception e) { throw new IllegalStateException(e); }
            return HTTP.sendAsync(request(file.get("url").getAsString()), HttpResponse.BodyHandlers.ofFile(part))
                    .thenApply(r -> {
                        try {
                            if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
                            Files.move(part, dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
                            return name;
                        } catch (Exception e) { throw new IllegalStateException(e); }
                    });
        });
    }
}
