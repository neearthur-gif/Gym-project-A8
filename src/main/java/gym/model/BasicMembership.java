package gym.model;

import java.time.LocalDate;

public final class BasicMembership extends Membership {
    public BasicMembership(LocalDate start) {
        super(start);
    }

    @Override
    public Tier tier() {
        return Tier.BASIC;
    }

    @Override
    public long price() {
        return 10_000L;
    }

    @Override
    protected int durationDays() {
        return 30;
    }
}
