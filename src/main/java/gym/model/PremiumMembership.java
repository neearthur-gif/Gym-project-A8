package gym.model;

import java.time.LocalDate;

public final class PremiumMembership extends AdvancedMembership {
    public PremiumMembership(LocalDate start) {
        super(start);
    }

    @Override
    public Tier tier() {
        return Tier.PREMIUM;
    }

    @Override
    public long price() {
        return 18_000L;
    }
}
