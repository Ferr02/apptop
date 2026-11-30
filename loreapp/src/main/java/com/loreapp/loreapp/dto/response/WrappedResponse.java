package com.loreapp.loreapp.dto.response;

import java.time.LocalDate;
import java.util.List;

/**
 * The year of a group in numbers. Categories nobody took part in are left out. To add a statistic, add a
 * category: the app draws whatever comes in the list. {@code songs} are the songs of the year's events, in date order,
 * for the soundtrack of the slideshow. {@code topEvents} (best first) and {@code topPhotos} are the most relevant ones,
 * chosen by EventRanking. {@code groupPhoto} is the photo marked as "everybody appears" (null if the year has none): the
 * app shows it as a last slide, whether or not it is among the best photos.
 */
public record WrappedResponse(int year, String groupName, List<Total> totals, List<Category> categories,
                              List<Song> songs, List<TopEvent> topEvents, List<TopPhoto> topPhotos,
                              TopPhoto groupPhoto) {

    /** A relevant event: its cover, its score and the signals that weighed most ({@code reasons}, ready to show). */
    public record TopEvent(Long eventId, String title, LocalDate date, String coverUrl, double score, List<String> reasons) {}

    /** A relevant photo: the big picture for its own slide, and the event it belongs to. */
    public record TopPhoto(Long mediaId, Long eventId, String eventTitle, String photoUrl, long hearts, int comments) {}

    /** A figure for the whole group ("34 events"). */
    public record Total(String key, String label, long value) {}

    /** A "who did the most" statistic. {@code winners} has several entries only when they tie. */
    public record Category(String key, String title, String unit, long value, List<Winner> winners) {}

    /** A person, an adoptee, a month or a photo. {@code eventId} is set for photos. */
    public record Winner(Long id, String name, String photoUrl, Long eventId) {}

    /** The song of one event: a 30 second preview the app can play. */
    public record Song(Long eventId, String eventTitle, String title, String artist, String coverUrl, String previewUrl) {}
}
