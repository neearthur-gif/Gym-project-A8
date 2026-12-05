package gym.model;

import java.time.LocalDate;
import java.util.Objects;

public record Payment(int memberId, Tier tier, LocalDate paidOn, long amount, PaymentType type) {
    public Payment {
        Checks.positiveId(memberId);
        Objects.requireNonNull(tier, "Укажите тариф оплаты.");
        Objects.requireNonNull(paidOn, "Укажите дату оплаты.");
        if (amount <= 0) {
            throw new IllegalArgumentException("Сумма оплаты должна быть положительной.");
        }
        Objects.requireNonNull(type, "Укажите вид оплаты.");
    }
}
