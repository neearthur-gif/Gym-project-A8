package gym.model;

import java.time.LocalDate;
import java.util.Objects;

public abstract class Membership {
    private final LocalDate start;

    protected Membership(LocalDate start) {
        this.start = Objects.requireNonNull(start, "Укажите дату начала абонемента.");
    }

    public final LocalDate start() {
        return start;
    }

    public final LocalDate end() {
        return start.plusDays(durationDays() - 1L);
    }

    public final boolean isValidOn(LocalDate date) {
        return !date.isBefore(start) && !date.isAfter(end());
    }

    public abstract Tier tier();

    public abstract long price();

    protected abstract int durationDays();
}
