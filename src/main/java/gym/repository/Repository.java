package gym.repository;

import gym.model.Identified;

import java.util.List;
import java.util.Optional;

public interface Repository<T extends Identified> {
    Optional<T> findById(int id);

    List<T> findAll();

    /** Возвращает новую версию репозитория с добавленным или обновлённым объектом. */
    Repository<T> with(T value);
}
