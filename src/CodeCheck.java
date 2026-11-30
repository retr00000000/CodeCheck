import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Читает проверяемый файл и организует сравнение со всеми эталонами из каталога. */
public final class CodeCheck {
    // Точка входа для команд и ярлыков, которые запускали класс CodeCheck.
    public static void main(String[] args) {
        Main.main(args);
    }

    static Comparison analyze(Path input, Path base, int width, boolean details) throws IOException {
        if (!Files.isRegularFile(input) || !isJava(input))
            throw new IOException("Ожидался обычный файл .java: " + input);
        if (!Files.isDirectory(base)) throw new IOException("Каталог базы не найден: " + base);

        Comparison result = new Comparison(read(input), width);
        List<Path> candidates;
        try (var paths = Files.walk(base)) {
            candidates = paths.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                .filter(CodeCheck::isJava).sorted().toList();
        }
        for (Path path : candidates) {
            if (!Files.isSameFile(path, input)) {
                result.compare(base.relativize(path).toString().replace(java.io.File.separatorChar, '/'),
                    read(path), details);
            }
        }
        if (result.scores.isEmpty()) throw new IOException("В базе нет других файлов .java.");
        return result;
    }

    private static boolean isJava(Path path) {
        return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".java");
    }

    private static JavaText read(Path path) throws IOException {
        try {
            return JavaText.read(path);
        } catch (java.nio.charset.CharacterCodingException ex) {
            throw new IOException(path + " — требуется кодировка UTF-8", ex);
        }
    }
}
