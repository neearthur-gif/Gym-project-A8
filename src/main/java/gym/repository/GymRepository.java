package gym.repository;

import java.io.IOException;

public interface GymRepository {
    GymData read();

    void save(GymData data) throws IOException;
}
