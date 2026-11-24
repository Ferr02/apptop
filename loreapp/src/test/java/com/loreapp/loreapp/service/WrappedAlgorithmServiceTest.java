package com.loreapp.loreapp.service;

import com.loreapp.loreapp.service.WrappedAlgorithmService.HeartGiven;
import com.loreapp.loreapp.service.WrappedAlgorithmService.Photo;
import com.loreapp.loreapp.service.WrappedAlgorithmService.Score;
import com.loreapp.loreapp.service.WrappedAlgorithmService.Stats;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Proves de l'algoritme del Wrapped: són càlculs purs, no cal base de dades. */
class WrappedAlgorithmServiceTest {

    private final WrappedAlgorithmService algorithm = new WrappedAlgorithmService();

    private static final double EPS = 1e-9;

    // ----- Dreceres per crear dades de prova -----

    /** Una foto sense cors, comentaris ni gent. */
    private static Photo plain(long id, long eventId) {
        return new Photo(id, eventId, List.of(), List.of(), List.of(), false);
    }

    /** Una foto amb gent (presència) i res més. */
    private static Photo withPeople(long id, long eventId, Long... people) {
        return new Photo(id, eventId, List.of(), List.of(), List.of(people), false);
    }

    /** Una foto amb cors: cada HeartGiven és "qui" i "quants". */
    private static Photo withHearts(long id, long eventId, HeartGiven... hearts) {
        return new Photo(id, eventId, List.of(hearts), List.of(), List.of(), false);
    }

    /** Una foto amb comentaris propis: un element per comentari, amb l'id de qui l'ha escrit. */
    private static Photo withComments(long id, long eventId, Long... authors) {
        return new Photo(id, eventId, List.of(), List.of(authors), List.of(), false);
    }

    /** La mateixa foto, però d'un event que estava programat. */
    private static Photo planned(Photo p) {
        return new Photo(p.id(), p.eventId(), p.hearts(), p.commentAuthorIds(), p.peopleIds(), true);
    }

    private static HeartGiven heart(long userId, int hearts) {
        return new HeartGiven(userId, hearts);
    }

    private static List<Long> ids(List<Photo> photos) {
        return photos.stream().map(Photo::id).toList();
    }

    private Score scoreOf(Photo photo, List<Photo> all) {
        return algorithm.score(photo, algorithm.stats(all));
    }

    private Score scoreOf(Photo photo, List<Photo> all, Map<Long, List<Long>> eventComments) {
        return algorithm.score(photo, algorithm.stats(all), eventComments);
    }

    // ----- El pes: 1 / arrel(vegades) -----

    @Test
    void theWeightOfAnActionIsOneOverTheRootOfHowManyTimesThePersonDidIt() {
        assertEquals(1.0, WrappedAlgorithmService.weight(1), EPS);
        assertEquals(0.5, WrappedAlgorithmService.weight(4), EPS);
        assertEquals(0.25, WrappedAlgorithmService.weight(16), EPS);
        assertEquals(0.0, WrappedAlgorithmService.weight(0), EPS);
    }

    // ----- Presència: per EVENTS, no per fotos -----

    @Test
    void presenceCountsEventsNotPhotos() {
        // Persona 1 ix a 3 fotos, però totes del mateix event: compta com 1 event.
        var a = withPeople(1, 10, 1L);
        var b = withPeople(2, 10, 1L);
        var c = withPeople(3, 10, 1L);
        var stats = algorithm.stats(List.of(a, b, c));
        assertEquals(1, stats.eventsPerPerson().get(1L));
        assertEquals(1.0, algorithm.score(a, stats).presence(), EPS);
    }

    @Test
    void eachExtraEventMakesThePersonWorthLessPerEventButMoreInTotal() {
        // Persona 1 ix a 4 events diferents: cada un val 1/arrel(4) = 0,5 (en total 2).
        var photos = List.of(withPeople(1, 10, 1L), withPeople(2, 20, 1L), withPeople(3, 30, 1L), withPeople(4, 40, 1L));
        var stats = algorithm.stats(photos);
        assertEquals(4, stats.eventsPerPerson().get(1L));
        assertEquals(0.5, algorithm.score(photos.get(0), stats).presence(), EPS);
    }

    @Test
    void aGroupPhotoAddsTheEventsOfEveryone() {
        // Persones 1 i 2 ixen en l'event 10; la 1 també en el 20.
        var a = withPeople(1, 10, 1L, 2L);
        var b = withPeople(2, 20, 1L);
        var stats = algorithm.stats(List.of(a, b));
        // La 1 ix a 2 events -> 0,707; la 2 ix a 1 event -> 1,0.
        assertEquals(1.0 / Math.sqrt(2) + 1.0, algorithm.score(a, stats).presence(), EPS);
    }

    @Test
    void aPhotoOfSomeoneWhoIsInFewEventsBeatsAnEquallyEmptyOneOfSomeoneWhoIsInMany() {
        // Sense cors ni comentaris: només decideix la presència.
        var rare = withPeople(1, 10, 1L);
        var common = withPeople(2, 20, 2L);
        var more1 = withPeople(3, 30, 2L);
        var more2 = withPeople(4, 40, 2L);
        assertEquals(List.of(1L), ids(algorithm.selectPhotos(List.of(common, rare, more1, more2), 1, 2)));
    }

    // ----- Cors: pes per persona, segons quants cors ha donat en total -----

    @Test
    void aPersonWithOneHeartInTheWholeYearGivesItFullValue() {
        var a = withHearts(1, 10, heart(7, 1));
        assertEquals(1.0, scoreOf(a, List.of(a)).hearts(), EPS);
    }

    @Test
    void twoHeartsToTheSamePhotoAreWorthMoreThanOneButNotDouble() {
        // Una persona dona 2 cors a una foto: en té 2 en total, cada un val 1/arrel(2) = 0,707 -> 1,414.
        var a = withHearts(1, 10, heart(7, 2));
        assertEquals(2 / Math.sqrt(2), scoreOf(a, List.of(a)).hearts(), EPS);
    }

    @Test
    void heartsGivenToTwoPhotosAreWorthABitLessEach() {
        var a = withHearts(1, 10, heart(7, 1));
        var b = withHearts(2, 20, heart(7, 1));
        var all = List.of(a, b);
        assertEquals(1 / Math.sqrt(2), scoreOf(a, all).hearts(), EPS);
        assertEquals(1 / Math.sqrt(2), scoreOf(b, all).hearts(), EPS);
    }

    @Test
    void aHeartFromSomeoneWhoGivesFewIsWorthMoreThanOneFromSomeoneWhoGivesMany() {
        // Persona 1 només ha donat 1 cor. Persona 2 en ha donat 4 (a y, f3, f4 i f5).
        var x = withHearts(1, 10, heart(1, 1));
        var y = withHearts(2, 20, heart(2, 1));
        var f3 = withHearts(3, 30, heart(2, 1));
        var f4 = withHearts(4, 40, heart(2, 1));
        var f5 = withHearts(5, 50, heart(2, 1));
        var all = List.of(x, y, f3, f4, f5);
        assertTrue(scoreOf(x, all).hearts() > scoreOf(y, all).hearts());
    }

    @Test
    void aPersonWhoGivesMoreHeartsStillAddsMoreInTotal() {
        // 1 cor -> aporta 1; 4 cors -> 4 * 0,5 = 2 en total.
        var photos = List.of(withHearts(1, 10, heart(2, 1)), withHearts(2, 20, heart(2, 1)),
                withHearts(3, 30, heart(2, 1)), withHearts(4, 40, heart(2, 1)));
        double total = photos.stream().mapToDouble(p -> scoreOf(p, photos).hearts()).sum();
        assertEquals(2.0, total, EPS);
    }

    // ----- Comentaris: per persona i foto, màxim 3, propis + heretats de l'event -----

    @Test
    void oneCommentOfOnePersonIsWorthOne() {
        var a = withComments(1, 10, 1L);
        assertEquals(1.0, scoreOf(a, List.of(a)).comments(), EPS);
    }

    @Test
    void aPersonCommentingMoreOnTheSamePhotoAddsRootOfHowManyCount() {
        // 2 comentaris -> arrel(2); 3 -> arrel(3). Cada un val menys, però en total sumen més.
        var two = withComments(1, 10, 1L, 1L);
        var three = withComments(2, 20, 1L, 1L, 1L);
        assertEquals(Math.sqrt(2), scoreOf(two, List.of(two)).comments(), EPS);
        assertEquals(Math.sqrt(3), scoreOf(three, List.of(three)).comments(), EPS);
    }

    @Test
    void fromTheFourthCommentOfAPersonInAPhotoNothingAddsUp() {
        var five = withComments(1, 10, 1L, 1L, 1L, 1L, 1L);
        assertEquals(Math.sqrt(3), scoreOf(five, List.of(five)).comments(), EPS);
    }

    @Test
    void differentPeopleAddMoreThanOnePersonCommentingMuch() {
        var threePeople = withComments(1, 10, 1L, 2L, 3L);
        var onePerson = withComments(2, 20, 4L, 4L, 4L);
        double different = scoreOf(threePeople, List.of(threePeople, onePerson)).comments();
        double same = scoreOf(onePerson, List.of(threePeople, onePerson)).comments();
        assertEquals(3.0, different, EPS);
        assertEquals(Math.sqrt(3), same, EPS);
        assertTrue(different > same);
    }

    @Test
    void thereIsNoCounterOfTheWholeYearForComments() {
        // La persona 1 comenta UNA vegada a cada una de tres fotos: cada comentari val 1,0 (no 1/arrel(3)).
        var a = withComments(1, 10, 1L);
        var b = withComments(2, 20, 1L);
        var c = withComments(3, 30, 1L);
        var all = List.of(a, b, c);
        assertEquals(1.0, scoreOf(a, all).comments(), EPS);
        assertEquals(1.0, scoreOf(b, all).comments(), EPS);
        assertEquals(1.0, scoreOf(c, all).comments(), EPS);
    }

    @Test
    void theCommentsOfTheEventAreInheritedByEveryPhotoOfThatEvent() {
        var a = plain(1, 10);
        var b = plain(2, 10);
        var other = plain(3, 20);
        var all = List.of(a, b, other);
        Map<Long, List<Long>> eventComments = Map.of(10L, List.of(1L));   // un comentari de la persona 1 a l'event 10
        assertEquals(1.0, scoreOf(a, all, eventComments).comments(), EPS);
        assertEquals(1.0, scoreOf(b, all, eventComments).comments(), EPS);
        assertEquals(0.0, scoreOf(other, all, eventComments).comments(), EPS, "l'altre event no hereta res");
    }

    @Test
    void ownAndInheritedCommentsOfAPersonCountTogether() {
        // La persona 1: 1 comentari a la foto + 2 a l'event = 3 vàlids -> arrel(3).
        var a = withComments(1, 10, 1L);
        Map<Long, List<Long>> eventComments = Map.of(10L, List.of(1L, 1L));
        assertEquals(Math.sqrt(3), scoreOf(a, List.of(a), eventComments).comments(), EPS);
    }

    @Test
    void ownPlusInheritedCommentsAlsoStopAtThree() {
        // 1 de la foto + 4 de l'event = 5 escrits, però només 3 compten.
        var a = withComments(1, 10, 1L);
        Map<Long, List<Long>> eventComments = Map.of(10L, List.of(1L, 1L, 1L, 1L));
        assertEquals(Math.sqrt(3), scoreOf(a, List.of(a), eventComments).comments(), EPS);
    }

    @Test
    void inheritedCommentsOfDifferentPeopleAddUp() {
        var a = plain(1, 10);
        Map<Long, List<Long>> eventComments = Map.of(10L, List.of(1L, 2L));
        assertEquals(2.0, scoreOf(a, List.of(a), eventComments).comments(), EPS);
    }

    @Test
    void commentsCountHalfInTheFinalScoreButAreCalculatedTheSameWay() {
        var a = withComments(1, 10, 1L);
        var score = scoreOf(a, List.of(a));
        assertEquals(1.0, score.comments(), EPS);      // dins de la seua part val 1,0...
        assertEquals(0.5, score.total(), EPS);         // ...però a la nota final només n'entra la meitat.
        assertEquals(0.5, WrappedAlgorithmService.COMMENTS_WEIGHT, EPS);
    }

    // ----- Els events programats reben un petit extra -----

    @Test
    void aPhotoOfAPlannedEventGetsTenPercentMore() {
        var normal = withHearts(1, 10, heart(7, 1));
        assertEquals(1.0, scoreOf(normal, List.of(normal)).total(), EPS);

        var plannedPhoto = planned(normal);
        assertEquals(1.0 * (1 + WrappedAlgorithmService.PLANNED_BONUS),
                scoreOf(plannedPhoto, List.of(plannedPhoto)).total(), EPS);
    }

    @Test
    void theBonusBreaksAnOtherwiseEqualScoreEvenAgainstALowerId() {
        var normal = withHearts(1, 10, heart(7, 1));
        var plannedPhoto = planned(withHearts(2, 20, heart(8, 1)));
        assertEquals(List.of(2L, 1L), ids(algorithm.selectPhotos(List.of(normal, plannedPhoto), 5, 2)));
    }

    @Test
    void theBonusIsAPercentageSoAnEmptyPhotoStaysAtZero() {
        var emptyPlanned = planned(plain(1, 10));
        assertEquals(0.0, scoreOf(emptyPlanned, List.of(emptyPlanned)).total(), EPS);
    }

    @Test
    void theBonusIsSmallEnoughNotToBeatAClearlyBetterPhoto() {
        var better = withHearts(1, 10, heart(1, 1), heart(2, 1), heart(3, 1));
        var worsePlanned = planned(withHearts(2, 20, heart(4, 1)));
        assertEquals(List.of(1L, 2L), ids(algorithm.selectPhotos(List.of(worsePlanned, better), 5, 2)));
    }

    // ----- Una foto no necessita cors ni comentaris per eixir -----

    @Test
    void aPhotoWithNoHeartsOrCommentsCanStillBeChosen() {
        var photos = List.of(withPeople(1, 10, 1L));
        assertEquals(List.of(1L), ids(algorithm.selectPhotos(photos, 5, 2)));
    }

    @Test
    void evenAPhotoWithNothingAtAllCanBeChosenWhenThereIsRoom() {
        assertEquals(List.of(1L), ids(algorithm.selectPhotos(List.of(plain(1, 10)), 5, 2)));
    }

    // ----- La tria -----

    @Test
    void itNeverPicksMorePhotosOfAnEventThanTheMaximum() {
        var photos = List.of(
                withHearts(1, 10, heart(1, 2)), withHearts(2, 10, heart(2, 2)), withHearts(3, 10, heart(3, 2)),
                withHearts(4, 20, heart(4, 1)));
        var chosen = algorithm.selectPhotos(photos, 4, 2);
        assertEquals(2, chosen.stream().filter(p -> p.eventId() == 10).count());
        assertEquals(3, chosen.size());
    }

    @Test
    void itReturnsAtMostTheRequestedNumberOfPhotos() {
        var photos = List.of(plain(1, 1), plain(2, 2), plain(3, 3));
        assertEquals(2, algorithm.selectPhotos(photos, 2, 5).size());
    }

    @Test
    void equalScoresAreSettledByTheLowestId() {
        assertEquals(List.of(1L, 2L), ids(algorithm.selectPhotos(List.of(plain(2, 20), plain(1, 10)), 5, 2)));
    }

    @Test
    void anEmptyListGivesAnEmptyResult() {
        assertTrue(algorithm.selectPhotos(List.of(), 5, 2).isEmpty());
    }

    @Test
    void missingListsAreTreatedAsEmpty() {
        var photo = new Photo(1, 10, null, null, null, false);
        Stats stats = algorithm.stats(List.of(photo));
        assertEquals(0.0, algorithm.score(photo, stats, null).total(), EPS);
    }

    @Test
    void theCommentsOfTheEventCanMakeAWholeEventClimb() {
        // Dos fotos buides d'events diferents: l'event 10 té comentaris, així que la seua foto guanya.
        var quiet = plain(1, 20);
        var talked = plain(2, 10);
        Map<Long, List<Long>> eventComments = Map.of(10L, List.of(1L, 2L));
        assertEquals(List.of(2L, 1L), ids(algorithm.selectPhotos(List.of(quiet, talked), eventComments, 5, 2)));
    }
}
