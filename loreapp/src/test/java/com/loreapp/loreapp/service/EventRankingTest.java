package com.loreapp.loreapp.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The ranking is plain arithmetic: these tests need no database. */
class EventRankingTest {

    private static EventRanking.Stats event(long id, String date, int participants, int photos, int contributors,
                                            int commenters, int comments, int adoptees, long hearts, boolean song) {
        return new EventRanking.Stats(id, LocalDate.parse(date), participants, photos, contributors,
            commenters, comments, adoptees, hearts, song);
    }

    private static EventRanking.Stats plain(long id, String date, int participants) {
        return event(id, date, participants, 0, 0, 0, 0, 0, 0, false);
    }

    @Test
    void anEventWithEverythingBeatsOneWithLittle() {
        var big = event(1, "2026-03-01", 5, 6, 3, 4, 8, 2, 10, true);
        var small = event(2, "2026-03-02", 1, 1, 1, 0, 0, 0, 0, false);
        var ranked = EventRanking.rank(List.of(small, big), 5);
        assertEquals(1, ranked.get(0).stats().eventId());
        assertTrue(ranked.get(0).score() > ranked.get(1).score());
    }

    @Test
    void theBestPossibleEventScoresFourteen() {
        var perfect = event(1, "2026-03-01", 5, 10, 5, 5, 20, 3, 50, true);
        var ranked = EventRanking.rank(List.of(perfect), 5);
        assertEquals(14.0, ranked.get(0).score(), 1e-9);
    }

    @Test
    void anEventWithNothingIsNotListed() {
        var ranked = EventRanking.rank(List.of(plain(1, "2026-03-01", 0)), 5);
        assertTrue(ranked.isEmpty());
    }

    @Test
    void aLittleButMeaningfulEventStillAppears() {
        // No minimum is required: a few participants is enough to be listed.
        var ranked = EventRanking.rank(List.of(plain(1, "2026-03-01", 2)), 5);
        assertEquals(1, ranked.size());
    }

    @Test
    void oneHeartCountsLessThanManyHearts() {
        var few = event(1, "2026-03-01", 1, 0, 0, 0, 0, 0, 1, false);
        var many = event(2, "2026-03-02", 1, 0, 0, 0, 0, 0, 30, false);
        var ranked = EventRanking.rank(List.of(few, many), 5);
        assertEquals(2, ranked.get(0).stats().eventId());
        // Logarithmic scale: thirty times the hearts is far from thirty times the points. The lone heart still counts for
        // something (about a fifth of the hearts' weight) instead of nothing.
        double gap = ranked.get(0).score() - ranked.get(1).score();
        assertTrue(gap > 0 && gap < 2.5, "gap was " + gap);
    }

    @Test
    void differentPeopleWeighMoreThanRepeatedComments() {
        var oneTalker = event(1, "2026-03-01", 1, 0, 0, 1, 10, 0, 0, false);
        var manyPeople = event(2, "2026-03-02", 1, 0, 0, 4, 10, 0, 0, false);
        var ranked = EventRanking.rank(List.of(oneTalker, manyPeople), 5);
        assertEquals(2, ranked.get(0).stats().eventId());
    }

    @Test
    void tiesGoToMoreParticipantsThenTheOlderEvent() {
        var a = event(1, "2026-05-01", 2, 0, 0, 0, 0, 0, 0, false);   // same score (participants only)
        var b = event(2, "2026-04-01", 2, 0, 0, 0, 0, 0, 0, false);
        var ranked = EventRanking.rank(List.of(a, b), 5);
        assertEquals(2, ranked.get(0).stats().eventId(), "the older event goes first when everything ties");
    }

    @Test
    void theResultDoesNotDependOnTheOrderOfTheInput() {
        var x = event(1, "2026-01-01", 3, 2, 1, 1, 2, 0, 2, false);
        var y = event(2, "2026-02-01", 2, 4, 2, 2, 3, 1, 0, true);
        var z = event(3, "2026-03-01", 4, 1, 1, 0, 0, 0, 5, false);
        var first = EventRanking.rank(List.of(x, y, z), 5).stream().map(r -> r.stats().eventId()).toList();
        var second = EventRanking.rank(List.of(z, x, y), 5).stream().map(r -> r.stats().eventId()).toList();
        assertEquals(first, second);
    }

    @Test
    void reasonsAreTheThreeSignalsThatWeighedMost() {
        var e = event(1, "2026-03-01", 5, 1, 1, 1, 1, 0, 1, false);
        var reasons = EventRanking.rank(List.of(e), 5).get(0).reasons();
        assertEquals(3, reasons.size());
        assertEquals("5 of 5 participants", reasons.get(0));
    }

    @Test
    void aGroupOfZeroMembersDoesNotBreakTheMaths() {
        var ranked = EventRanking.rank(List.of(plain(1, "2026-03-01", 1)), 0);
        assertEquals(1, ranked.size());
    }

    @Test
    void photosAreRankedByHeartsAndAtMostTwoPerEvent() {
        var photos = List.of(
            new EventRanking.PhotoStats(1, 10, 10, 0, 0),
            new EventRanking.PhotoStats(2, 10, 9, 0, 0),
            new EventRanking.PhotoStats(3, 10, 8, 0, 0),   // third of the same event: skipped
            new EventRanking.PhotoStats(4, 20, 3, 0, 0),
            new EventRanking.PhotoStats(5, 30, 0, 0, 0));  // nothing at all: never listed
        var chosen = EventRanking.rankPhotos(photos, 5, 2, 3);
        assertEquals(List.of(1L, 2L, 4L), chosen.stream().map(EventRanking.PhotoStats::mediaId).toList());
    }

    @Test
    void aPhotoThatPeopleTalkAboutCanBeatOneWithMoreHearts() {
        // Hearts weigh 3, different commenters 2 and the number of comments 1: conversation counts too.
        var photos = List.of(
            new EventRanking.PhotoStats(1, 10, 9, 0, 0),
            new EventRanking.PhotoStats(2, 20, 3, 1, 1));
        var chosen = EventRanking.rankPhotos(photos, 5, 2, 2);
        assertEquals(2L, chosen.get(0).mediaId());
    }
}
