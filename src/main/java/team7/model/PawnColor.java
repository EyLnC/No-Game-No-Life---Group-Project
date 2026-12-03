package team7.model;

import java.util.Locale;
import java.util.Optional;

//new colors can be added only here

public enum PawnColor {
    BLUE,
    RED,
    GREEN,
    YELLOW;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<PawnColor> fromId(String id) {
        if (id == null) {
            return Optional.empty();
        }
        for (PawnColor color : values()) {
            if (color.id().equalsIgnoreCase(id.trim())) {
                return Optional.of(color);
            }
        }
        return Optional.empty();
    }
}
