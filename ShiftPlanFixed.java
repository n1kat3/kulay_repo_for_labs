import java.io.FileWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.StringJoiner;

public class ShiftPlanFixed {

    private static final double MAX_SHIFT_HOURS = 10.0;
    private static final double EPSILON = 1e-9;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    public static void main(String[] args) {
        runTests();
        System.out.println("Все самопроверки успешно пройдены.");
    }

    public static String buildPlan(List<Brigade> brigades, int need) {
        Objects.requireNonNull(brigades, "Список бригад не может быть null");
        if (need <= 0) {
            throw new IllegalArgumentException("Требуемое количество бригад должно быть больше нуля: " + need);
        }

        List<Brigade> eligible = new ArrayList<>();
        for (Brigade brigade : brigades) {
            Objects.requireNonNull(brigade, "Элемент списка бригад не может быть null");
            if (brigade.hoursPerShift <= MAX_SHIFT_HOURS + EPSILON && brigade.admitted) {
                eligible.add(brigade);
            }
        }

        if (eligible.size() < need) {
            throw new IllegalArgumentException(
                "Недостаточно допущенных бригад: требуется " + need + ", доступно " + eligible.size()
            );
        }

        StringBuilder result = new StringBuilder();
        for (int i = 0; i < need; i++) {
            result.append(eligible.get(i).lastName).append("; ");
        }
        return result.toString();
    }

    public static String make(List<Brigade> brigades, int need, String fileName, List<String> log) {
        Objects.requireNonNull(fileName, "Имя файла не может быть null");
        Objects.requireNonNull(log, "Журнал не может быть null");

        String result = buildPlan(brigades, need);

        try (FileWriter writer = new FileWriter(fileName, StandardCharsets.UTF_8)) {
            writer.write(result);
        } catch (IOException e) {
            throw new UncheckedIOException("Ошибка при записи наряда в файл: " + fileName, e);
        }

        log.add(LocalDate.now().format(DATE_FORMATTER) + " наряд сформирован");
        return result;
    }

    private static void check(String name, boolean condition) {
        if (condition) {
            System.out.println("[OK] " + name);
        } else {
            System.out.println("[FAIL] " + name);
            throw new AssertionError("Проверка провалена: " + name);
        }
    }

    private static void runTests() {
        // 1. Характеризующий тест на исходных данных (без падения ConcurrentModificationException)
        List<Brigade> brigades = new ArrayList<>();
        brigades.add(new Brigade("Иванов", 11.0, true));
        brigades.add(new Brigade("Петров", 0.0, true));
        brigades.add(new Brigade("Сидоров", 4.5, false));
        brigades.add(new Brigade("Козлов", 8.0, true));

        List<String> log = new ArrayList<>();
        String testFile = "наряд_тест.txt";
        String plan = make(brigades, 2, testFile, log);

        check("Корректное формирование наряда из 2 бригад", "Петров; Козлов; ".equals(plan));
        check("Исходный список бригад не был мутирован", brigades.size() == 4);
        check("Запись добавлена в журнал", log.size() == 1 && log.get(0).endsWith("наряд сформирован"));

        // 2. Проверка сохранения данных в файл (поток закрыт и буфер сброшен)
        try {
            String fileContent = Files.readString(Path.of(testFile), StandardCharsets.UTF_8);
            check("Файл наряда содержит корректный текст", "Петров; Козлов; ".equals(fileContent));
            Files.deleteIfExists(Path.of(testFile));
        } catch (IOException e) {
            throw new AssertionError("Не удалось прочитать тестовый файл", e);
        }

        // 3. Проверка исключения при нехватке бригад
        boolean notEnoughThrown = false;
        try {
            buildPlan(brigades, 3);
        } catch (IllegalArgumentException e) {
            notEnoughThrown = true;
        }
        check("Выброшено IllegalArgumentException при нехватке бригад", notEnoughThrown);

        // 4. Проверка исключения при некорректных аргументах (null и need <= 0)
        boolean invalidArgsThrown = false;
        try {
            buildPlan(null, 1);
        } catch (NullPointerException e) {
            invalidArgsThrown = true;
        }
        check("Выброшено NullPointerException при brigades == null", invalidArgsThrown);

        // 5. Проверка проброса ошибки ввода-вывода при некорректном пути к файлу
        boolean ioThrown = false;
        try {
            make(brigades, 1, "", new ArrayList<>());
        } catch (UncheckedIOException e) {
            ioThrown = true;
        }
        check("Ошибка записи в файл не проглатывается", ioThrown);
    }
}

class Brigade {
    final String lastName;
    final double hoursPerShift;
    final boolean admitted;

    Brigade(String lastName, double hoursPerShift, boolean admitted) {
        this.lastName = lastName;
        this.hoursPerShift = hoursPerShift;
        this.admitted = admitted;
    }
}
