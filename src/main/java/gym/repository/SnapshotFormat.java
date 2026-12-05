package gym.repository;

import gym.model.Attendance;
import gym.model.Booking;
import gym.model.Coach;
import gym.model.Member;
import gym.model.Payment;
import gym.model.PaymentType;
import gym.model.Tier;
import gym.model.TrainingSession;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import java.util.zip.CRC32;

import static java.nio.charset.StandardCharsets.UTF_8;

final class SnapshotFormat {
    private static final String HEADER = "GYM-A8\t1";

    private final Map<Integer, Member> members = new LinkedHashMap<>();
    private final Map<Integer, Coach> coaches = new LinkedHashMap<>();
    private final Map<Integer, TrainingSession> sessions = new LinkedHashMap<>();
    private final Set<Booking> bookings = new LinkedHashSet<>();
    private final Set<Attendance> attendances = new LinkedHashSet<>();
    private final List<Payment> payments = new ArrayList<>();

    private SnapshotFormat() {
    }

    static GymData read(String contents) throws IOException {
        List<String> lines = contents.lines().toList();
        if (lines.size() < 2 || !lines.get(0).equals(HEADER)) {
            throw new IOException("Неверный заголовок снимка данных GYM-A8");
        }
        int lastIndex = lines.size() - 1;
        List<String> body = lines.subList(0, lastIndex);
        if (!lines.get(lastIndex).equals(footer(body))) {
            throw new IOException("Снимок данных оборван или изменён, контрольная сумма не совпадает");
        }

        SnapshotFormat snapshot = new SnapshotFormat();
        for (int index = 1; index < lastIndex; index++) {
            try {
                snapshot.readRow(lines.get(index));
            } catch (IllegalArgumentException | DateTimeException | CharacterCodingException exception) {
                throw new IOException("Ошибка в строке " + (index + 1) + " файла данных: "
                        + exception.getMessage(), exception);
            }
        }
        try {
            snapshot.validateReferences();
        } catch (IllegalArgumentException exception) {
            throw new IOException("Несогласованные данные: " + exception.getMessage(), exception);
        }
        return new GymData(new MapRepository<>(snapshot.members), new MapRepository<>(snapshot.coaches),
                new MapRepository<>(snapshot.sessions), snapshot.bookings,
                snapshot.attendances, snapshot.payments);
    }

    static String write(GymData data) {
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        for (Member member : data.members().findAll()) {
            lines.add(row("MEMBER", member.id(), encode(member.name())));
            for (var membership : member.memberships()) {
                lines.add(row("MEMBERSHIP", member.id(), membership.tier(), membership.start()));
            }
        }
        for (Coach coach : data.coaches().findAll()) {
            lines.add(row("COACH", coach.id(), encode(coach.name())));
        }
        for (TrainingSession session : data.sessions().findAll()) {
            lines.add(row("SESSION", session.id(), encode(session.title()), session.coachId(),
                    session.startsAt(), session.capacity()));
        }
        for (Booking booking : data.bookings()) {
            lines.add(row("BOOKING", booking.memberId(), booking.sessionId()));
        }
        for (Attendance attendance : data.attendances()) {
            lines.add(row("ATTENDANCE", attendance.memberId(), attendance.sessionId()));
        }
        for (Payment payment : data.payments()) {
            lines.add(row("PAYMENT", payment.memberId(), payment.tier(), payment.paidOn(),
                    payment.amount(), payment.type()));
        }
        lines.add(footer(lines));
        return String.join("\n", lines) + "\n";
    }

    private void readRow(String line) throws CharacterCodingException {
        String[] fields = line.split("\t", -1);
        switch (fields[0]) {
            case "MEMBER" -> {
                requireFields(fields, 3);
                Member member = new Member(Integer.parseInt(fields[1]), decode(fields[2]), List.of());
                requireNew(members.putIfAbsent(member.id(), member) == null, "номер клиента");
            }
            case "MEMBERSHIP" -> {
                requireFields(fields, 4);
                int memberId = Integer.parseInt(fields[1]);
                Member member = members.get(memberId);
                if (member == null) {
                    throw new IllegalArgumentException("абонемент ссылается на отсутствующего клиента " + memberId);
                }
                Tier tier = Tier.valueOf(fields[2]);
                members.put(memberId, member.withMembership(tier.create(LocalDate.parse(fields[3]))));
            }
            case "COACH" -> {
                requireFields(fields, 3);
                Coach coach = new Coach(Integer.parseInt(fields[1]), decode(fields[2]));
                requireNew(coaches.putIfAbsent(coach.id(), coach) == null, "номер тренера");
            }
            case "SESSION" -> {
                requireFields(fields, 6);
                TrainingSession session = new TrainingSession(Integer.parseInt(fields[1]), decode(fields[2]),
                        Integer.parseInt(fields[3]), LocalDateTime.parse(fields[4]), Integer.parseInt(fields[5]));
                requireNew(sessions.putIfAbsent(session.id(), session) == null, "номер занятия");
            }
            case "BOOKING" -> {
                requireFields(fields, 3);
                Booking booking = new Booking(Integer.parseInt(fields[1]), Integer.parseInt(fields[2]));
                requireNew(bookings.add(booking), "запись на занятие");
            }
            case "ATTENDANCE" -> {
                requireFields(fields, 3);
                Attendance attendance = new Attendance(Integer.parseInt(fields[1]), Integer.parseInt(fields[2]));
                requireNew(attendances.add(attendance), "отметка о посещении");
            }
            case "PAYMENT" -> {
                requireFields(fields, 6);
                payments.add(new Payment(Integer.parseInt(fields[1]), Tier.valueOf(fields[2]),
                        LocalDate.parse(fields[3]), Long.parseLong(fields[4]), PaymentType.valueOf(fields[5])));
            }
            default -> throw new IllegalArgumentException("неизвестный тип записи «" + fields[0] + "»");
        }
    }

    private void validateReferences() {
        for (TrainingSession session : sessions.values()) {
            if (!coaches.containsKey(session.coachId())) {
                throw new IllegalArgumentException("у занятия " + session.id() + " отсутствует тренер");
            }
        }
        Map<Integer, Integer> bookingsBySession = new LinkedHashMap<>();
        for (Booking booking : bookings) {
            Member member = members.get(booking.memberId());
            TrainingSession session = sessions.get(booking.sessionId());
            if (member == null || session == null) {
                throw new IllegalArgumentException("запись ссылается на отсутствующего клиента или занятие");
            }
            if (member.membershipOn(session.startsAt().toLocalDate()).isEmpty()) {
                throw new IllegalArgumentException("нет действовавшего абонемента для записи клиента " + member.id());
            }
            if (bookingsBySession.merge(session.id(), 1, Integer::sum) > session.capacity()) {
                throw new IllegalArgumentException("превышена вместимость занятия " + session.id());
            }
        }
        for (Attendance attendance : attendances) {
            if (!bookings.contains(attendance.booking())) {
                throw new IllegalArgumentException("для отметки о посещении отсутствует запись");
            }
        }
        for (Payment payment : payments) {
            if (!members.containsKey(payment.memberId())) {
                throw new IllegalArgumentException("оплата ссылается на отсутствующего клиента " + payment.memberId());
            }
        }
    }

    private static String footer(List<String> body) {
        CRC32 checksum = new CRC32();
        checksum.update(String.join("\n", body).getBytes(UTF_8));
        return row("END", body.size() - 1, checksum.getValue());
    }

    private static String row(String kind, Object... fields) {
        StringJoiner line = new StringJoiner("\t");
        line.add(kind);
        for (Object field : fields) {
            line.add(field.toString());
        }
        return line.toString();
    }

    private static void requireFields(String[] fields, int expected) {
        if (fields.length != expected) {
            throw new IllegalArgumentException("неверное число полей для «" + fields[0] + "»");
        }
    }

    private static void requireNew(boolean isNew, String field) {
        if (!isNew) {
            throw new IllegalArgumentException("повторяется " + field);
        }
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().encodeToString(value.getBytes(UTF_8));
    }

    private static String decode(String value) throws CharacterCodingException {
        byte[] bytes = Base64.getUrlDecoder().decode(value);
        return UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
    }
}
