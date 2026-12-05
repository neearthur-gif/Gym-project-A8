package gym.model;

import java.time.LocalDate;

public enum Tier {
    BASIC("Basic"),
    PREMIUM("Premium"),
    VIP("VIP");

    private final String displayName;

    Tier(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public Membership create(LocalDate start) {
        return switch (this) {
            case BASIC -> new BasicMembership(start);
            case PREMIUM -> new PremiumMembership(start);
            case VIP -> new VipMembership(start);
        };
    }
}
