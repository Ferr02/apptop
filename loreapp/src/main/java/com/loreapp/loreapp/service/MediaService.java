package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.request.CreateCommentRequest;
import com.loreapp.loreapp.dto.response.CommentResponse;
import com.loreapp.loreapp.dto.response.HeartsResponse;
import com.loreapp.loreapp.dto.response.MediaResponse;
import com.loreapp.loreapp.entity.Comment;
import com.loreapp.loreapp.entity.Event;
import com.loreapp.loreapp.entity.EventMedia;
import com.loreapp.loreapp.entity.PhotoHeart;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.CommentRepository;
import com.loreapp.loreapp.repository.EventMediaRepository;
import com.loreapp.loreapp.repository.EventRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import com.loreapp.loreapp.repository.PhotoHeartRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.slf4j.LoggerFactory;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class MediaService {

    public static final int MAX_PER_EVENT = 10;

    /** The cover, the photo count and the hearts of all an event's photos together. */
    public record Summary(String coverUrl, int count, long hearts) {}

    @Autowired private EventMediaRepository mediaRepository;
    @Autowired private PhotoHeartRepository heartRepository;
    @Autowired private CommentRepository commentRepository;
    @Autowired private EventRepository eventRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private MediaStorage storage;
    @Autowired private DisplayNameService displayNames;
    @Autowired private CommentService commentService;
    @Autowired private ActivityNotificationService activity;

    public List<MediaResponse> list(String email, Long eventId) {
        Event event = eventAsMember(email, eventId);
        User viewer = userService.getByEmail(email);
        Map<Long, String> names = displayNames.names(event.getGroup());
        List<EventMedia> photos = mediaRepository.findByEventOrderByIdAsc(event);

        // The hearts of all the event's photos in one query: everybody's total and the viewer's own, per photo.
        Map<Long, Long> totals = new HashMap<>();
        Map<Long, Integer> mine = new HashMap<>();
        if (!photos.isEmpty()) {
            for (PhotoHeart h : heartRepository.findByMediaIn(photos)) {
                totals.merge(h.getMedia().getId(), (long) h.getHearts(), Long::sum);
                if (h.getUser().getId().equals(viewer.getId())) mine.put(h.getMedia().getId(), h.getHearts());
            }
        }
        return photos.stream()
            .map(media -> toResponse(media, viewer, names,
                mine.getOrDefault(media.getId(), 0), totals.getOrDefault(media.getId(), 0L)))
            .toList();
    }

    /**
     * Sets the level of the viewer's heart on a photo: 1 to 5, or 0 to take it off. Any member of the group can give hearts, to
     * any photo (their own included). Returns the new numbers so the screen can update.
     */
    @Transactional
    public HeartsResponse setHearts(String email, Long mediaId, int hearts) {
        if (hearts < 0 || hearts > PhotoHeart.MAX_HEARTS) {
            throw new ApiException("media.heartLevel");
        }
        EventMedia media = mediaAsMember(email, mediaId);
        User user = userService.getByEmail(email);

        Optional<PhotoHeart> existing = heartRepository.findByMediaAndUser(media, user);
        if (hearts == 0) {
            existing.ifPresent(heartRepository::delete);
        } else {
            PhotoHeart heart = existing.orElseGet(PhotoHeart::new);
            heart.setMedia(media);
            heart.setUser(user);
            heart.setHearts(hearts);
            heart.setUpdatedAt(LocalDateTime.now());
            heartRepository.save(heart);
        }
        heartRepository.flush();
        return new HeartsResponse(hearts, heartRepository.totalOfPhoto(media), heartRepository.totalOfEvent(media.getEvent()));
    }

    public List<MediaResponse> upload(String email, Long eventId, List<MultipartFile> files) {
        Event event = eventAsMember(email, eventId);
        User uploader = userService.getByEmail(email);

        if (files == null || files.isEmpty()) {
            throw new ApiException("media.none");
        }
        if (mediaRepository.countByEvent(event) + files.size() > MAX_PER_EVENT) {
            throw new ApiException("media.limit", MAX_PER_EVENT);
        }

        List<byte[]> clean = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                clean.add(ImageNormalizer.toCleanJpeg(file.getBytes()));
            } catch (IOException e) {
                throw new ApiException("file.unreadable");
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
        activity.photosAdded(event, uploader, saved.stream().map(EventMedia::getId).toList());
        Map<Long, String> names = displayNames.names(event.getGroup());
        return saved.stream().map(media -> toResponse(media, uploader, names, 0, 0L)).toList();
    }

    /** Marks (or unmarks) a photo as "everybody in the group appears". Only who uploaded it or the administrator can. */
    @Transactional
    public MediaResponse setGroupPhoto(String email, Long mediaId, boolean groupPhoto) {
        EventMedia media = mediaAsMember(email, mediaId);
        User user = userService.getByEmail(email);
        if (!canDelete(media, user)) {
            throw new ApiException("media.cannotMark");
        }
        media.setGroupPhoto(groupPhoto);
        mediaRepository.save(media);
        return toResponse(media, user, displayNames.names(media.getEvent().getGroup()),
            heartRepository.findByMediaAndUser(media, user).map(PhotoHeart::getHearts).orElse(0),
            heartRepository.totalOfPhoto(media));
    }

    @Transactional
    public void delete(String email, Long mediaId) {
        EventMedia media = mediaAsMember(email, mediaId);
        User user = userService.getByEmail(email);
        if (!canDelete(media, user)) {
            throw new ApiException("media.cannotDelete");
        }
        commentRepository.deleteByMedia(media);
        heartRepository.deleteByMedia(media);
        mediaRepository.delete(media);
        storage.delete(media.getPublicId());   // if this fails the whole deletion is rolled back
    }

    /**
     * Removes every photo of an event that is being deleted (inside its transaction; the comments are already gone). The
     * files in the cloud are only removed once the database has really changed, so a failure never leaves photos without
     * their file; a file that cannot be removed then is left behind and logged.
     */
    public void deleteAllOf(Event event) {
        List<EventMedia> photos = mediaRepository.findByEventOrderByIdAsc(event);
        photos.forEach(heartRepository::deleteByMedia);
        mediaRepository.deleteAll(photos);
        List<String> files = photos.stream().map(EventMedia::getPublicId).toList();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (String file : files) {
                    try {
                        storage.delete(file);
                    } catch (RuntimeException e) {
                        LoggerFactory.getLogger(MediaService.class).warn("A deleted event left a file behind: {}", file, e);
                    }
                }
            }
        });
    }

    public List<CommentResponse> getComments(String email, Long mediaId) {
        EventMedia media = mediaAsMember(email, mediaId);
        return commentService.toResponses(commentRepository.findByMediaOrderByCreatedAtAsc(media),
            media.getEvent().getGroup(), userService.getByEmail(email));
    }

    public CommentResponse addComment(String email, Long mediaId, CreateCommentRequest request) {
        EventMedia media = mediaAsMember(email, mediaId);
        Comment comment = new Comment();
        comment.setEvent(media.getEvent());
        comment.setMedia(media);
        User user = userService.getByEmail(email);
        comment.setUser(user);
        comment.setContent(request.content());
        return commentService.toResponse(commentRepository.save(comment), media.getEvent().getGroup(), user);
    }

    /** Cover picture, photo count and hearts of each event, in two queries, for the timeline. */
    public Map<Long, Summary> summaries(Collection<Event> events) {
        Map<Long, Summary> result = new HashMap<>();
        if (events.isEmpty()) return result;

        Map<Long, Long> hearts = new HashMap<>();
        for (Object[] row : heartRepository.totalsByEvent(events)) {
            hearts.put((Long) row[0], ((Number) row[1]).longValue());
        }
        Map<Long, List<EventMedia>> byEvent = new HashMap<>();
        for (EventMedia media : mediaRepository.findByEventInOrderByIdAsc(events)) {
            byEvent.computeIfAbsent(media.getEvent().getId(), id -> new ArrayList<>()).add(media);
        }
        byEvent.forEach((eventId, list) -> result.put(eventId,
            new Summary(storage.thumbUrl(list.get(0)), list.size(), hearts.getOrDefault(eventId, 0L))));
        return result;
    }

    private MediaResponse toResponse(EventMedia media, User viewer, Map<Long, String> names, int myHearts, long totalHearts) {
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
            myHearts,
            totalHearts,
            media.isGroupPhoto(),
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
            .orElseThrow(() -> new ApiException("event.notFound"));
        if (!groupService.isMember(email, event.getGroup().getId())) {
            throw new ApiException("group.notMember");
        }
        return event;
    }

    private EventMedia mediaAsMember(String email, Long mediaId) {
        EventMedia media = mediaRepository.findById(mediaId)
            .orElseThrow(() -> new ApiException("media.notFound"));
        if (!groupService.isMember(email, media.getEvent().getGroup().getId())) {
            throw new ApiException("group.notMember");
        }
        return media;
    }
}
