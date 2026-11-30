package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.WrappedResponse;
import com.loreapp.loreapp.dto.response.WrappedResponse.Category;
import com.loreapp.loreapp.dto.response.WrappedResponse.Total;
import com.loreapp.loreapp.dto.response.WrappedResponse.Winner;
import com.loreapp.loreapp.entity.Adoptee;
import com.loreapp.loreapp.entity.Comment;
import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.EventMedia;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.PhotoHeart;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.AdopteeRepository;
import com.loreapp.loreapp.repository.CommentRepository;
import com.loreapp.loreapp.repository.EventMediaRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.PhotoHeartRepository;
import com.loreapp.loreapp.repository.UserRepository;
import com.loreapp.loreapp.repository.WrappedRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    @Autowired private WrappedAlgorithmService algorithm;      // decides which photos are shown
    @Autowired private PhotoHeartRepository heartRepository;
    @Autowired private Messages messages;
    @Autowired private CommentRepository commentRepository;

    /** One row of a counting query. */
    private record Row(long id, long amount) {}

    /** Transactional (read only): the participants of the events are loaded lazily while the figures are collected. */
    @Transactional(readOnly = true)
    public WrappedResponse wrapped(String email, Long groupId, Integer requestedYear) {
        LoreGroup group = groupService.getGroupEntity(groupId);
        User viewer = userService.getByEmail(email);
        if (!groupMemberRepository.existsByGroupAndUser(group, viewer)) {
            throw new ApiException("group.notMember");
        }
        // For now only the administrator of the group can see the wrapped.
        boolean admin = groupMemberRepository.findByGroupAndUser(group, viewer)
            .map(m -> "ADMIN".equals(m.getRole())).orElse(false);
        if (!admin) throw new ApiException("wrapped.adminOnly");
        int year = requestedYear == null ? LocalDate.now().getYear() : requestedYear;
        if (year < 2000 || year > 2100) throw new ApiException("wrapped.badYear");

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
        addTotal(totals, "events", messages.get("wrapped.total.events"), eventDates.size());
        addTotal(totals, "photos", messages.get("wrapped.total.photos"), sum(photos));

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
        add(categories, person("events", messages.get("wrapped.category.events"), messages.get("wrapped.unit.events"), eventsPerPerson, users));
        add(categories, person("photos", messages.get("wrapped.category.photos"), messages.get("wrapped.unit.photos"), photos, users));
        add(categories, person("comments", messages.get("wrapped.category.comments"), messages.get("wrapped.unit.comments"), comments, users));
        add(categories, person("actions", messages.get("wrapped.category.actions"), messages.get("wrapped.unit.actions"), actions, users));
        add(categories, adoptee("adoptee_points", messages.get("wrapped.category.adopteePoints"), messages.get("wrapped.unit.points"),
            rows(stats.pointsPerAdoptee(group, from, to))));
        add(categories, adoptee("adoptee_masterclass", messages.get("wrapped.category.adopteeMasterclass"), messages.get("wrapped.unit.events"),
            rows(stats.eventsPerAdoptee(group, fromDate, toDate))));
        add(categories, person("nicknames_received", messages.get("wrapped.category.nicknames"), messages.get("wrapped.unit.nicknames"), nicknamesReceived, users));
        add(categories, mostCommentedPhoto(rows(stats.commentsPerPhoto(group, from, to))));

        int members = groupMemberRepository.findByGroup(group).size();
        List<WrappedResponse.TopEvent> topEvents = topEvents(group, fromDate, toDate, members);
        List<WrappedResponse.TopPhoto> topPhotos = topPhotos(group, fromDate, toDate);

        return new WrappedResponse(year, group.getName(), totals, categories, soundtrack(group, fromDate, toDate),
            topEvents, topPhotos, groupPhoto(group, fromDate, toDate));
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

        return EventRanking.rank(figures, members, messages::get).stream().limit(MAX_TOP_EVENTS).map(r -> {
            Event e = byId.get(r.stats().eventId());
            MediaService.Summary summary = media.get(e.getId());
            return new WrappedResponse.TopEvent(e.getId(), e.getTitle(), e.getEventDate(),
                summary == null ? null : summary.coverUrl(), Math.round(r.score() * 100) / 100.0, r.reasons());
        }).toList();
    }

    /**
     * The most relevant photos of the year (at most two from each event, eight in all), best first.
     *
     * This method only COLLECTS the figures (hearts, comments, who appears, whether the event was planned) of every photo
     * of the year's events, in a few queries, and hands them to {@link WrappedAlgorithmService}, which decides. The rules
     * of the choice are explained there and in docs/features/wrapped.md.
     */
    private List<WrappedResponse.TopPhoto> topPhotos(LoreGroup group, LocalDate from, LocalDate to) {
        List<Event> events = stats.eventsOfYear(group, from, to);
        if (events.isEmpty()) return List.of();
        List<EventMedia> photos = mediaRepository.findByEventInOrderByIdAsc(events);
        if (photos.isEmpty()) return List.of();

        // Hearts: who gave how many to each photo (one query for all of them), and each photo's total to show.
        Map<Long, List<WrappedAlgorithmService.HeartGiven>> heartsOfPhoto = new HashMap<>();
        Map<Long, Long> heartTotals = new HashMap<>();
        for (PhotoHeart h : heartRepository.findByMediaIn(photos)) {
            long photoId = h.getMedia().getId();
            heartsOfPhoto.computeIfAbsent(photoId, id -> new ArrayList<>())
                .add(new WrappedAlgorithmService.HeartGiven(h.getUser().getId(), h.getHearts()));
            heartTotals.merge(photoId, (long) h.getHearts(), Long::sum);
        }

        // Comments: the author of each comment, by photo and by event (the comments of the event itself have no photo).
        Map<Long, List<Long>> commentersOfPhoto = new HashMap<>();
        Map<Long, List<Long>> commentersOfEvent = new HashMap<>();
        for (Comment c : commentRepository.findByEventIn(events)) {
            long authorId = c.getUser().getId();
            if (c.getMedia() != null) {
                commentersOfPhoto.computeIfAbsent(c.getMedia().getId(), id -> new ArrayList<>()).add(authorId);
            } else {
                commentersOfEvent.computeIfAbsent(c.getEvent().getId(), id -> new ArrayList<>()).add(authorId);
            }
        }

        // Who appears: for now, the participants of the photo's event (the app does not tag people in photos yet).
        Map<Long, Event> eventsById = new HashMap<>();
        Map<Long, List<Long>> peopleOfEvent = new HashMap<>();
        for (Event e : events) {
            eventsById.put(e.getId(), e);
            peopleOfEvent.put(e.getId(), e.getParticipants().stream().map(User::getId).toList());
        }

        List<WrappedAlgorithmService.Photo> candidates = new ArrayList<>();
        Map<Long, EventMedia> byId = new HashMap<>();
        for (EventMedia m : photos) {
            byId.put(m.getId(), m);
            Event e = eventsById.get(m.getEvent().getId());
            candidates.add(new WrappedAlgorithmService.Photo(m.getId(), e.getId(),
                heartsOfPhoto.getOrDefault(m.getId(), List.of()),
                commentersOfPhoto.getOrDefault(m.getId(), List.of()),
                peopleOfEvent.getOrDefault(e.getId(), List.of()),
                PlanReminderService.wasPlan(e.getCreatedAt(), e.getEventDate())));
        }

        return algorithm.selectPhotos(candidates, commentersOfEvent, MAX_TOP_PHOTOS, MAX_PHOTOS_PER_EVENT).stream().map(p -> {
            EventMedia m = byId.get(p.id());
            return new WrappedResponse.TopPhoto(p.id(), p.eventId(), m.getEvent().getTitle(), storage.fullUrl(m),
                heartTotals.getOrDefault(p.id(), 0L), p.commentAuthorIds().size());
        }).toList();
    }

    /** The year's group photo (the newest one marked), or null. It is not chosen by the algorithm: it is there so everybody appears. */
    private WrappedResponse.TopPhoto groupPhoto(LoreGroup group, LocalDate from, LocalDate to) {
        List<EventMedia> marked = mediaRepository.groupPhotos(group, from, to);
        if (marked.isEmpty()) return null;
        EventMedia m = marked.get(0);
        return new WrappedResponse.TopPhoto(m.getId(), m.getEvent().getId(), m.getEvent().getTitle(), storage.fullUrl(m), 0, 0);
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
        return category("busiest_month", messages.get("wrapped.category.busiestMonth"), messages.get("wrapped.unit.events"), rows,
            id -> new Winner(id, Month.of(id.intValue()).getDisplayName(TextStyle.FULL_STANDALONE, Messages.supported(LocaleContextHolder.getLocale())), null, null));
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
        Category all = category("photo", messages.get("wrapped.category.photo"), messages.get("wrapped.unit.comments"), rows, id -> {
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
