package com.loreapp.loreapp.dto.response;

/**
 * A song: a search result, or the song of an event. {@code previewUrl} is a 30-second clip chosen by the music
 * service (it cannot be changed); {@code link} opens the whole song in the service's own app.
 */
public record MusicResponse(
    Long trackId,
    String title,
    String artist,
    String coverUrl,
    String previewUrl,
    String link
) {}
