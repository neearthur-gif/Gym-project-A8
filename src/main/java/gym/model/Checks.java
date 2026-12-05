package gym.model;

final class Checks {
    private Checks() {
    }

    static void positiveId(int id) {
        if (id <= 0) {
            throw new IllegalArgumentException("Идентификатор должен быть положительным.");
        }
    }

    static String title(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Введите непустое имя или название.");
        }
        String cleaned = value.strip();
        if (cleaned.length() > 100 || cleaned.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Имя или название должно содержать до 100 символов без управляющих знаков.");
        }
        return cleaned;
    }
}
