package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.WrappedResponse;
import com.loreapp.loreapp.dto.response.WrappedResponse.Category;
import com.loreapp.loreapp.dto.response.WrappedResponse.Total;
import com.loreapp.loreapp.dto.response.WrappedResponse.Winner;
import com.loreapp.loreapp.entity.Adoptee;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/** Calculated every time it is asked for, from the data of the year (January to December). */
@Service
public class WrappedService {

    private static final Locale CATALAN = Locale.forLanguageTag("ca");
    private static final int MAX_PHOTO_WINNERS = 3;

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
        int year = requestedYear == null ? LocalDate.now().getYear() : requestedYear;
        if (year < 2000 || year > 2100) throw new RuntimeException("Any no vàlid");

        LocalDate fromDate = LocalDate.of(year, 1, 1);
        LocalDate toDate = fromDate.plusYears(1);
        LocalDateTime from = fromDate.atStartOfDay();
        LocalDateTime to = toDate.atStartOfDay();

        List<LocalDate> eventDates = stats.eventDates(group, fromDate, toDate);
        List<Row> photos = rows(stats.photosPerUploader(group, from, to));
        List<Row> messages = rows(stats.messagesPerUser(group, from, to));
        List<Row> comments = rows(stats.commentsPerUser(group, from, to));

        List<Total> totals = new ArrayList<>();
        addTotal(totals, "events", "events", eventDates.size());
        addTotal(totals, "photos", "fotos pujades", sum(photos));
        addTotal(totals, "messages", "missatges al xat", sum(messages));
        addTotal(totals, "comments", "comentaris", sum(comments));

        Map<Long, User> users = new HashMap<>();
        userRepository.findAll().forEach(u -> users.put(u.getId(), u));

        List<Category> categories = new ArrayList<>();
        add(categories, busiestMonth(eventDates));
        add(categories, person("events", "Qui ix a més events", "events",
            rows(stats.eventsPerParticipant(group, fromDate, toDate)), users));
        add(categories, person("photos", "Qui puja més fotos", "fotos", photos, users));
        add(categories, person("comments", "Qui més comenta", "comentaris", comments, users));
        add(categories, person("messages", "Qui més escriu al xat", "missatges", messages, users));
        add(categories, person("adoptions", "Qui més adopta", "adoptats",
            rows(stats.adoptionsPerUser(group, from, to)), users));
        add(categories, person("actions", "Qui més puntua adoptats", "accions",
            rows(stats.actionsPerUser(group, from, to)), users));
        add(categories, adoptee("adoptee_points", "Adoptat de l'any", "punts",
            rows(stats.pointsPerAdoptee(group, from, to))));
        add(categories, adoptee("adoptee_masterclass", "Adoptat amb més masterclass", "events",
            rows(stats.eventsPerAdoptee(group, fromDate, toDate))));
        add(categories, person("nicknames_received", "Qui té més malnoms", "malnoms",
            rows(stats.nicknamesReceived(group, from, to)), users));
        add(categories, person("nicknames_given", "Qui més malnoms posa", "malnoms",
            rows(stats.nicknamesGiven(group, from, to)), users));
        add(categories, mostCommentedPhoto(rows(stats.commentsPerPhoto(group, from, to))));

        return new WrappedResponse(year, group.getName(), totals, categories);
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
