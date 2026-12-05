package gym.app;

import gym.repository.FileGymRepository;
import gym.service.FullPrice;
import gym.service.GymService;
import gym.service.RenewalPrice;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Clock;

public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        PrintWriter output = new PrintWriter(new OutputStreamWriter(System.out, StandardCharsets.UTF_8), true);
        if (args.length > 1) {
            output.println("Запуск: java -cp out gym.app.Main [путь-к-файлу-данных]");
            System.exit(2);
            return;
        }

        Path dataPath;
        FileGymRepository repository;
        try {
            dataPath = Path.of(args.length == 0 ? "data/gym.txt" : args[0]);
            repository = new FileGymRepository(dataPath);
        } catch (IOException | InvalidPathException exception) {
            output.println("Не удалось открыть данные: " + exception.getMessage());
            output.println("Если файл существует, приложение оставило его без изменений.");
            System.exit(1);
            return;
        }

        GymService service = new GymService(repository, new FullPrice(), new RenewalPrice(),
                Clock.systemDefaultZone());
        try (var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            new ConsoleMenu(service, input, output).run(dataPath);
        } catch (IOException exception) {
            output.println("Ошибка чтения ввода: " + exception.getMessage());
            System.exit(1);
        }
    }
}
