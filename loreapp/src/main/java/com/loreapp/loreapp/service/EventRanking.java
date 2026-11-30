package com.loreapp.loreapp.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides which events and photos of a year were the most relevant, for the Wrapped. It is plain arithmetic on numbers
 * (no database, no Spring) so it can be tested on its own and the weights can be tuned in one place.
 *
 * An event's score is the sum of several signals, each turned into a number between 0 and 1 and multiplied by a weight
 * (the weights add up to 14):
 * <ul>
 *   <li>participants: the share of the group that was there (3)</li>
 *   <li>conversation: how many different people commented, and how many comments in total (3)</li>
 *   <li>hearts on its photos (3)</li>
 *   <li>photos uploaded, up to ten (2)</li>
 *   <li>how many different people uploaded photos (1)</li>
 *   <li>adoptees involved, up to three (1.5)</li>
 *   <li>having a song (0.5)</li>
 * </ul>
 * Hearts and comments are measured against the best event of the year on a logarithmic scale, so 20 hearts do not weigh
 * 20 times more than 1. Everything that counts people uses DIFFERENT people, so one person cannot inflate an event.
 */
final class EventRanking {

    static final double W_PARTICIPANTS = 3.0;
    static final double W_CONVERSATION = 3.0;
    static final double W_HEARTS = 3.0;
    static final double W_PHOTOS = 2.0;
    static final double W_CONTRIBUTORS = 1.0;
    static final double W_ADOPTEES = 1.5;
    static final double W_SONG = 0.5;

    static final int PHOTOS_THAT_COUNT = 10;
    static final int ADOPTEES_THAT_COUNT = 3;
    /** Inside "conversation": how much is the number of different people, and how much the number of comments. */
    static final double PEOPLE_SHARE_OF_CONVERSATION = 0.6;

    // Photo score: hearts (3) + different people who commented (2) + comments (1).
    static final double PW_HEARTS = 3.0;
    static final double PW_PEOPLE = 2.0;
    static final double PW_COMMENTS = 1.0;

    private EventRanking() {}

    /** The figures of one event. */
    record Stats(long eventId, LocalDate date, int participants, int photos, int contributors,
                 int commenters, int comments, int adoptees, long hearts, boolean song) {}

    /** An event with its score and the three things that weighed most (to show the reader why it is there). */
    record Ranked(Stats stats, double score, List<String> reasons) {}

    /** The figures of one photo. */
    record PhotoStats(long mediaId, long eventId, long hearts, int commenters, int comments) {}

    private record Part(double points, String text) {}

    /** A text of messages*.properties, by its code. */
    interface Texts {
        String get(String code, Object... args);
    }

    /**
     * The events with a score above zero, best first. Ties go to the one with more participants, then to the older one,
     * then to the lower id, so the result is always the same for the same data.
     */
    static List<Ranked> rank(List<Stats> events, int members) {
        return rank(events, members, Messages.base()::get);
    }

    /** {@code texts} writes the reasons in the reader's language. */
    static List<Ranked> rank(List<Stats> events, int members, Texts texts) {
        int people = Math.max(1, members);
        double maxHearts = events.stream().mapToDouble(e -> Math.log1p(e.hearts())).max().orElse(0);
        double maxComments = events.stream().mapToDouble(e -> Math.log1p(e.comments())).max().orElse(0);

        List<Ranked> ranked = new ArrayList<>();
        for (Stats e : events) {
            List<Part> parts = new ArrayList<>();
            parts.add(new Part(W_PARTICIPANTS * share(e.participants(), people),
                texts.get("ranking.participants", e.participants(), people)));
            double conversation = PEOPLE_SHARE_OF_CONVERSATION * share(e.commenters(), people)
                + (1 - PEOPLE_SHARE_OF_CONVERSATION) * scale(Math.log1p(e.comments()), maxComments);
            parts.add(new Part(W_CONVERSATION * conversation, count(texts, "ranking.comments", e.comments())));
            parts.add(new Part(W_HEARTS * scale(Math.log1p(e.hearts()), maxHearts), count(texts, "ranking.hearts", e.hearts())));
            parts.add(new Part(W_PHOTOS * Math.min(e.photos(), PHOTOS_THAT_COUNT) / (double) PHOTOS_THAT_COUNT,
                count(texts, "ranking.photos", e.photos())));
            parts.add(new Part(W_CONTRIBUTORS * share(e.contributors(), people),
                e.contributors() > 1 ? texts.get("ranking.contributors", e.contributors()) : ""));
            parts.add(new Part(W_ADOPTEES * Math.min(e.adoptees(), ADOPTEES_THAT_COUNT) / (double) ADOPTEES_THAT_COUNT,
                count(texts, "ranking.adoptees", e.adoptees())));
            parts.add(new Part(e.song() ? W_SONG : 0, texts.get("ranking.song")));

            double score = parts.stream().mapToDouble(Part::points).sum();
            if (score <= 0) continue;
            ranked.add(new Ranked(e, score, reasons(parts)));
        }
        ranked.sort(Comparator
            .comparingDouble((Ranked r) -> r.score()).reversed()
            .thenComparing(Comparator.comparingInt((Ranked r) -> r.stats().participants()).reversed())
            .thenComparing(r -> r.stats().date(), Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparingLong(r -> r.stats().eventId()));
        return ranked;
    }

    /**
     * NO LONGER USED by the Wrapped: the photos are now chosen by WrappedAlgorithmService (decision 0016). Kept, with its tests,
     * as the previous version.
     *
     * The best photos: by hearts, and by how many different people commented on them. At most {@code perEvent} from each
     * event, so the list is not four pictures of the same night.
     */
    static List<PhotoStats> rankPhotos(List<PhotoStats> photos, int members, int perEvent, int limit) {
        int people = Math.max(1, members);
        double maxHearts = photos.stream().mapToDouble(p -> Math.log1p(p.hearts())).max().orElse(0);
        double maxComments = photos.stream().mapToDouble(p -> Math.log1p(p.comments())).max().orElse(0);

        Map<PhotoStats, Double> scores = new HashMap<>();
        for (PhotoStats p : photos) {
            double score = PW_HEARTS * scale(Math.log1p(p.hearts()), maxHearts)
                + PW_PEOPLE * share(p.commenters(), people)
                + PW_COMMENTS * scale(Math.log1p(p.comments()), maxComments);
            if (score > 0) scores.put(p, score);
        }
        List<PhotoStats> ordered = new ArrayList<>(scores.keySet());
        ordered.sort(Comparator
            .comparingDouble((PhotoStats p) -> scores.get(p)).reversed()
            .thenComparing(Comparator.comparingLong(PhotoStats::hearts).reversed())
            .thenComparingLong(PhotoStats::mediaId));

        List<PhotoStats> chosen = new ArrayList<>();
        Map<Long, Integer> perEventCount = new HashMap<>();
        for (PhotoStats p : ordered) {
            if (chosen.size() >= limit) break;
            if (perEventCount.merge(p.eventId(), 1, Integer::sum) > perEvent) continue;
            chosen.add(p);
        }
        return chosen;
    }

    /** The three signals that gave most points, in that order (the empty and the zero ones are left out). */
    private static List<String> reasons(List<Part> parts) {
        List<Part> useful = new ArrayList<>(parts.stream().filter(p -> p.points() > 0 && !p.text().isEmpty()).toList());
        useful.sort(Comparator.comparingDouble(Part::points).reversed());
        List<String> out = new ArrayList<>();
        for (Part p : useful) {
            if (out.size() >= 3) break;
            out.add(p.text());
        }
        return out;
    }

    /** {@code part / whole}, between 0 and 1. */
    private static double share(int part, int whole) {
        return Math.min(1.0, part / (double) whole);
    }

    /** {@code value / max}, between 0 and 1; 0 when there is nothing to compare with. */
    private static double scale(double value, double max) {
        return max <= 0 ? 0 : Math.min(1.0, value / max);
    }

    private static String count(Texts texts, String code, long n) {
        return n <= 0 ? "" : texts.get(code, n);
    }
}
