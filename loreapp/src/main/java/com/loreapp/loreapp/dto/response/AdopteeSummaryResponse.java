package com.loreapp.loreapp.dto.response;

import com.loreapp.loreapp.entity.Adoptee;
import com.loreapp.loreapp.service.MediaStorage;

/** An adoptee as shown inside an event. */
public record AdopteeSummaryResponse(Long id, String name, String photoUrl) {
    public static AdopteeSummaryResponse from(Adoptee adoptee, MediaStorage storage) {
        return new AdopteeSummaryResponse(adoptee.getId(), adoptee.getName(),
            storage.adopteePhotoUrl(adoptee.getPhotoPublicId(), adoptee.getPhotoVersion(), adoptee.getPhotoFormat()));
    }
}
