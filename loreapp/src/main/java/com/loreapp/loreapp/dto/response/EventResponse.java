package com.loreapp.loreapp.dto.response;

import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.service.DisplayNameService;
import com.loreapp.loreapp.service.MediaStorage;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * {@code music} is null when the event has no song. {@code canSetMusic} tells the viewer whether they may still
 * choose the song: only who created the event, and only during the first 48 hours after creating it.
 */
public record EventResponse(
    Long id,
    String title,
    String description,
    LocalDate eventDate,
    String createdByUsername,
    List<UserSummaryResponse> participants,
    List<AdopteeSummaryResponse> adoptees,
    LocalDateTime createdAt,
    String coverUrl,
    int mediaCount,
    MusicResponse music,
    boolean canSetMusic,
    long totalHearts
) {
    /**
     * {@code names}: the group's active nicknames, from DisplayNameService.names. {@code totalHearts}: the hearts of all
     * the event's photos together.
     */
    public static EventResponse from(Event event, String coverUrl, int mediaCount, MediaStorage storage,
                                     Map<Long, String> names, boolean canSetMusic, long totalHearts) {
        MusicResponse music = event.getMusicTrackId() == null ? null : new MusicResponse(
            event.getMusicTrackId(), event.getMusicTitle(), event.getMusicArtist(),
            event.getMusicCoverUrl(), event.getMusicPreviewUrl(), event.getMusicLink());
        return new EventResponse(
            event.getId(),
            event.getTitle(),
            event.getDescription(),
            event.getEventDate(),
            DisplayNameService.of(event.getCreatedBy(), names),
            event.getParticipants().stream()
                .map(user -> UserSummaryResponse.from(user, storage, DisplayNameService.of(user, names))).toList(),
            event.getAdoptees().stream().map(a -> AdopteeSummaryResponse.from(a, storage)).toList(),
            event.getCreatedAt(),
            coverUrl,
            mediaCount,
            music,
            canSetMusic,
            totalHearts
        );
    }
}
