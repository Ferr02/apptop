package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.CommentResponse;
import com.loreapp.loreapp.entity.Comment;
import com.loreapp.loreapp.entity.LoreGroup;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.CommentRepository;
import com.loreapp.loreapp.repository.GroupMemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/** What event comments and photo comments share: how they are sent to the app and who can delete them. */
@Service
public class CommentService {

    @Autowired private CommentRepository commentRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private UserService userService;
    @Autowired private GroupService groupService;
    @Autowired private MediaStorage storage;
    @Autowired private DisplayNameService displayNames;

    /** The comments (all of the same group) as {@code viewer} sees them. */
    public List<CommentResponse> toResponses(List<Comment> comments, LoreGroup group, User viewer) {
        Map<Long, String> names = displayNames.names(group);
        boolean admin = isAdmin(group, viewer);
        return comments.stream()
            .map(c -> CommentResponse.from(c, storage, names, admin || isAuthor(c, viewer)))
            .toList();
    }

    public CommentResponse toResponse(Comment comment, LoreGroup group, User viewer) {
        return toResponses(List.of(comment), group, viewer).get(0);
    }

    /** Only who wrote it or the group's administrator, and only while they belong to the group. */
    @Transactional
    public void delete(String email, Long commentId) {
        Comment comment = commentRepository.findById(commentId)
            .orElseThrow(() -> new ApiException("comment.notFound"));
        LoreGroup group = comment.getEvent().getGroup();
        if (!groupService.isMember(email, group.getId())) {
            throw new ApiException("group.notMember");
        }
        User user = userService.getByEmail(email);
        if (!isAuthor(comment, user) && !isAdmin(group, user)) {
            throw new ApiException("comment.cannotDelete");
        }
        commentRepository.delete(comment);
    }

    private boolean isAuthor(Comment comment, User user) {
        return comment.getUser().getId().equals(user.getId());
    }

    private boolean isAdmin(LoreGroup group, User user) {
        return groupMemberRepository.findByGroupAndUser(group, user)
            .map(member -> "ADMIN".equals(member.getRole()))
            .orElse(false);
    }
}
