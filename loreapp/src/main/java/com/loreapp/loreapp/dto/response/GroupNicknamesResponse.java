package com.loreapp.loreapp.dto.response;

import java.util.List;

/** The nicknames a person has in one group, as that person sees them (without who proposed them). */
public record GroupNicknamesResponse(Long groupId, String groupName, List<NicknameResponse> nicknames) {}
