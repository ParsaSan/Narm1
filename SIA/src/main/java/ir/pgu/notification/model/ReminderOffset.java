package ir.pgu.notification.model;

public enum ReminderOffset {

    ONE_DAY(1440),
    ONE_HOUR(60);

    private final int minutes;

    ReminderOffset(int minutes) {
        this.minutes = minutes;
    }

    public int getMinutes() {
        return minutes;
    }
}