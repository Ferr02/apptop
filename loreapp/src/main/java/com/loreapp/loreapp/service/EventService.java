package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.request.CreateCommentRequest;
import com.loreapp.loreapp.dto.request.CreateEventRequest;
import com.loreapp.loreapp.dto.response.CommentResponse;
import com.loreapp.loreapp.dto.response.EventResponse;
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

        if (request.participantIds() != null && !request.participantIds().isEmpty()) {
            List<User> participants = userRepository.findAllById(request.participantIds());
            event.setParticipants(participants);
        }

        // An event with an adoptee counts as a masterclass for it (+3 points), by whoever creates the event.
        List<Adoptee> adoptees = new ArrayList<>();
        if (request.adopteeIds() != null) {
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
        return EventResponse.from(event, null, 0, storage, displayNames.names(group));
    }

    public List<EventResponse> getGroupTimeline(String email, Long groupId) {
        if (!groupService.isMember(email, groupId)) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        LoreGroup group = groupService.getGroupEntity(groupId);
        List<Event> events = eventRepository.findByGroupOrderByEventDateAsc(group);
        Map<Long, MediaService.Summary> media = mediaService.summaries(events);
        Map<Long, String> names = displayNames.names(group);
        return events.stream().map(event -> toResponse(event, media.get(event.getId()), names)).toList();
    }

    public EventResponse getEvent(String email, Long eventId) {
        Event event = eventAsMember(email, eventId);
        return toResponse(event, mediaService.summaries(List.of(event)).get(event.getId()),
            displayNames.names(event.getGroup()));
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

    private EventResponse toResponse(Event event, MediaService.Summary media, Map<Long, String> names) {
        return EventResponse.from(event, media == null ? null : media.coverUrl(), media == null ? 0 : media.count(),
            storage, names);
    }
}
