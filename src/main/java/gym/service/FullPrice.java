package gym.service;

import gym.model.Membership;

public final class FullPrice implements PriceStrategy {
    @Override
    public long calculate(Membership membership) {
        return membership.price();
    }
}
