package gym.service;

import gym.model.Membership;
import gym.model.Payment;

public record MembershipSale(Membership membership, Payment payment) {
}
