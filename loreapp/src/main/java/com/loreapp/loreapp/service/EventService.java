package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.request.CreateCommentRequest;
import com.loreapp.loreapp.dto.request.CreateEventRequest;
import com.loreapp.loreapp.dto.response.CommentResponse;
import com.loreapp.loreapp.dto.response.EventResponse;
import com.loreapp.loreapp.dto.response.MusicResponse;
import com.loreapp.loreapp.entity.Adoptee;
import com.loreapp.loreapp.entity.AdopteeAction;
import com.loreapp.loreapp.entity.AdopteeActionType;
import com.loreapp.loreapp.entity.Comment;
import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.AdopteeActionRepository;
import com.loreapp.loreapp.repository.AdopteeRepository;
import com.loreapp.loreapp.repository.CommentRepository;
import com.loreapp.loreapp.repository.EventRepository;
import com.loreapp.loreapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@Service
public class EventService {

    @Autowired private EventRepository eventRepository;
    @Autowired private CommentRepository commentRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private AdopteeRepository adopteeRepository;
    @Autowired private AdopteeActionRepository adopteeActionRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private MediaService mediaService;
    @Autowired private MediaStorage storage;
    @Autowired private DisplayNameService displayNames;
    @Autowired private MusicService musicService;
    @Autowired private PlanReminderService planReminders;

    /**
     * How long the song can be set or changed once the event is no longer a plan: from the day of the event (or from when it
     * was created, if that is later: an event created afterwards for a past day), for this many hours. While the event is
     * still in the future nobody can set a song.
     */
    public static final long MUSIC_WINDOW_HOURS = 48;

    @Transactional
    public EventResponse createEvent(String creatorEmail, Long groupId, CreateEventRequest request) {
        if (!groupService.isMember(creatorEmail, groupId)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        User creator = userService.getByEmail(creatorEmail);
        LoreGroup group = groupService.getGroupEntity(groupId);

        Event event = new Event();
        event.setTitle(request.title());
        event.setDescription(request.description());
        event.setEventDate(request.eventDate());
        event.setGroup(group);
        event.setCreatedBy(creator);

        if (event.isFuture()) {
            // A plan: each member marks themselves later. Whoever proposes it is in by default (they can unmark).
            event.setParticipants(new ArrayList<>(List.of(creator)));
            // A plan may not happen, so it cannot give adoptees their masterclass points.
            if (request.adopteeIds() != null && !request.adopteeIds().isEmpty()) {
                throw new RuntimeException("Un event futur no pot tindre adoptats");
            }
        } else if (request.participantIds() != null && !request.participantIds().isEmpty()) {
            List<User> participants = userRepository.findAllById(request.participantIds());
            event.setParticipants(participants);
        }

        // An event with an adoptee counts as a masterclass for it (+3 points), by whoever creates the event.
        List<Adoptee> adoptees = new ArrayList<>();
        if (request.adopteeIds() != null && !event.isFuture()) {
            for (Long id : new LinkedHashSet<>(request.adopteeIds())) {
                Adoptee adoptee = adopteeRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("Adoptat no trobat"));
                if (!adoptee.getGroup().getId().equals(group.getId())) {
                    throw new RuntimeException("Aquest adoptat no és d'aquest grup");
                }
                adoptees.add(adoptee);
            }
        }
        event.setAdoptees(adoptees);

        // A plan has no song yet: it can be chosen once its day has come (see withinMusicWindow).
        if (event.isFuture() && request.musicTrackId() != null) {
            throw new RuntimeException("Un event futur encara no pot tindre música: es pot triar quan arribe el dia");
        }
        // Look the song up before anything is saved: if the music service fails, no event is left half made.
        if (request.musicTrackId() != null) applyMusic(event, musicService.lookup(request.musicTrackId()));

        eventRepository.save(event);

        for (Adoptee adoptee : adoptees) {
            AdopteeAction action = new AdopteeAction();
            action.setAdoptee(adoptee);
            action.setUser(creator);
            action.setEvent(event);
            action.setType(AdopteeActionType.MASTERCLASS);
            action.setPoints(AdopteeActionType.MASTERCLASS.getPoints());
            adopteeActionRepository.save(action);
        }
        return EventResponse.from(event, null, 0, storage, displayNames.names(group), true, 0, false);
    }

    public List<EventResponse> getGroupTimeline(String email, Long groupId) {
        if (!groupService.isMember(email, groupId)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        LoreGroup group = groupService.getGroupEntity(groupId);
        List<Event> events = eventRepository.findByGroupOrderByEventDateAsc(group);
        Map<Long, MediaService.Summary> media = mediaService.summaries(events);
        Map<Long, String> names = displayNames.names(group);
        User viewer = userService.getByEmail(email);
        return events.stream().map(event -> toResponse(event, media.get(event.getId()), names, viewer)).toList();
    }

    public EventResponse getEvent(String email, Long eventId) {
        Event event = eventAsMember(email, eventId);
        return toResponse(event, mediaService.summaries(List.of(event)).get(event.getId()),
            displayNames.names(event.getGroup()), userService.getByEmail(email));
    }

    /**
     * Sets (or replaces) the event's song. Only who created the event, never while it is a plan, and only during
     * {@link #MUSIC_WINDOW_HOURS} hours from the day of the event; after that nobody can touch it.
     */
    @Transactional
    public EventResponse setMusic(String email, Long eventId, Long trackId) {
        Event event = eventAsMember(email, eventId);
        User viewer = userService.getByEmail(email);
        if (event.getCreatedBy() == null || !event.getCreatedBy().getId().equals(viewer.getId())) {
            throw new RuntimeException("Només qui ha creat l'event hi pot posar música");
        }
        if (event.isFuture()) {
            throw new RuntimeException("Encara és un pla: la música es pot triar quan arribe el dia de l'event");
        }
        if (!withinMusicWindow(event)) {
            throw new RuntimeException("Han passat més de " + MUSIC_WINDOW_HOURS
                + " hores des del dia de l'event: la música ja no es pot canviar");
        }
        applyMusic(event, musicService.lookup(trackId));
        eventRepository.save(event);
        return toResponse(event, mediaService.summaries(List.of(event)).get(event.getId()),
            displayNames.names(event.getGroup()), viewer);
    }

    /**
     * The viewer marks ({@code going}) or unmarks themselves as a participant. Only while the event is a plan (after today);
     * from the day of the event on, the participants stay as they are.
     */
    @Transactional
    public EventResponse setAttendance(String email, Long eventId, boolean going) {
        Event event = eventAsMember(email, eventId);
        if (!event.isAttendanceOpen()) {
            throw new RuntimeException("Els participants d'aquest event ja estan fixats: no pots apuntar-t'hi ni desapuntar-te'n");
        }
        User viewer = userService.getByEmail(email);
        boolean in = event.getParticipants().stream().anyMatch(u -> u.getId().equals(viewer.getId()));
        if (going && !in) event.getParticipants().add(viewer);
        if (!going && in) event.getParticipants().removeIf(u -> u.getId().equals(viewer.getId()));
        eventRepository.save(event);
        return toResponse(event, mediaService.summaries(List.of(event)).get(event.getId()),
            displayNames.names(event.getGroup()), viewer);
    }

    private void applyMusic(Event event, MusicResponse song) {
        event.setMusicTrackId(song.trackId());
        event.setMusicTitle(song.title());
        event.setMusicArtist(song.artist());
        event.setMusicCoverUrl(song.coverUrl());
        event.setMusicPreviewUrl(song.previewUrl());
        event.setMusicLink(song.link());
    }

    /** Not while it is a plan; then {@link #MUSIC_WINDOW_HOURS} from the day of the event (or from its creation, if later). */
    private boolean withinMusicWindow(Event event) {
        if (event.isFuture() || event.getEventDate() == null) return false;
        LocalDateTime start = event.getEventDate().atStartOfDay();
        if (event.getCreatedAt() != null && event.getCreatedAt().isAfter(start)) start = event.getCreatedAt();
        return LocalDateTime.now().isBefore(start.plusHours(MUSIC_WINDOW_HOURS));
    }

    public CommentResponse addComment(String userEmail, Long eventId, CreateCommentRequest request) {
        User user = userService.getByEmail(userEmail);
        Event event = eventAsMember(userEmail, eventId);

        Comment comment = new Comment();
        comment.setEvent(event);
        comment.setUser(user);
        comment.setContent(request.content());
        commentRepository.save(comment);

        return CommentResponse.from(comment, storage, displayNames.names(event.getGroup()));
    }

    public List<CommentResponse> getComments(String email, Long eventId) {
        Event event = eventAsMember(email, eventId);
        Map<Long, String> names = displayNames.names(event.getGroup());
        return commentRepository.findByEventAndMediaIsNullOrderByCreatedAtAsc(event)
            .stream().map(c -> CommentResponse.from(c, storage, names)).toList();
    }

    private Event eventAsMember(String email, Long eventId) {
        Event event = eventRepository.findById(eventId)
            .orElseThrow(() -> new RuntimeException("Event no trobat"));
        if (!groupService.isMember(email, event.getGroup().getId())) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        return event;
    }

    private EventResponse toResponse(Event event, MediaService.Summary media, Map<Long, String> names, User viewer) {
        boolean canSetMusic = event.getCreatedBy() != null
            && event.getCreatedBy().getId().equals(viewer.getId()) && withinMusicWindow(event);
        return EventResponse.from(event, media == null ? null : media.coverUrl(), media == null ? 0 : media.count(),
            storage, names, canSetMusic, media == null ? 0 : media.hearts(), planReminders.canTest(event, viewer));
    }
}
