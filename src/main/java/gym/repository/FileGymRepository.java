package gym.repository;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Objects;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;
import static java.nio.file.StandardOpenOption.CREATE;
import static java.nio.file.StandardOpenOption.WRITE;

public final class FileGymRepository implements GymRepository {
    private final Path path;
    private String savedContents;
    private GymData data;

    public FileGymRepository(Path path) throws IOException {
        this.path = path.toAbsolutePath().normalize();
        try {
            savedContents = readContents();
            data = savedContents == null ? GymData.empty() : SnapshotFormat.read(savedContents);
        } catch (IOException exception) {
            throw new IOException("Не удалось прочитать файл «" + this.path + "». "
                    + exception.getMessage() + ". Исходный файл сохранён.", exception);
        }
    }

    @Override
    public synchronized GymData read() {
        return data;
    }

    @Override
    public synchronized void save(GymData data) throws IOException {
        Objects.requireNonNull(data, "Данные клуба");
        Files.createDirectories(path.getParent());
        Path lockPath = path.resolveSibling(path.getFileName() + ".lock");
        try (FileChannel channel = FileChannel.open(lockPath, CREATE, WRITE);
             FileLock lock = channel.tryLock()) {
            if (lock == null) {
                throw new IOException("Другая копия программы сохраняет данные. Повторите операцию.");
            }
            if (!Objects.equals(savedContents, readContents())) {
                throw new IOException("Файл данных изменился. Перезапустите программу и повторите операцию.");
            }

            String newContents = SnapshotFormat.write(data);
            Path temporary = Files.createTempFile(path.getParent(), "gym-", ".tmp");
            try {
                Files.writeString(temporary, newContents, UTF_8);
                Files.move(temporary, path, ATOMIC_MOVE, REPLACE_EXISTING);
                savedContents = newContents;
                this.data = data;
            } finally {
                Files.deleteIfExists(temporary);
            }
        } catch (OverlappingFileLockException exception) {
            throw new IOException("Другая копия программы сохраняет данные. Повторите операцию.", exception);
        }
    }

    private String readContents() throws IOException {
        try {
            return Files.readString(path, UTF_8);
        } catch (NoSuchFileException exception) {
            return null;
        }
    }
}
