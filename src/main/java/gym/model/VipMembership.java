package gym.model;

import java.time.LocalDate;

public final class VipMembership extends AdvancedMembership {
    public VipMembership(LocalDate start) {
        super(start);
    }

    @Override
    public Tier tier() {
        return Tier.VIP;
    }

    @Override
    public long price() {
        return 30_000L;
    }
}
