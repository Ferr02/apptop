package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.WrappedResponse;
import com.loreapp.loreapp.dto.response.WrappedResponse.Category;
import com.loreapp.loreapp.dto.response.WrappedResponse.Total;
import com.loreapp.loreapp.dto.response.WrappedResponse.Winner;
import com.loreapp.loreapp.entity.Adoptee;
import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.EventMedia;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.AdopteeRepository;
import com.loreapp.loreapp.repository.EventMediaRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.UserRepository;
import com.loreapp.loreapp.repository.WrappedRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Calculated every time it is asked for, from the data of the year (January to December). */
@Service
public class WrappedService {

    private static final Locale CATALAN = Locale.forLanguageTag("ca");
    private static final int MAX_PHOTO_WINNERS = 3;
    private static final int MAX_SONGS = 8;
    private static final int MAX_TOP_EVENTS = 3;       // the event of the year and two more
    private static final int MAX_TOP_PHOTOS = 8;         // each one is a slide of its own: the photos are the heart of the Wrapped
    private static final int MAX_PHOTOS_PER_EVENT = 2;   // so the best photos are not all from the same night

    @Autowired private MediaService mediaService;
    @Autowired private WrappedRepository stats;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AdopteeRepository adopteeRepository;
    @Autowired private EventMediaRepository mediaRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private MediaStorage storage;

    /** One row of a counting query. */
    private record Row(long id, long amount) {}

    public WrappedResponse wrapped(String email, Long groupId, Integer requestedYear) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        User viewer = userService.getByEmail(email);
        if (!groupMemberRepository.existsByGroupAndUser(group, viewer)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        // For now only the administrator of the group can see the wrapped.
        boolean admin = groupMemberRepository.findByGroupAndUser(group, viewer)
            .map(m -> "ADMIN".equals(m.getRole())).orElse(false);
        if (!admin) throw new RuntimeException("Només l'administrador del grup pot veure el wrapped");
        int year = requestedYear == null ? LocalDate.now().getYear() : requestedYear;
        if (year < 2000 || year > 2100) throw new RuntimeException("Any no vàlid");

        LocalDate fromDate = LocalDate.of(year, 1, 1);
        // Up to today included: plans that have not happened yet are not part of the year so far.
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        LocalDate toDate = fromDate.plusYears(1).isAfter(tomorrow) ? tomorrow : fromDate.plusYears(1);
        LocalDateTime from = fromDate.atStartOfDay();
        LocalDateTime to = toDate.atStartOfDay();

        List<LocalDate> eventDates = stats.eventDates(group, fromDate, toDate);
        List<Row> photos = rows(stats.photosPerUploader(group, from, to));
        List<Row> comments = rows(stats.commentsPerUser(group, from, to));

        List<Total> totals = new ArrayList<>();
        addTotal(totals, "events", "events", eventDates.size());
        addTotal(totals, "photos", "fotos pujades", sum(photos));

        List<Row> eventsPerPerson = rows(stats.eventsPerParticipant(group, fromDate, toDate));
        List<Row> actions = rows(stats.actionsPerUser(group, from, to));
        List<Row> nicknamesReceived = rows(stats.nicknamesReceived(group, from, to));

        // Only the people who appear in some ranking are loaded (a few per group), never the whole table of users.
        Set<Long> ids = new HashSet<>();
        for (List<Row> list : List.of(eventsPerPerson, photos, comments, actions, nicknamesReceived)) {
            list.forEach(r -> ids.add(r.id()));
        }
        Map<Long, User> users = new HashMap<>();
        userRepository.findAllById(ids).forEach(u -> users.put(u.getId(), u));

        List<Category> categories = new ArrayList<>();
        add(categories, busiestMonth(eventDates));
        add(categories, person("events", "Qui ix a més events", "events", eventsPerPerson, users));
        add(categories, person("photos", "Qui puja més fotos", "fotos", photos, users));
        add(categories, person("comments", "Qui més comenta", "comentaris", comments, users));
        add(categories, person("actions", "Qui més puntua adoptats", "accions", actions, users));
        add(categories, adoptee("adoptee_points", "Adoptat de l'any", "punts",
            rows(stats.pointsPerAdoptee(group, from, to))));
        add(categories, adoptee("adoptee_masterclass", "Adoptat amb més masterclass", "events",
            rows(stats.eventsPerAdoptee(group, fromDate, toDate))));
        add(categories, person("nicknames_received", "Qui té més malnoms", "malnoms", nicknamesReceived, users));
        add(categories, mostCommentedPhoto(rows(stats.commentsPerPhoto(group, from, to))));

        int members = groupMemberRepository.findByGroup(group).size();
        List<WrappedResponse.TopEvent> topEvents = topEvents(group, fromDate, toDate, members);
        List<WrappedResponse.TopPhoto> topPhotos = topPhotos(group, fromDate, toDate, members);

        return new WrappedResponse(year, group.getName(), totals, categories, soundtrack(group, fromDate, toDate),
            topEvents, topPhotos);
    }

    // ---------- The most relevant events and photos ----------

    /** The most relevant events of the year, best first: the figures of each go through {@link EventRanking}. */
    private List<WrappedResponse.TopEvent> topEvents(LoreGroup group, LocalDate from, LocalDate to, int members) {
        List<Event> events = stats.eventsOfYear(group, from, to);
        if (events.isEmpty()) return List.of();

        Map<Long, MediaService.Summary> media = mediaService.summaries(events);   // cover, photo count and hearts
        Map<Long, Long> participants = pairs(stats.participantsPerEvent(group, from, to));
        Map<Long, Long> adoptees = pairs(stats.adopteesPerEvent(group, from, to));
        Map<Long, Long> contributors = pairs(stats.contributorsPerEvent(group, from, to));
        Map<Long, long[]> conversation = triples(stats.conversationPerEvent(group, from, to));

        List<EventRanking.Stats> figures = new ArrayList<>();
        Map<Long, Event> byId = new HashMap<>();
        for (Event e : events) {
            byId.put(e.getId(), e);
            MediaService.Summary summary = media.get(e.getId());
            long[] talk = conversation.getOrDefault(e.getId(), new long[] {0, 0});
            figures.add(new EventRanking.Stats(
                e.getId(), e.getEventDate(),
                participants.getOrDefault(e.getId(), 0L).intValue(),
                summary == null ? 0 : summary.count(),
                contributors.getOrDefault(e.getId(), 0L).intValue(),
                (int) talk[1], (int) talk[0],
                adoptees.getOrDefault(e.getId(), 0L).intValue(),
                summary == null ? 0 : summary.hearts(),
                e.getMusicTrackId() != null));
        }

        return EventRanking.rank(figures, members).stream().limit(MAX_TOP_EVENTS).map(r -> {
            Event e = byId.get(r.stats().eventId());
            MediaService.Summary summary = media.get(e.getId());
            return new WrappedResponse.TopEvent(e.getId(), e.getTitle(), e.getEventDate(),
                summary == null ? null : summary.coverUrl(), Math.round(r.score() * 100) / 100.0, r.reasons());
        }).toList();
    }

    /** The most relevant photos of the year (at most two from each event, eight in all), best first. */
    private List<WrappedResponse.TopPhoto> topPhotos(LoreGroup group, LocalDate from, LocalDate to, int members) {
        Map<Long, Long> hearts = pairs(stats.heartsPerPhoto(group, from, to));
        Map<Long, long[]> conversation = triples(stats.conversationPerPhoto(group, from, to));
        Set<Long> ids = new HashSet<>(hearts.keySet());
        ids.addAll(conversation.keySet());
        if (ids.isEmpty()) return List.of();

        Map<Long, EventMedia> photos = new HashMap<>();
        mediaRepository.findAllById(ids).forEach(m -> photos.put(m.getId(), m));

        List<EventRanking.PhotoStats> figures = new ArrayList<>();
        for (Long id : ids) {
            EventMedia m = photos.get(id);
            if (m == null) continue;
            long[] talk = conversation.getOrDefault(id, new long[] {0, 0});
            figures.add(new EventRanking.PhotoStats(id, m.getEvent().getId(), hearts.getOrDefault(id, 0L),
                (int) talk[1], (int) talk[0]));
        }

        return EventRanking.rankPhotos(figures, members, MAX_PHOTOS_PER_EVENT, MAX_TOP_PHOTOS).stream().map(p -> {
            EventMedia m = photos.get(p.mediaId());
            return new WrappedResponse.TopPhoto(p.mediaId(), p.eventId(), m.getEvent().getTitle(),
                storage.fullUrl(m), p.hearts(), p.comments());
        }).toList();
    }

    /** Rows of [id, number] as a map. */
    private static Map<Long, Long> pairs(List<Object[]> raw) {
        Map<Long, Long> map = new HashMap<>();
        for (Object[] r : raw) map.put(((Number) r[0]).longValue(), ((Number) r[1]).longValue());
        return map;
    }

    /** Rows of [id, number, number] as a map from the id to the two numbers. */
    private static Map<Long, long[]> triples(List<Object[]> raw) {
        Map<Long, long[]> map = new HashMap<>();
        for (Object[] r : raw) {
            map.put(((Number) r[0]).longValue(), new long[] {((Number) r[1]).longValue(), ((Number) r[2]).longValue()});
        }
        return map;
    }

    /**
     * The songs of the year's events, oldest event first. The same song chosen for several events is listed once (its first
     * event), and only a handful are kept: the slideshow lasts about as long as a few 30-second previews.
     */
    private List<WrappedResponse.Song> soundtrack(LoreGroup group, LocalDate from, LocalDate to) {
        Map<Long, WrappedResponse.Song> byTrack = new LinkedHashMap<>();
        for (Event e : stats.eventsWithMusic(group, from, to)) {
            if (byTrack.size() >= MAX_SONGS) break;
            byTrack.putIfAbsent(e.getMusicTrackId(), new WrappedResponse.Song(
                e.getId(), e.getTitle(), e.getMusicTitle(), e.getMusicArtist(), e.getMusicCoverUrl(), e.getMusicPreviewUrl()));
        }
        return new ArrayList<>(byTrack.values());
    }

    // ---------- Categories ----------

    private Category busiestMonth(List<LocalDate> eventDates) {
        Map<Long, Long> perMonth = new HashMap<>();
        eventDates.forEach(d -> perMonth.merge((long) d.getMonthValue(), 1L, Long::sum));
        List<Row> rows = perMonth.entrySet().stream().map(e -> new Row(e.getKey(), e.getValue())).toList();
        return category("busiest_month", "Mes més actiu", "events", rows,
            id -> new Winner(id, Month.of(id.intValue()).getDisplayName(TextStyle.FULL_STANDALONE, CATALAN), null, null));
    }

    private Category person(String key, String title, String unit, List<Row> rows, Map<Long, User> users) {
        return category(key, title, unit, rows, id -> {
            User user = users.get(id);
            return user == null ? null : new Winner(id, user.getUsername(), storage.avatarUrl(user), null);
        });
    }

    private Category adoptee(String key, String title, String unit, List<Row> rows) {
        Map<Long, Adoptee> byId = new HashMap<>();
        adopteeRepository.findAllById(rows.stream().map(Row::id).toList()).forEach(a -> byId.put(a.getId(), a));
        return category(key, title, unit, rows, id -> {
            Adoptee a = byId.get(id);
            return a == null ? null : new Winner(id, a.getName(),
                storage.adopteePhotoUrl(a.getPhotoPublicId(), a.getPhotoVersion(), a.getPhotoFormat()), null);
        });
    }

    private Category mostCommentedPhoto(List<Row> rows) {
        Map<Long, EventMedia> byId = new HashMap<>();
        mediaRepository.findAllById(rows.stream().map(Row::id).toList()).forEach(m -> byId.put(m.getId(), m));
        Category all = category("photo", "Foto més comentada", "comentaris", rows, id -> {
            EventMedia m = byId.get(id);
            return m == null ? null : new Winner(id, m.getEvent().getTitle(), storage.thumbUrl(m), m.getEvent().getId());
        });
        if (all == null || all.winners().size() <= MAX_PHOTO_WINNERS) return all;
        // With many photos tied, only a few are shown.
        return new Category(all.key(), all.title(), all.unit(), all.value(), all.winners().subList(0, MAX_PHOTO_WINNERS));
    }

    /** The rows with the highest amount (all of them when they tie). Null when there is nobody to show. */
    private Category category(String key, String title, String unit, List<Row> rows, Function<Long, Winner> winner) {
        long max = rows.stream().mapToLong(Row::amount).max().orElse(0);
        if (max <= 0) return null;
        List<Winner> winners = rows.stream()
            .filter(r -> r.amount() == max)
            .sorted((a, b) -> Long.compare(a.id(), b.id()))
            .map(r -> winner.apply(r.id()))
            .filter(w -> w != null)
            .toList();
        return winners.isEmpty() ? null : new Category(key, title, unit, max, winners);
    }

    // ---------- Helpers ----------

    private static List<Row> rows(List<Object[]> raw) {
        return raw.stream().map(r -> new Row(((Number) r[0]).longValue(), ((Number) r[1]).longValue())).toList();
    }

    private static long sum(List<Row> rows) {
        return rows.stream().mapToLong(Row::amount).sum();
    }

    private static void add(List<Category> list, Category category) {
        if (category != null) list.add(category);
    }

    private static void addTotal(List<Total> list, String key, String label, long value) {
        if (value > 0) list.add(new Total(key, label, value));
    }
}
