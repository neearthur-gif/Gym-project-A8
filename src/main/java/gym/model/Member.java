package gym.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public record Member(int id, String name, List<Membership> memberships) implements Identified {
    public Member {
        Checks.positiveId(id);
        name = Checks.title(name);
        memberships = List.copyOf(memberships).stream()
                .sorted(Comparator.comparing(Membership::start))
                .toList();

        LocalDate previousEnd = null;
        for (Membership membership : memberships) {
            if (previousEnd != null && !membership.start().isAfter(previousEnd)) {
                throw new IllegalArgumentException("Периоды абонементов не могут пересекаться.");
            }
            previousEnd = membership.end();
        }
    }

    public Member withMembership(Membership membership) {
        List<Membership> updated = new ArrayList<>(memberships);
        updated.add(membership);
        return new Member(id, name, updated);
    }

    public Optional<Membership> latestMembership() {
        if (memberships.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(memberships.get(memberships.size() - 1));
    }

    public Optional<Membership> membershipOn(LocalDate date) {
        return memberships.stream()
                .filter(membership -> membership.isValidOn(date))
                .findFirst();
    }
}
