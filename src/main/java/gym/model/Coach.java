package gym.model;

public record Coach(int id, String name) implements Identified {
    public Coach {
        Checks.positiveId(id);
        name = Checks.title(name);
    }
}
