package gym.app;

import gym.exception.BusinessException;
import gym.exception.InputException;
import gym.model.Membership;
import gym.model.Payment;
import gym.model.PaymentType;
import gym.model.Tier;
import gym.service.GymService;
import gym.service.MembershipSale;
import gym.service.SessionStats;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;

public final class ConsoleMenu {
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);
    private static final String MENU = """

            1  Регистрация клиента
            2  Оформление абонемента
            3  Продление абонемента
            4  Карточка клиента
            5  Добавление тренера
            6  Создание занятия
            7  Доступные занятия
            8  Запись на занятие
            9  Отметка посещения
            10 Отчёт о посещаемости
            11 Отчёт о выручке
            12 Действующие абонементы
            0  Выход""";

    private final GymService service;
    private final BufferedReader input;
    private final PrintWriter output;

    public ConsoleMenu(GymService service, BufferedReader input, PrintWriter output) {
        this.service = service;
        this.input = input;
        this.output = output;
    }

    public void run(Path dataPath) throws IOException {
        output.println("Фитнес-клуб A8 | Сегодня " + service.today());
        output.println("Файл данных: " + dataPath);
        while (true) {
            output.println(MENU);
            try {
                String command = read("Выберите пункт: ");
                if ("0".equals(command)) {
                    output.println("До свидания!");
                    return;
                }
                execute(command);
            } catch (EOFException exception) {
                output.println();
                output.println("Ввод завершён.");
                return;
            } catch (InputException | BusinessException | IllegalArgumentException exception) {
                output.println("Ошибка: " + exception.getMessage());
            }
        }
    }

    private void execute(String command) throws InputException, BusinessException, IOException {
        switch (command) {
            case "1" -> registerMember();
            case "2" -> purchase();
            case "3" -> renew();
            case "4" -> showMember();
            case "5" -> addCoach();
            case "6" -> addSession();
            case "7" -> showSessions(service.sessionList());
            case "8" -> book();
            case "9" -> attend();
            case "10" -> attendanceReport();
            case "11" -> revenueReport();
            case "12" -> showActiveMemberships();
            default -> throw new InputException("Выберите пункт от 0 до 12.");
        }
    }

    private void registerMember() throws InputException, BusinessException, IOException {
        String name = read("Имя клиента: ");
        try {
            var member = service.registerMember(name);
            output.println("Клиент зарегистрирован. ID: " + member.id());
        } catch (IOException exception) {
            showSaveError(exception);
        }
    }

    private void purchase() throws InputException, BusinessException, IOException {
        int memberId = readPositiveInt("ID клиента: ");
        output.println("1 — Basic, 2 — Premium, 3 — VIP");
        Tier tier = switch (read("Тариф: ")) {
            case "1" -> Tier.BASIC;
            case "2" -> Tier.PREMIUM;
            case "3" -> Tier.VIP;
            default -> throw new InputException("Выберите тариф 1, 2 или 3.");
        };
        try {
            showSale("Абонемент оформлен.", service.purchase(memberId, tier));
        } catch (IOException exception) {
            showSaveError(exception);
        }
    }

    private void renew() throws InputException, BusinessException, IOException {
        int memberId = readPositiveInt("ID клиента: ");
        try {
            showSale("Абонемент продлён.", service.renew(memberId));
        } catch (IOException exception) {
            showSaveError(exception);
        }
    }

    private void showSale(String message, MembershipSale sale) {
        output.println(message + " " + describe(sale.membership()));
        output.println("Оплата: " + sale.payment().amount() + " ₸");
    }

    private void showMember() throws InputException, BusinessException, IOException {
        var member = service.member(readPositiveInt("ID клиента: "));
        output.println("Клиент #" + member.id() + ": " + member.name());
        if (member.memberships().isEmpty()) {
            output.println("Абонементов пока нет.");
            return;
        }
        LocalDate today = service.today();
        for (Membership membership : member.memberships()) {
            String status;
            if (membership.isValidOn(today)) {
                status = "действует";
            } else if (membership.start().isAfter(today)) {
                status = "будущий";
            } else {
                status = "истёк";
            }
            output.println("  " + describe(membership) + " (" + status + ")");
        }
    }

    private void addCoach() throws InputException, BusinessException, IOException {
        String name = read("Имя тренера: ");
        try {
            var coach = service.addCoach(name);
            output.println("Тренер добавлен. ID: " + coach.id());
        } catch (IOException exception) {
            showSaveError(exception);
        }
    }

    private void addSession() throws InputException, BusinessException, IOException {
        String title = read("Название занятия: ");
        int coachId = readPositiveInt("ID тренера: ");
        LocalDate date = readDate("Дата занятия (ГГГГ-ММ-ДД): ");
        LocalTime time = readTime("Время (ЧЧ:ММ): ");
        int capacity = readPositiveInt("Вместимость: ");
        try {
            var session = service.addSession(title, coachId, LocalDateTime.of(date, time), capacity);
            output.println("Занятие создано. ID: " + session.id());
        } catch (IOException exception) {
            showSaveError(exception);
        }
    }

    private void showSessions(List<SessionStats> sessions) {
        if (sessions.isEmpty()) {
            output.println("В этом списке занятий нет.");
            return;
        }
        for (SessionStats stats : sessions) {
            var session = stats.session();
            output.printf("#%d %s | %s %s | тренер #%d | мест свободно: %d из %d | записей: %d | посещений: %d%n",
                    session.id(), session.title(), session.startsAt().toLocalDate(),
                    session.startsAt().toLocalTime().format(TIME_FORMAT), session.coachId(),
                    stats.freePlaces(), session.capacity(), stats.bookings(), stats.visits());
        }
    }

    private void book() throws InputException, BusinessException, IOException {
        int memberId = readPositiveInt("ID клиента: ");
        int sessionId = readPositiveInt("ID занятия: ");
        try {
            service.book(memberId, sessionId);
            output.println("Клиент записан на занятие.");
        } catch (IOException exception) {
            showSaveError(exception);
        }
    }

    private void attend() throws InputException, BusinessException, IOException {
        int memberId = readPositiveInt("ID клиента: ");
        int sessionId = readPositiveInt("ID занятия: ");
        try {
            service.attend(memberId, sessionId);
            output.println("Посещение отмечено.");
        } catch (IOException exception) {
            showSaveError(exception);
        }
    }

    private void attendanceReport() throws InputException, BusinessException, IOException {
        LocalDate from = readDate("Начало периода (ГГГГ-ММ-ДД): ");
        LocalDate to = readDate("Конец периода (ГГГГ-ММ-ДД): ");
        var sessions = service.attendanceReport(from, to);
        output.println("Посещаемость с " + from + " по " + to + ":");
        showSessions(sessions);
        int bookings = sessions.stream().mapToInt(SessionStats::bookings).sum();
        int visits = sessions.stream().mapToInt(SessionStats::visits).sum();
        output.printf("Итого: записей %d, посещений %d%n", bookings, visits);
    }

    private void revenueReport() throws InputException, BusinessException, IOException {
        LocalDate from = readDate("Начало периода (ГГГГ-ММ-ДД): ");
        LocalDate to = readDate("Конец периода (ГГГГ-ММ-ДД): ");
        var report = service.revenueReport(from, to);
        output.println("Оплаты с " + from + " по " + to + ":");
        for (Payment payment : report.payments()) {
            String type = payment.type() == PaymentType.PURCHASE ? "оформление" : "продление";
            output.printf("%s | клиент #%d | %s | %s | %d ₸%n", payment.paidOn(), payment.memberId(),
                    payment.tier().displayName(), type, payment.amount());
        }
        output.printf("Итого: %d ₸ (%d оплат)%n", report.total(), report.payments().size());
    }

    private void showActiveMemberships() {
        LocalDate today = service.today();
        var members = service.activeMemberships();
        if (members.isEmpty()) {
            output.println("Действующих абонементов нет.");
        }
        for (var member : members) {
            member.membershipOn(today).ifPresent(membership -> output.printf("#%d %s | %s%n",
                    member.id(), member.name(), describe(membership)));
        }
    }

    private String describe(Membership membership) {
        return membership.tier().displayName() + " | " + membership.start() + " — " + membership.end();
    }

    private String read(String prompt) throws IOException {
        output.print(prompt);
        output.flush();
        String text = input.readLine();
        if (text == null) {
            throw new EOFException();
        }
        return text.strip();
    }

    private int readPositiveInt(String prompt) throws IOException, InputException {
        String text = read(prompt);
        try {
            int number = Integer.parseInt(text);
            if (number > 0) {
                return number;
            }
        } catch (NumberFormatException exception) {
            throw new InputException("Введите целое число больше нуля.");
        }
        throw new InputException("Введите целое число больше нуля.");
    }

    private LocalDate readDate(String prompt) throws IOException, InputException {
        String text = read(prompt);
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException exception) {
            throw new InputException("Введите существующую дату в формате ГГГГ-ММ-ДД.");
        }
    }

    private LocalTime readTime(String prompt) throws IOException, InputException {
        String text = read(prompt);
        try {
            return LocalTime.parse(text, TIME_FORMAT);
        } catch (DateTimeParseException exception) {
            throw new InputException("Введите время в формате ЧЧ:ММ.");
        }
    }

    private void showSaveError(IOException exception) {
        output.println("Изменения не сохранены: " + exception.getMessage());
    }
}
