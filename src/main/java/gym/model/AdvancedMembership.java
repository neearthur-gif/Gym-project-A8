package gym.model;

import java.time.LocalDate;

public abstract class AdvancedMembership extends Membership {
    protected AdvancedMembership(LocalDate start) {
        super(start);
    }

    @Override
    protected final int durationDays() {
        return 60;
    }
}
