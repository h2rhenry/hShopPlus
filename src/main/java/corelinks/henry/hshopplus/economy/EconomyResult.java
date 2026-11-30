package corelinks.henry.hshopplus.economy;

public record EconomyResult(boolean success, String message) {

    public static EconomyResult ok() {
        return new EconomyResult(true, "");
    }

    public static EconomyResult failure(String message) {
        return new EconomyResult(false, message == null ? "unknown error" : message);
    }
}
