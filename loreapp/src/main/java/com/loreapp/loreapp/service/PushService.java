package com.loreapp.loreapp.service;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import com.loreapp.loreapp.entity.DeviceToken;
import com.loreapp.loreapp.entity.User;
import com.loreapp.loreapp.repository.DeviceTokenRepository;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Sends push notifications to the phones of some users through Firebase Cloud Messaging.
 * The sending runs in the background so it never slows down the request that caused it, and a failure here never
 * breaks that request. If the Firebase key file is missing, push is simply switched off.
 */
@Service
public class PushService {

    private static final Logger log = LoggerFactory.getLogger(PushService.class);
    private static final int BATCH = 500;   // Firebase accepts up to 500 phones per call

    @Value("${firebase.service-account-path:firebase-service-account.json}") private String keyPath;

    @Autowired private DeviceTokenRepository tokenRepository;

    private FirebaseMessaging messaging;   // null when push is not configured
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @PostConstruct
    void init() {
        Path key = Path.of(keyPath);
        if (!Files.exists(key)) {
            log.warn("Push notifications OFF: no Firebase key file at {}", key.toAbsolutePath());
            return;
        }
        try (InputStream in = Files.newInputStream(key)) {
            FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.fromStream(in)).build();
            FirebaseApp app = FirebaseApp.getApps().isEmpty()
                ? FirebaseApp.initializeApp(options) : FirebaseApp.getInstance();
            messaging = FirebaseMessaging.getInstance(app);
            log.info("Push notifications ON");
        } catch (IOException | RuntimeException e) {
            log.error("Push notifications OFF: the Firebase key could not be used ({})", e.getMessage());
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }

    public boolean isEnabled() {
        return messaging != null;
    }

    /**
     * Notifies these users on all their phones. {@code channel} is the Android notification channel ("chat"...);
     * {@code data} tells the app where to go when the notification is tapped.
     */
    public void send(Collection<User> users, String title, String body, String channel, Map<String, String> data) {
        send(users, title, body, channel, data, null);
    }

    /**
     * Same, with a time to live: if the phone cannot be reached within {@code ttl} (it is off or has no connection), Firebase
     * drops the message instead of delivering it late. {@code null} = Firebase's default, 4 weeks (fine for a chat message,
     * wrong for "today is the day").
     */
    public void send(Collection<User> users, String title, String body, String channel, Map<String, String> data,
                     Duration ttl) {
        if (messaging == null || users.isEmpty()) return;
        List<String> tokens = tokenRepository.findByUserIn(users).stream().map(DeviceToken::getToken).toList();
        if (tokens.isEmpty()) {
            log.info("Push '{}': none of the {} recipients has a registered phone", title, users.size());
            return;
        }
        executor.submit(() -> deliver(tokens, title, body, channel, data, ttl));
    }

    /** Same, writing the title and the body once for each language the recipients use. */
    public void sendInEachLanguage(Collection<User> users, Function<Locale, String> title, Function<Locale, String> body,
                                   String channel, Map<String, String> data, Duration ttl) {
        users.stream().collect(Collectors.groupingBy(Messages::localeOf))
            .forEach((language, readers) -> send(readers, title.apply(language), body.apply(language), channel, data, ttl));
    }

    private void deliver(List<String> tokens, String title, String body, String channel, Map<String, String> data,
                         Duration ttl) {
        try {
            for (int from = 0; from < tokens.size(); from += BATCH) {
                List<String> chunk = tokens.subList(from, Math.min(from + BATCH, tokens.size()));
                MulticastMessage message = MulticastMessage.builder()
                    .addAllTokens(chunk)
                    .setNotification(Notification.builder().setTitle(title).setBody(body).build())
                    .putAllData(data)
                    .setAndroidConfig(androidConfig(channel, ttl))
                    .build();
                BatchResponse result = messaging.sendEachForMulticast(message);
                log.info("Push '{}': {} sent, {} failed", title, result.getSuccessCount(), result.getFailureCount());
                result.getResponses().stream().filter(r -> !r.isSuccessful()).forEach(r ->
                    log.warn("Push failed: {}", r.getException() == null ? "unknown" : r.getException().getMessage()));
                forgetDeadTokens(chunk, result);
            }
        } catch (Exception e) {
            log.warn("Push could not be sent: {}", e.getMessage());
        }
    }

    private static AndroidConfig androidConfig(String channel, Duration ttl) {
        AndroidConfig.Builder builder = AndroidConfig.builder()
            .setPriority(AndroidConfig.Priority.HIGH)
            .setNotification(AndroidNotification.builder().setChannelId(channel).build());
        if (ttl != null) builder.setTtl(ttl.toMillis());
        return builder.build();
    }

    /** A phone that has uninstalled the app (or reset it) is not reachable any more: forget its token. */
    private void forgetDeadTokens(List<String> chunk, BatchResponse result) {
        List<SendResponse> responses = result.getResponses();
        for (int i = 0; i < responses.size(); i++) {
            SendResponse r = responses.get(i);
            if (!r.isSuccessful() && r.getException() != null
                    && r.getException().getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED) {
                tokenRepository.deleteByToken(chunk.get(i));
            }
        }
    }
}
