package corelinks.henry.hshopplus.shop;

import java.util.Locale;
import java.util.Optional;

public record MenuAction(Type type, String argument) {

    public enum Type {
        OPEN, BACK, CLOSE, SOUND, MESSAGE, PLAYER_COMMAND, BUY, SELL, QUANTITY, SELL_GUI, REFRESH
    }

    public static Optional<MenuAction> parse(String line) {
        if (line == null) {
            return Optional.empty();
        }
        String trimmed = line.trim();
        int end = trimmed.indexOf(']');
        if (!trimmed.startsWith("[") || end < 2) {
            return Optional.empty();
        }
        String tag = trimmed.substring(1, end).toUpperCase(Locale.ROOT);
        String argument = trimmed.substring(end + 1).trim();
        Type type = switch (tag) {
            case "OPEN" -> Type.OPEN;
            case "BACK" -> Type.BACK;
            case "CLOSE" -> Type.CLOSE;
            case "SOUND" -> Type.SOUND;
            case "MESSAGE" -> Type.MESSAGE;
            case "PLAYER" -> Type.PLAYER_COMMAND;
            case "BUY" -> Type.BUY;
            case "SELL" -> Type.SELL;
            case "QUANTITY" -> Type.QUANTITY;
            case "SELLGUI" -> Type.SELL_GUI;
            case "REFRESH" -> Type.REFRESH;
            default -> null;
        };
        return type == null ? Optional.empty() : Optional.of(new MenuAction(type, argument));
    }
}
