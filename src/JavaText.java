import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Упрощённый текстовый разбор для сравнения учебных программ. */
final class JavaText {
    final List<String> words = new ArrayList<>();
    final List<Integer> lines = new ArrayList<>();

    // Самые длинные операторы проверяются раньше их префиксов.
    private static final Pattern PART = Pattern.compile(
        "(?<skip>\\s++|//[^\\n]*+|/\\*(?s:.*?)\\*/)"
        + "|(?<bad>/\\*|\"\"\")"
        + "|\"(?:\\\\[^\\n]|[^\"\\\\\\n]++)*+\"|'(?:\\\\[^\\n]|[^'\\\\\\n]++)*+'"
        + "|\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*+"
        + "|0[xX](?:[\\da-fA-F_]+(?:\\.[\\da-fA-F_]*)?|\\.[\\da-fA-F_]+)"
        + "(?:[pP][+-]?[\\d_]+[fFdD]?|[lL]?)"
        + "|0[bB][01_]+[lL]?"
        + "|(?:\\d[\\d_]*(?:\\.[\\d_]*)?|\\.\\d[\\d_]*)"
        + "(?:[eE][+-]?[\\d_]+)?[fFdDlL]?"
        + "|>>>=|>>>|>>=|<<=|>>|<<|\\.\\.\\.|::|->|\\+\\+|--|&&|\\|\\|"
        + "|[=!<>+*/%&|^-]=|(?s:.)");

    static JavaText read(Path file) throws IOException {
        String source = Files.readString(file, StandardCharsets.UTF_8)
            .replace("\r\n", "\n").replace('\r', '\n');
        JavaText result = new JavaText();
        int next = source.startsWith("\uFEFF") ? 1 : 0;
        int line = 1;
        Matcher matcher = PART.matcher(source);
        while (next < source.length()) {
            matcher.region(next, source.length());
            matcher.lookingAt(); // Последняя ветвь принимает любой символ.
            int end = matcher.end();
            String part = matcher.group();
            if (part.equals("\"\"\"")) {
                end = endOfBlock(source, end, file, line);
                part = source.substring(next, end);
            } else if (matcher.group("bad") != null
                       || part.equals("\"") || part.equals("'")) {
                throw new IOException(file + ", строка " + line
                    + " — незакрытый комментарий или литерал");
            }
            if (matcher.group("skip") == null) {
                result.words.add(part);
                result.lines.add(line);
            }
            for (int i = next; i < end; i++) {
                if (source.charAt(i) == '\n') line++;
            }
            next = end;
        }
        return result;
    }

    private static int endOfBlock(String source, int i, Path file, int line)
            throws IOException {
        while (i < source.length()) {
            if (source.startsWith("\"\"\"", i)) return i + 3;
            i += source.charAt(i) == '\\' ? 2 : 1;
        }
        throw new IOException(file + ", строка " + line + " — незакрытый текстовый блок");
    }

    String position(int index) {
        return "стр. " + lines.get(index) + ", токен " + (index + 1);
    }
}
