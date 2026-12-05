package gym.repository;

import gym.model.Attendance;
import gym.model.Booking;
import gym.model.Coach;
import gym.model.Member;
import gym.model.Payment;
import gym.model.TrainingSession;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public record GymData(
        Repository<Member> members,
        Repository<Coach> coaches,
        Repository<TrainingSession> sessions,
        Set<Booking> bookings,
        Set<Attendance> attendances,
        List<Payment> payments) {

    public GymData {
        Objects.requireNonNull(members, "Репозиторий клиентов");
        Objects.requireNonNull(coaches, "Репозиторий тренеров");
        Objects.requireNonNull(sessions, "Репозиторий занятий");
        bookings = Collections.unmodifiableSet(new LinkedHashSet<>(bookings));
        attendances = Collections.unmodifiableSet(new LinkedHashSet<>(attendances));
        payments = List.copyOf(payments);
    }

    public static GymData empty() {
        return new GymData(new MapRepository<>(Map.of()), new MapRepository<>(Map.of()),
                new MapRepository<>(Map.of()), Set.of(), Set.of(), List.of());
    }
}
