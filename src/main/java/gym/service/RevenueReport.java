package gym.service;

import gym.model.Payment;

import java.util.List;

public record RevenueReport(List<Payment> payments, long total) {
    public RevenueReport {
        payments = List.copyOf(payments);
    }
}
