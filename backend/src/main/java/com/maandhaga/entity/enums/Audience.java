package com.maandhaga.entity.enums;

import java.util.Locale;

/** Who a category (and so its products) is for. */
public enum Audience {
    WOMEN, MEN;

    /** The value used by the API and in page addresses. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** "women" / "men" (any case); anything else, including null, means no restriction. */
    public static Audience parse(String value) {
        for (Audience a : values()) {
            if (a.name().equalsIgnoreCase(value)) {
                return a;
            }
        }
        return null;
    }
}
