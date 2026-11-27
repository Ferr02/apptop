package com.loreapp.loreapp.service;

import com.loreapp.loreapp.dto.response.UserResponse;
import com.loreapp.loreapp.dto.response.UserSummaryResponse;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
public class UserService {

    @Autowired private UserRepository userRepository;
    @Autowired private MediaStorage storage;

    public User getByEmail(String email) {
        return userRepository.findByEmail(email)
            .orElseThrow(() -> new RuntimeException("Usuari no trobat"));
    }

    public UserResponse getProfile(String email) {
        return UserResponse.from(getByEmail(email), storage);
    }

    public List<UserSummaryResponse> search(String text) {
        return userRepository.findByUsernameContainingIgnoreCase(text.trim()).stream()
            .filter(user -> !user.getEmail().endsWith(AccountService.DELETED_DOMAIN))
            .limit(20).map(user -> UserSummaryResponse.from(user, storage)).toList();
    }

    public UserResponse updateProfile(String email, String description) {
        User user = getByEmail(email);
        user.setDescription(description);
        userRepository.save(user);
        return UserResponse.from(user, storage);
    }

    /** Sets the profile picture; the previous one is removed from the cloud. */
    public UserResponse setPhoto(String email, MultipartFile file) {
        User user = getByEmail(email);

        byte[] jpeg;
        try {
            jpeg = ImageNormalizer.toCleanJpeg(file.getBytes());
        } catch (IOException e) {
            throw new RuntimeException("No s'ha pogut llegir el fitxer");
        }

        String oldPublicId = user.getPhotoPublicId();
        MediaStorage.StoredImage image = storage.upload(jpeg, "loreapp/users/user-" + user.getId());
        user.setPhotoPublicId(image.publicId());
        user.setPhotoVersion(image.version());
        user.setPhotoFormat(image.format());
        try {
            userRepository.save(user);
        } catch (RuntimeException e) {
            try { storage.delete(image.publicId()); } catch (RuntimeException ignored) { }
            throw e;
        }
        if (oldPublicId != null) {
            try { storage.delete(oldPublicId); } catch (RuntimeException ignored) { }
        }
        return UserResponse.from(user, storage);
    }
}
