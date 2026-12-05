package gym.service;

import gym.model.Membership;

public final class RenewalPrice implements PriceStrategy {
    @Override
    public long calculate(Membership membership) {
        return membership.price() - membership.price() / 10;
    }
}
