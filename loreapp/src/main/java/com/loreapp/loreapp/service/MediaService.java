package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.request.CreateCommentRequest;
import com.loreapp.loreapp.dto.response.CommentResponse;
import com.loreapp.loreapp.dto.response.MediaResponse;
import com.loreapp.loreapp.entity.Comment;
import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.EventMedia;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.CommentRepository;
import com.loreapp.loreapp.repository.EventMediaRepository;
import com.loreapp.loreapp.repository.EventRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class MediaService {

    public static final int MAX_PER_EVENT = 10;

    public record Summary(String coverUrl, int count) {}

    @Autowired private EventMediaRepository mediaRepository;
    @Autowired private CommentRepository commentRepository;
    @Autowired private EventRepository eventRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private MediaStorage storage;
    @Autowired private DisplayNameService displayNames;

    public List<MediaResponse> list(String email, Long eventId) {
        Event event = eventAsMember(email, eventId);
        User viewer = userService.getByEmail(email);
        Map<Long, String> names = displayNames.names(event.getGroup());
        return mediaRepository.findByEventOrderByIdAsc(event).stream()
            .map(media -> toResponse(media, viewer, names)).toList();
    }

    public List<MediaResponse> upload(String email, Long eventId, List<MultipartFile> files) {
        Event event = eventAsMember(email, eventId);
        User uploader = userService.getByEmail(email);

        if (files == null || files.isEmpty()) {
            throw new RuntimeException("No s'ha rebut cap foto");
        }
        if (mediaRepository.countByEvent(event) + files.size() > MAX_PER_EVENT) {
            throw new RuntimeException("Un event pot tindre com a màxim " + MAX_PER_EVENT + " fotos");
        }

        List<byte[]> clean = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                clean.add(ImageNormalizer.toCleanJpeg(file.getBytes()));
            } catch (IOException e) {
                throw new RuntimeException("No s'ha pogut llegir el fitxer");
            }
        }

        String folder = "loreapp/group-" + event.getGroup().getId();
        List<MediaStorage.StoredImage> stored = new ArrayList<>();
        List<EventMedia> saved = new ArrayList<>();
        try {
            for (byte[] jpeg : clean) {
                MediaStorage.StoredImage image = storage.upload(jpeg, folder);
                stored.add(image);

                EventMedia media = new EventMedia();
                media.setEvent(event);
                media.setUploadedBy(uploader);
                media.setPublicId(image.publicId());
                media.setVersion(image.version());
                media.setFormat(image.format());
                media.setWidth(image.width());
                media.setHeight(image.height());
                saved.add(mediaRepository.save(media));
            }
        } catch (RuntimeException e) {
            // Do not leave orphan files in the cloud if something failed half way.
            mediaRepository.deleteAll(saved);
            stored.forEach(image -> {
                try { storage.delete(image.publicId()); } catch (RuntimeException ignored) { }
            });
            throw e;
        }
        Map<Long, String> names = displayNames.names(event.getGroup());
        return saved.stream().map(media -> toResponse(media, uploader, names)).toList();
    }

    @Transactional
    public void delete(String email, Long mediaId) {
        EventMedia media = mediaAsMember(email, mediaId);
        User user = userService.getByEmail(email);
        if (!canDelete(media, user)) {
            throw new RuntimeException("Només pot esborrar-la qui l'ha pujada o l'administrador del grup");
        }
        commentRepository.deleteByMedia(media);
        mediaRepository.delete(media);
        storage.delete(media.getPublicId());   // if this fails the whole deletion is rolled back
    }

    public List<CommentResponse> getComments(String email, Long mediaId) {
        EventMedia media = mediaAsMember(email, mediaId);
        Map<Long, String> names = displayNames.names(media.getEvent().getGroup());
        return commentRepository.findByMediaOrderByCreatedAtAsc(media).stream()
            .map(c -> CommentResponse.from(c, storage, names)).toList();
    }

    public CommentResponse addComment(String email, Long mediaId, CreateCommentRequest request) {
        EventMedia media = mediaAsMember(email, mediaId);
        Comment comment = new Comment();
        comment.setEvent(media.getEvent());
        comment.setMedia(media);
        comment.setUser(userService.getByEmail(email));
        comment.setContent(request.content());
        return CommentResponse.from(commentRepository.save(comment), storage,
            displayNames.names(media.getEvent().getGroup()));
    }

    /** Cover picture and photo count of each event, in one query, for the timeline. */
    public Map<Long, Summary> summaries(Collection<Event> events) {
        Map<Long, Summary> result = new HashMap<>();
        if (events.isEmpty()) return result;

        Map<Long, List<EventMedia>> byEvent = new HashMap<>();
        for (EventMedia media : mediaRepository.findByEventInOrderByIdAsc(events)) {
            byEvent.computeIfAbsent(media.getEvent().getId(), id -> new ArrayList<>()).add(media);
        }
        byEvent.forEach((eventId, list) -> result.put(eventId, new Summary(storage.thumbUrl(list.get(0)), list.size())));
        return result;
    }

    private MediaResponse toResponse(EventMedia media, User viewer, Map<Long, String> names) {
        return new MediaResponse(
            media.getId(),
            media.getEvent().getId(),
            storage.thumbUrl(media),
            storage.fullUrl(media),
            media.getWidth(),
            media.getHeight(),
            DisplayNameService.of(media.getUploadedBy(), names),
            canDelete(media, viewer),
            commentRepository.countByMedia(media),
            media.getCreatedAt());
    }

    private boolean canDelete(EventMedia media, User user) {
        if (media.getUploadedBy().getId().equals(user.getId())) return true;
        return groupMemberRepository.findByGroupAndUser(media.getEvent().getGroup(), user)
            .map(member -> "ADMIN".equals(member.getRole()))
            .orElse(false);
    }

    private Event eventAsMember(String email, Long eventId) {
        Event event = eventRepository.findById(eventId)
            .orElseThrow(() -> new RuntimeException("Event no trobat"));
        if (!groupService.isMember(email, event.getGroup().getId())) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        return event;
    }

    private EventMedia mediaAsMember(String email, Long mediaId) {
        EventMedia media = mediaRepository.findById(mediaId)
            .orElseThrow(() -> new RuntimeException("Foto no trobada"));
        if (!groupService.isMember(email, media.getEvent().getGroup().getId())) {
            throw new RuntimeException("No ets membre d'aquest grup");
        }
        return media;
    }
}
