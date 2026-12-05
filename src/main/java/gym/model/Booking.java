package gym.model;

public record Booking(int memberId, int sessionId) {
    public Booking {
        Checks.positiveId(memberId);
        Checks.positiveId(sessionId);
    }
}
