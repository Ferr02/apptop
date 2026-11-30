package com.loreapp.loreapp.service;

import com.loreapp.loreapp.entity.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Every text the server writes comes from messages.properties (English, the base) or messages_&lt;language&gt;.properties.
 * Adding a language is adding its file. A language or a text that is missing falls back to English.
 */
@Component
public class Messages {

    private final MessageSource source;

    @Autowired
    public Messages(MessageSource source) {
        this.source = source;
    }

    /** The texts without Spring around (for plain classes and their tests): always English. */
    static Texts base() {
        ResourceBundleMessageSource bundle = new ResourceBundleMessageSource();
        bundle.setBasename("messages");
        bundle.setDefaultEncoding("UTF-8");
        bundle.setFallbackToSystemLocale(false);
        bundle.setAlwaysUseMessageFormat(true);
        return (code, args) -> bundle.getMessage(code, args, Locale.ENGLISH);
    }

    interface Texts {
        String get(String code, Object... args);
    }

    /** In the language of the request being answered. */
    public String get(String code, Object... args) {
        return get(LocaleContextHolder.getLocale(), code, args);
    }

    public String get(Locale language, String code, Object... args) {
        return source.getMessage(code, args, language);
    }

    /** The language to write to this person in, when there is no request around (notifications). */
    public static Locale localeOf(User user) {
        return user.getLanguage() == null ? Locale.ENGLISH : supported(Locale.of(user.getLanguage()));
    }

    /** The same language if the server has its texts; English otherwise. */
    public static Locale supported(Locale language) {
        String file = "/messages_" + language.getLanguage() + ".properties";
        return Messages.class.getResource(file) != null ? language : Locale.ENGLISH;
    }
}
