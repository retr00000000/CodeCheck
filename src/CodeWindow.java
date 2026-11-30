import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableModel;

final class CodeWindow {
    private final JFrame frame = new JFrame("CodeCheck — проверка Java-файла");
    private final JButton choose = new JButton("Выбрать файл .java");
    private final JLabel status = new JLabel("Выберите исходный файл для сравнения с базой corpus.");
    private final JFileChooser picker = new JFileChooser();
    private final JTextArea phrases = new JTextArea();
    private final DefaultTableModel rows = new DefaultTableModel(
            new String[]{"Файл базы", "Покрытие", "Совпавшие токены"}, 0) {
        public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(rows);
    private Comparison result;

    static void open() {
        new CodeWindow().show();
    }

    private void show() {
        picker.setFileFilter(new FileNameExtensionFilter("Исходный код Java (*.java)", "java"));
        choose.addActionListener(event -> {
            if (picker.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION)
                check(picker.getSelectedFile().toPath());
        });
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) showPhrases();
        });
        phrases.setEditable(false);
        phrases.setLineWrap(true);
        phrases.setWrapStyleWord(true);
        var bottom = new JScrollPane(phrases);
        bottom.setBorder(BorderFactory.createTitledBorder("Совпавшие фразы выбранного файла базы"));
        var split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(table), bottom);
        split.setResizeWeight(.4);
        var controls = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controls.add(choose);
        var panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        panel.add(controls, BorderLayout.NORTH);
        panel.add(split, BorderLayout.CENTER);
        panel.add(status, BorderLayout.SOUTH);
        frame.setContentPane(panel);
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(800, 540);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    private void check(Path file) {
        choose.setEnabled(false);
        result = null;
        rows.setRowCount(0);
        phrases.setText("");
        status.setText("Проверяется " + file.getFileName());
        new SwingWorker<Comparison, Void>() {
            protected Comparison doInBackground() throws Exception {
                Path location = Path.of(CodeWindow.class.getProtectionDomain().getCodeSource()
                        .getLocation().toURI());
                Path corpus = location.resolveSibling("corpus");
                if (Files.isDirectory(location) && !Files.isDirectory(corpus)) {
                    // При запуске из IDE рабочая папка — корень проекта.
                    corpus = Path.of("corpus").toAbsolutePath();
                }
                return CodeCheck.analyze(file, corpus, 6, true);
            }

            protected void done() {
                choose.setEnabled(true);
                try {
                    result = get();
                    int size = result.query.words.size();
                    for (var score : result.ranked()) {
                        double percent = size == 0 ? 0 : 100.0 * score.covered() / size;
                        rows.addRow(new Object[]{score.file(), String.format(
                                Locale.forLanguageTag("ru"), "%.2f %%", percent),
                                score.covered() + " / " + size});
                    }
                    status.setText(file.getFileName() + "   |   Токенов: " + size
                            + "   |   Длина фразы: 6");
                    table.setRowSelectionInterval(0, 0);
                } catch (ExecutionException error) {
                    status.setText("Ошибка проверки");
                    JOptionPane.showMessageDialog(frame, error.getCause().getMessage(),
                            "CodeCheck", JOptionPane.ERROR_MESSAGE);
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    status.setText("Проверка прервана");
                }
            }
        }.execute();
    }

    private void showPhrases() {
        int row = table.getSelectedRow();
        if (row < 0 || result == null) return;
        String file = rows.getValueAt(row, 0).toString();
        var text = new StringBuilder();
        result.phrases.forEach((tokens, phrase) -> {
            var positions = phrase.locations.get(file);
            if (positions == null) return;
            text.append(String.join(" ", tokens)).append("\nВо входе: ");
            text.append(String.join("; ", phrase.starts.stream().map(result.query::position).toList()));
            text.append("\nВ этом эталоне: ").append(String.join("; ", positions));
            text.append("\nВсего в базе: ").append(phrase.occurrences).append("\n\n");
        });
        phrases.setText(text.isEmpty() ? "Совпавших фраз нет." : text.toString());
        phrases.setCaretPosition(0);
    }
}
