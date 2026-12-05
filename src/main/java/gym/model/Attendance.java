package gym.model;

public record Attendance(int memberId, int sessionId) {
    public Attendance {
        Checks.positiveId(memberId);
        Checks.positiveId(sessionId);
    }

    public Booking booking() {
        return new Booking(memberId, sessionId);
    }
}
