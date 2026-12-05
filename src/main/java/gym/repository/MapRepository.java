package gym.repository;

import gym.model.Identified;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class MapRepository<T extends Identified> implements Repository<T> {
    private final Map<Integer, T> records;

    MapRepository(Map<Integer, T> records) {
        this.records = new LinkedHashMap<>(records);
    }

    @Override
    public Optional<T> findById(int id) {
        return Optional.ofNullable(records.get(id));
    }

    @Override
    public List<T> findAll() {
        return List.copyOf(records.values());
    }

    @Override
    public Repository<T> with(T value) {
        Map<Integer, T> updated = new LinkedHashMap<>(records);
        updated.put(value.id(), value);
        return new MapRepository<>(updated);
    }
}
