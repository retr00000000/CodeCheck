import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class Checks {
    static int passed;
    static Path root;
    static Path query;
    static Path base;

    public static void main(String[] args) throws Exception {
        root = Files.createTempDirectory("проверка codecheck ");
        try {
            query = root.resolve("Мой код.java");
            base = Files.createDirectory(root.resolve("база примеров"));
            Path sample = base.resolve("A.java");
            Files.writeString(query, "a b c d e f g h i j");
            Files.writeString(sample, "z a b c d y h i j");
            check("непересекающиеся участки", 0, List.of("--k", "3"), "70.00 % | 7/10");
            Files.writeString(query, "a a a a");
            Files.writeString(sample, "a a a");
            Path second = Files.writeString(base.resolve("B.java"), "a a");
            check("повторы и частота по двум файлам", 0, List.of("--k", "2", "--phrases"),
                "100.00 % | 4/4 | A.java", "Вхождений в базе: 3",
                "A.java — стр. 1, токен 1; стр. 1, токен 2", "B.java — стр. 1, токен 1",
                "Различных совпавших фраз: 1");
            Files.delete(second);
            Files.writeString(query, "\uFEFFclass Я {\r\n int сумма; // заметка\r\n}");
            Files.writeString(sample, "class  Я { /* подпись */ int\nсумма ; }");
            check("BOM, CRLF, кириллица и комментарии", 0, List.of(), "100.00 % | 7/7");
            Files.writeString(query, "a\n/* 1\n2 */ b c");
            Files.writeString(sample, "b c");
            check("координаты после комментария", 0, List.of("--k", "2", "--phrases"),
                "Вход: стр. 3, токен 2", "66.67 % | 2/3");
            Files.writeString(query, "\"https://site/*x*/\"");
            Files.writeString(sample, "\"https://site/*y*/\"");
            check("значимость содержимого строки", 0, List.of("--k", "1"), "0.00 % | 0/1");
            String block = "\"\"\"\n//текст, /*строка*/\n\"\"\"";
            Files.writeString(query, block + " x");
            Files.writeString(sample, block + " x");
            check("многострочный литерал", 0, List.of("--k", "2"), "100.00 % | 2/2");
            Files.writeString(query, "i += 1; '\\'' \"a\\\"b\" 1e-2 0x1.fp2");
            Files.writeString(sample, "i + = 1; '\\'' \"a\\\"b\" 1e-2 0x1.fp2");
            check("операторы, числа, экранирование", 0, List.of("--k", "1"), "87.50 % | 7/8");
            Files.writeString(query, "a b");
            Files.writeString(sample, "a b");
            check("вход короче окна", 0, List.of(), "0.00 % | 0/2", "нет целого окна");
            Files.writeString(query, "// пусто");
            check("вход без токенов", 0, List.of(), "0.00 % | 0/0", "нет целого окна");
            Files.writeString(query, "int a;");
            Files.writeString(sample, "");
            check("пустой файл базы", 0, List.of("--k", "1"), "0.00 % | 0/3");
            Files.writeString(sample, "int b;");
            check("переименование", 0, List.of("--k", "2"), "0.00 % | 0/3");
            check("нулевая длина", 1, List.of("--k", "0"), "больше нуля");
            check("нечисловая длина", 1, List.of("--k", "два"), "целым");
            check("неизвестный ключ", 1, List.of("--all"), "Неизвестный");
            check("очень большое окно", 0, List.of("--k", "2147483647"), "0.00 % | 0/3");
            Files.write(sample, new byte[]{(byte) 0xff});
            check("ошибка декодирования", 1, List.of(), "A.java", "UTF-8");
            Files.writeString(sample, "a /*");
            check("незакрытый комментарий", 1, List.of(), "строка 1");
            Files.delete(sample);
            check("пустой каталог", 1, List.of(), "нет других файлов");
            query = Files.writeString(base.resolve("Self.java"), "int a;");
            check("исключение самого файла", 1, List.of(), "нет других файлов");
            Files.createDirectory(base.resolve("nested"));
            Files.writeString(base.resolve("nested/Self.java"), "int a;");
            check("независимая копия во вложенной папке", 0, List.of("--k", "3"),
                "100.00 % | 3/3 | nested/Self.java");
            Files.delete(query);
            check("отсутствующий вход", 1, List.of(), "Ожидался обычный файл");
            System.out.println("Пройдено проверок: " + passed);
        } finally {
            try (var paths = Files.walk(root)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList())
                    Files.delete(path);
            }
        }
    }

    static void check(String label, int expected, List<String> flags, String... fragments)
            throws IOException, InterruptedException {
        var command = new ArrayList<String>();
        command.add(ProcessHandle.current().info().command().orElse("java"));
        command.addAll(List.of("-jar", "codecheck.jar", query.toString(), base.toString()));
        command.addAll(flags);
        Process child = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(child.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (child.waitFor() != expected) throw new AssertionError(label + "\n" + output);
        for (String fragment : fragments) {
            if (!output.contains(fragment)) throw new AssertionError(label + "\n" + output);
        }
        System.out.println("OK  " + ++passed + "  " + label);
    }
}
