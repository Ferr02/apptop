package com.loreapp.loreapp.dto.response;

import java.util.List;

/**
 * The year of a group in numbers. Categories nobody took part in are left out. To add a statistic, add a
 * category: the app draws whatever comes in the list.
 */
public record WrappedResponse(int year, String groupName, List<Total> totals, List<Category> categories) {

    /** A figure for the whole group ("34 events"). */
    public record Total(String key, String label, long value) {}

    /** A "who did the most" statistic. {@code winners} has several entries only when they tie. */
    public record Category(String key, String title, String unit, long value, List<Winner> winners) {}

    /** A person, an adoptee, a month or a photo. {@code eventId} is set for photos. */
    public record Winner(Long id, String name, String photoUrl, Long eventId) {}
}
