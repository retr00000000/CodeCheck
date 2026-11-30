import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.SwingUtilities;

/** Точка входа. Без аргументов открывает окно, с аргументами запускает проверку в консоли. */
public final class Main {
    private static final String USAGE =
        "java -jar codecheck.jar <файл.java> <каталог базы> [--k N] [--phrases]";

    public static void main(String[] args) {
        if (args.length == 0) {
            if (GraphicsEnvironment.isHeadless()) {
                System.err.println("Для окна нужен графический рабочий стол. " + USAGE);
                System.exit(1);
            }
            SwingUtilities.invokeLater(CodeWindow::open);
            return;
        }
        var out = new PrintStream(System.out, true, StandardCharsets.UTF_8);
        var err = new PrintStream(System.err, true, StandardCharsets.UTF_8);
        if (args.length == 1 && args[0].equals("--help")) {
            out.println(USAGE);
            out.println("--k N — длина фразы в токенах (по умолчанию 6).");
            out.println("--phrases — показать все совпавшие фразы и их позиции.");
            return;
        }
        try {
            run(args, out);
        } catch (IOException | UncheckedIOException | IllegalArgumentException ex) {
            err.println("Ошибка: " + ex.getMessage());
            System.exit(1);
        }
    }

    static void run(String[] args, PrintStream out) throws IOException {
        if (args.length < 2) throw new IllegalArgumentException(USAGE);
        int width = 6;
        boolean details = false;
        for (int i = 2; i < args.length; i++) {
            switch (args[i]) {
                case "--phrases" -> details = true;
                case "--k" -> {
                    if (++i == args.length) throw new IllegalArgumentException(USAGE);
                    try {
                        width = Integer.parseInt(args[i]);
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("N должно быть целым положительным числом.");
                    }
                    if (width < 1) throw new IllegalArgumentException("N должно быть больше нуля.");
                }
                default -> throw new IllegalArgumentException("Неизвестный параметр " + args[i]);
            }
        }
        Path input = Path.of(args[0]);
        Path base = Path.of(args[1]);
        print(CodeCheck.analyze(input, base, width, details), details, out);
    }

    private static void print(Comparison data, boolean details, PrintStream out) {
        int size = data.query.words.size();
        out.printf("Токенов во входе: %d | длина фразы: %d%n", size, data.width);
        if (size < data.width)
            out.println("Во входе нет целого окна. Покрытие принято равным 0 %.");
        out.println("Покрытие входа | токены | файл базы");
        for (var score : data.ranked()) {
            double percent = size == 0 ? 0 : 100.0 * score.covered() / size;
            out.printf(Locale.ROOT, "%6.2f %% | %d/%d | %s%n",
                percent, score.covered(), size, score.file());
        }
        if (!details) return;
        out.println("\nСовпавшие фразы (в порядке появления во входе)");
        int count = 0;
        for (var entry : data.phrases.entrySet()) {
            var phrase = entry.getValue();
            if (phrase.occurrences == 0) continue;
            count++;
            out.println(String.join(" ", entry.getKey()).replace("\n", "\\n")
                .replace("\t", "\\t"));
            List<String> places = new ArrayList<>();
            for (int start : phrase.starts) places.add(data.query.position(start));
            out.println("  Вход: " + String.join("; ", places));
            out.println("  Вхождений в базе: " + phrase.occurrences);
            phrase.locations.forEach((file, positions) ->
                out.println("  " + file + " — " + String.join("; ", positions)));
        }
        out.println("Различных совпавших фраз: " + count);
    }
}
