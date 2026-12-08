package com.loreapp.loreapp.dto.response;

import java.util.List;

public record NotificationSettingsResponse(boolean chat, boolean plans, boolean groupPhoto, boolean activity,
                                           List<GroupMute> groups) {

    /** {@code mute}: "OFF", "TEMPORARY" or "ALWAYS". {@code minutesLeft} only counts when it is temporary. */
    public record GroupMute(Long groupId, String name, String mute, long minutesLeft) {}
}
