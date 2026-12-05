package gym.service;

import gym.model.TrainingSession;

public record SessionStats(TrainingSession session, int bookings, int visits) {
    public int freePlaces() {
        return session.capacity() - bookings;
    }
}
