package com.loreapp.loreapp.service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.loreapp.loreapp.dto.response.MusicResponse;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds songs in the free iTunes Search API (no key needed). The app never talks to iTunes: it asks us, so the
 * provider can be changed later without touching the app, and so the song stored in an event is always the one
 * iTunes returned for its id (the client only ever sends an id, never a title or a link).
 * Answers are kept in memory for a few minutes because iTunes limits how many requests it accepts.
 */
@Service
public class MusicService {

    private static final String SEARCH_URL = "https://itunes.apple.com/search?media=music&entity=song&limit=8&country=ES&term=";
    private static final String LOOKUP_URL = "https://itunes.apple.com/lookup?entity=song&country=ES&id=";
    private static final int MAX_QUERY_LENGTH = 100;
    private static final long CACHE_MILLIS = 10 * 60 * 1000L;
    private static final int CACHE_MAX_ENTRIES = 200;

    private record Cached(long at, List<MusicResponse> songs) {}

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper mapper = JsonMapper.builder().build();

    private final Map<String, Cached> cache = new LinkedHashMap<>(64, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) {
            return size() > CACHE_MAX_ENTRIES;
        }
    };

    public List<MusicResponse> search(String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim().replaceAll("\\s+", " ");
        if (query.length() < 2) return List.of();
        if (query.length() > MAX_QUERY_LENGTH) query = query.substring(0, MAX_QUERY_LENGTH);
        return fetch("s:" + query.toLowerCase(),
            SEARCH_URL + URLEncoder.encode(query, StandardCharsets.UTF_8));
    }

    /** The song with this iTunes id, with its data as iTunes gives it. */
    public MusicResponse lookup(long trackId) {
        List<MusicResponse> songs = fetch("l:" + trackId, LOOKUP_URL + trackId);
        if (songs.isEmpty()) throw new RuntimeException("No s'ha trobat aquesta cançó");
        return songs.get(0);
    }

    private List<MusicResponse> fetch(String cacheKey, String url) {
        synchronized (cache) {
            Cached hit = cache.get(cacheKey);
            if (hit != null && System.currentTimeMillis() - hit.at() < CACHE_MILLIS) return hit.songs();
        }
        List<MusicResponse> songs = parse(download(url));
        synchronized (cache) {
            cache.put(cacheKey, new Cached(System.currentTimeMillis(), songs));
        }
        return songs;
    }

    private String download(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
            return response.body();
        } catch (IOException e) {
            throw new RuntimeException("No s'ha pogut consultar el servei de música ara mateix");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("No s'ha pogut consultar el servei de música ara mateix");
        }
    }

    private List<MusicResponse> parse(String body) {
        List<MusicResponse> songs = new ArrayList<>();
        try {
            for (JsonNode r : mapper.readTree(body).path("results")) {
                // Only real songs that have a clip to play.
                if (!"song".equals(r.path("kind").asText()) || r.path("previewUrl").asText().isEmpty()) continue;
                songs.add(new MusicResponse(
                    r.path("trackId").asLong(),
                    r.path("trackName").asText(),
                    r.path("artistName").asText(),
                    r.path("artworkUrl100").asText().replace("100x100bb", "300x300bb"),
                    r.path("previewUrl").asText(),
                    r.path("trackViewUrl").asText()));
            }
        } catch (JacksonException e) {
            throw new RuntimeException("La resposta del servei de música no és vàlida");
        }
        return songs;
    }
}
