package gym.service;

import gym.model.Membership;

public interface PriceStrategy {
    // Возвращает сумму в целых тенге в диапазоне от 1 до базовой цены.
    long calculate(Membership membership);
}
