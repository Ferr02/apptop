package com.loreapp.loreapp.dto.response;

/**
 * A group as it appears in the search: nothing about who created it. {@code status} is the searcher's
 * relation to it: MEMBER, PENDING (a join request waits for an administrator) or NONE.
 */
public record GroupSearchResponse(Long id, String name, String description, String photoUrl, String status) {}
