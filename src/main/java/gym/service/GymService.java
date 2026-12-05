package gym.service;

import gym.exception.BusinessException;
import gym.model.Attendance;
import gym.model.Booking;
import gym.model.Coach;
import gym.model.Identified;
import gym.model.Member;
import gym.model.Membership;
import gym.model.Payment;
import gym.model.PaymentType;
import gym.model.Tier;
import gym.model.TrainingSession;
import gym.repository.GymData;
import gym.repository.GymRepository;
import gym.repository.Repository;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

public final class GymService {
    private final GymRepository repository;
    private final PriceStrategy fullPrice;
    private final PriceStrategy renewalPrice;
    private final Clock clock;

    public GymService(GymRepository repository, PriceStrategy fullPrice,
                      PriceStrategy renewalPrice, Clock clock) {
        this.repository = Objects.requireNonNull(repository);
        this.fullPrice = Objects.requireNonNull(fullPrice);
        this.renewalPrice = Objects.requireNonNull(renewalPrice);
        this.clock = Objects.requireNonNull(clock);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public synchronized Member registerMember(String name) throws BusinessException, IOException {
        GymData data = repository.read();
        Member member = new Member(nextId(data.members()), name, List.of());
        repository.save(new GymData(data.members().with(member), data.coaches(), data.sessions(),
                data.bookings(), data.attendances(), data.payments()));
        return member;
    }

    public Member member(int memberId) throws BusinessException {
        return findMember(repository.read(), memberId);
    }

    public synchronized MembershipSale purchase(int memberId, Tier tier) throws BusinessException, IOException {
        GymData data = repository.read();
        Member member = findMember(data, memberId);
        LocalDate today = today();
        if (member.latestMembership().filter(period -> !period.end().isBefore(today)).isPresent()) {
            throw new BusinessException("У клиента уже есть действующий абонемент. Используйте продление.");
        }
        Membership membership = tier.create(today);
        return saveSale(data, member, membership, today, PaymentType.PURCHASE, fullPrice);
    }

    public synchronized MembershipSale renew(int memberId) throws BusinessException, IOException {
        GymData data = repository.read();
        Member member = findMember(data, memberId);
        Membership previous = member.latestMembership()
                .orElseThrow(() -> new BusinessException("Сначала оформите абонемент."));
        LocalDate today = today();
        LocalDate start = previous.end().isBefore(today) ? today : previous.end().plusDays(1);
        Membership membership = previous.tier().create(start);
        return saveSale(data, member, membership, today, PaymentType.RENEWAL, renewalPrice);
    }

    public synchronized Coach addCoach(String name) throws BusinessException, IOException {
        GymData data = repository.read();
        Coach coach = new Coach(nextId(data.coaches()), name);
        repository.save(new GymData(data.members(), data.coaches().with(coach), data.sessions(),
                data.bookings(), data.attendances(), data.payments()));
        return coach;
    }

    public synchronized TrainingSession addSession(String title, int coachId, LocalDateTime startsAt, int capacity)
            throws BusinessException, IOException {
        GymData data = repository.read();
        if (data.coaches().findById(coachId).isEmpty()) {
            throw new BusinessException("Тренер с ID " + coachId + " не найден.");
        }
        TrainingSession session = new TrainingSession(nextId(data.sessions()), title, coachId, startsAt, capacity);
        repository.save(new GymData(data.members(), data.coaches(), data.sessions().with(session),
                data.bookings(), data.attendances(), data.payments()));
        return session;
    }

    public List<SessionStats> sessionList() {
        GymData data = repository.read();
        return data.sessions().findAll().stream()
                .sorted()
                .map(session -> stats(data, session))
                .filter(stats -> stats.freePlaces() > 0)
                .toList();
    }

    public synchronized void book(int memberId, int sessionId) throws BusinessException, IOException {
        GymData data = repository.read();
        Member member = findMember(data, memberId);
        TrainingSession session = findSession(data, sessionId);
        Booking booking = new Booking(memberId, sessionId);
        if (data.bookings().contains(booking)) {
            throw new BusinessException("Клиент уже записан на это занятие.");
        }
        requireMembership(member, session);
        if (stats(data, session).freePlaces() == 0) {
            throw new BusinessException("На занятии нет свободных мест.");
        }
        var bookings = new HashSet<>(data.bookings());
        bookings.add(booking);
        repository.save(new GymData(data.members(), data.coaches(), data.sessions(),
                bookings, data.attendances(), data.payments()));
    }

    public synchronized void attend(int memberId, int sessionId) throws BusinessException, IOException {
        GymData data = repository.read();
        Member member = findMember(data, memberId);
        TrainingSession session = findSession(data, sessionId);
        Attendance attendance = new Attendance(memberId, sessionId);
        if (!data.bookings().contains(attendance.booking())) {
            throw new BusinessException("Для посещения сначала нужна запись на занятие.");
        }
        if (data.attendances().contains(attendance)) {
            throw new BusinessException("Посещение уже отмечено.");
        }
        requireMembership(member, session);
        if (session.startsAt().toLocalDate().isAfter(today())) {
            throw new BusinessException("Посещение можно отметить с даты занятия.");
        }
        var attendances = new HashSet<>(data.attendances());
        attendances.add(attendance);
        repository.save(new GymData(data.members(), data.coaches(), data.sessions(),
                data.bookings(), attendances, data.payments()));
    }

    public List<SessionStats> attendanceReport(LocalDate from, LocalDate to) throws BusinessException {
        checkPeriod(from, to);
        GymData data = repository.read();
        return data.sessions().findAll().stream()
                .filter(session -> inPeriod(session.startsAt().toLocalDate(), from, to))
                .sorted()
                .map(session -> stats(data, session))
                .toList();
    }

    public RevenueReport revenueReport(LocalDate from, LocalDate to) throws BusinessException {
        checkPeriod(from, to);
        List<Payment> payments = repository.read().payments().stream()
                .filter(payment -> inPeriod(payment.paidOn(), from, to))
                .sorted(Comparator.comparing(Payment::paidOn).thenComparingInt(Payment::memberId))
                .toList();
        long total = payments.stream().mapToLong(Payment::amount).sum();
        return new RevenueReport(payments, total);
    }

    public List<Member> activeMemberships() {
        LocalDate today = today();
        return repository.read().members().findAll().stream()
                .filter(member -> member.membershipOn(today).isPresent())
                .sorted(Comparator.comparing(Member::name, String.CASE_INSENSITIVE_ORDER)
                        .thenComparingInt(Member::id))
                .toList();
    }

    private MembershipSale saveSale(GymData data, Member member, Membership membership,
                                    LocalDate paidOn, PaymentType type, PriceStrategy priceStrategy)
            throws IOException {
        Payment payment = new Payment(member.id(), membership.tier(), paidOn,
                priceStrategy.calculate(membership), type);
        var payments = new ArrayList<>(data.payments());
        payments.add(payment);
        // Период абонемента и оплата записываются одним снимком.
        repository.save(new GymData(data.members().with(member.withMembership(membership)),
                data.coaches(), data.sessions(), data.bookings(), data.attendances(), payments));
        return new MembershipSale(membership, payment);
    }

    private Member findMember(GymData data, int memberId) throws BusinessException {
        return data.members().findById(memberId)
                .orElseThrow(() -> new BusinessException("Клиент с ID " + memberId + " не найден."));
    }

    private TrainingSession findSession(GymData data, int sessionId) throws BusinessException {
        return data.sessions().findById(sessionId)
                .orElseThrow(() -> new BusinessException("Занятие с ID " + sessionId + " не найдено."));
    }

    private void requireMembership(Member member, TrainingSession session) throws BusinessException {
        if (member.membershipOn(session.startsAt().toLocalDate()).isEmpty()) {
            throw new BusinessException("На дату занятия у клиента нет действующего абонемента.");
        }
    }

    private SessionStats stats(GymData data, TrainingSession session) {
        int bookings = (int) data.bookings().stream()
                .filter(booking -> booking.sessionId() == session.id())
                .count();
        int visits = (int) data.attendances().stream()
                .filter(attendance -> attendance.sessionId() == session.id())
                .count();
        return new SessionStats(session, bookings, visits);
    }

    private int nextId(Repository<? extends Identified> records) throws BusinessException {
        int highest = records.findAll().stream().mapToInt(Identified::id).max().orElse(0);
        if (highest == Integer.MAX_VALUE) {
            throw new BusinessException("Свободные идентификаторы закончились.");
        }
        return highest + 1;
    }

    private void checkPeriod(LocalDate from, LocalDate to) throws BusinessException {
        if (to.isBefore(from)) {
            throw new BusinessException("Конец периода должен быть не раньше его начала.");
        }
    }

    private boolean inPeriod(LocalDate date, LocalDate from, LocalDate to) {
        return !date.isBefore(from) && !date.isAfter(to);
    }
}
