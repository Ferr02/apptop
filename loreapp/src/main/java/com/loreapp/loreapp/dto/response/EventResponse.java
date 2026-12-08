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
 * choose the song: only who created the event, not while it is a plan, and only during the 48 hours from its day.
 * {@code future}: the event is after today (a plan). {@code attendanceOpen}: each member can still mark or unmark
 * themselves as a participant (until the day of the event, that day included). {@code canTestReminders}: the viewer is
 * an administrator and the server has the development test tools on. {@code canEdit}: the viewer may change or delete the
 * event (its creator or the group administrator).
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
    long totalHearts,
    boolean future,
    boolean attendanceOpen,
    boolean canTestReminders,
    Long groupId,
    boolean canEdit
) {
    /**
     * {@code names}: the group's active nicknames, from DisplayNameService.names. {@code totalHearts}: the hearts of all
     * the event's photos together.
     */
    public static EventResponse from(Event event, String coverUrl, int mediaCount, MediaStorage storage,
                                     Map<Long, String> names, boolean canSetMusic, long totalHearts,
                                     boolean canTestReminders, boolean canEdit) {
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
            totalHearts,
            event.isFuture(),
            event.isAttendanceOpen(),
            canTestReminders,
            event.getGroup().getId(),
            canEdit
        );
    }
}
