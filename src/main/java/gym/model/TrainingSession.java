package gym.model;

import java.time.LocalDateTime;
import java.util.Objects;

public record TrainingSession(int id, String title, int coachId, LocalDateTime startsAt, int capacity)
        implements Identified, Comparable<TrainingSession> {
    public TrainingSession {
        Checks.positiveId(id);
        title = Checks.title(title);
        Checks.positiveId(coachId);
        Objects.requireNonNull(startsAt, "Укажите дату и время занятия.");
        if (capacity <= 0) {
            throw new IllegalArgumentException("Вместимость занятия должна быть положительной.");
        }
    }

    @Override
    public int compareTo(TrainingSession other) {
        int byStart = startsAt.compareTo(other.startsAt);
        if (byStart != 0) {
            return byStart;
        }
        return Integer.compare(id, other.id);
    }
}
