import java.io.File;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import javafx.application.Application;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Окно файлового менеджера с просмотром и копированием. */
public final class FileManagerApplication extends Application {
    /** Журнал событий окна. */
    private static final Logger LOG = LogManager.getLogger(FileManagerApplication.class);
    /** Редактируемый путь к папке. */
    private final TextField pathField = new TextField();
    /** Состояние последней операции. */
    private final Label status = new Label("Готово");
    /** Отображаемые элементы папки. */
    private final ListView<Path> entries = new ListView<>();
    /** Команда копирования выбранного файла. */
    private final Button copyButton = new Button("Копировать файл");
    /** Последняя успешно открытая папка. */
    private Path currentDirectory;
    /** Номер запроса, защищающий от устаревшего результата. */
    private int refreshVersion;
    /** Главное окно. */
    private Stage stage;

    /** Создаёт окно и элементы управления. */
    @Override public void start(Stage primaryStage) {
        stage = primaryStage;
        Button open = button("Открыть", this::openEnteredPath);
        HBox pathRow = new HBox(8, new Label("Текущая папка:"), pathField, open);
        HBox.setHgrow(pathField, Priority.ALWAYS);
        pathField.setOnAction(event -> openEnteredPath());
        entries.setCellFactory(view -> fileCell());
        entries.setOnMouseClicked(event -> {
            Path selected = entries.getSelectionModel().getSelectedItem();
            if (event.getClickCount() == 2 && selected != null && Files.isDirectory(selected)) showDirectory(selected);
        });
        VBox.setVgrow(entries, Priority.ALWAYS);
        HBox controls = new HBox(8, button("Выбрать папку", this::chooseDirectory),
                button("На уровень выше", this::openParent), button("Обновить", this::refresh), copyButton);
        copyButton.setOnAction(event -> copySelectedFile());
        VBox root = new VBox(10, pathRow, entries, controls, status);
        root.setPadding(new Insets(12));
        stage.setTitle("Файловый менеджер");
        stage.setScene(new Scene(root, 920, 600));
        stage.setMinWidth(700);
        stage.setMinHeight(450);
        stage.show();
        LOG.info("Приложение запущено");
        showDirectory(Path.of(System.getProperty("user.dir")));
    }

    /** Создаёт кнопку и регистрирует выполняемое действие.
     * @param text подпись кнопки
     * @param action выполняемая команда
     * @return настроенная кнопка */
    private static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setOnAction(event -> action.run());
        return button;
    }

    /** Формирует ячейку с именем, типом и размером элемента каталога.
     * @return ячейка списка */
    private static ListCell<Path> fileCell() {
        return new ListCell<>() {
            /** Обновляет подпись при изменении отображаемого элемента. */
            @Override protected void updateItem(Path path, boolean empty) {
                super.updateItem(path, empty);
                if (empty || path == null) { setText(null); return; }
                String details = "другой объект";
                try {
                    if (Files.isDirectory(path)) details = "папка";
                    else if (Files.isRegularFile(path)) details = "файл, " + FileManager.fileSize(path) + " байт";
                } catch (IOException | SecurityException ex) { details = "нет доступа"; }
                setText(path.getFileName() + "    [" + details + "]");
            }
        };
    }

    /** Открывает путь, введённый в поле, с учётом текущего каталога. */
    private void openEnteredPath() {
        try {
            String value = pathField.getText().trim();
            if (value.isEmpty()) throw new IOException("Укажите путь к папке.");
            Path requested = Path.of(value);
            if (!requested.isAbsolute() && currentDirectory != null) requested = currentDirectory.resolve(requested);
            showDirectory(requested);
        } catch (InvalidPathException | IOException ex) { showError("Не удалось открыть папку", ex); }
    }

    /** Открывает диалог выбора каталога. */
    private void chooseDirectory() {
        DirectoryChooser chooser = chooser("Выберите папку");
        File selected = chooser.showDialog(stage);
        if (selected != null) showDirectory(selected.toPath());
    }

    /** Создаёт диалог выбора с начальным каталогом, если он доступен.
     * @param title заголовок диалога
     * @return настроенный диалог */
    private DirectoryChooser chooser(String title) {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle(title);
        if (currentDirectory != null && Files.isDirectory(currentDirectory)) chooser.setInitialDirectory(currentDirectory.toFile());
        return chooser;
    }

    /** Переходит в родительский каталог, если он существует. */
    private void openParent() {
        Path parent = currentDirectory == null ? null : currentDirectory.getParent();
        if (parent != null) showDirectory(parent);
    }

    /** Повторно считывает отображаемый каталог. */
    private void refresh() {
        if (currentDirectory != null) showDirectory(currentDirectory);
    }

    /** Проверяет каталог и читает список его элементов в фоновом потоке.
     * @param requested запрошенный каталог */
    private void showDirectory(Path requested) {
        final Path directory;
        try { directory = FileManager.requireDirectory(requested); }
        catch (IOException | SecurityException ex) { showError("Не удалось открыть папку", ex); return; }
        int version = ++refreshVersion;
        status.setText("Чтение папки...");
        Task<List<Path>> task = new Task<>() {
            /** Считывает элементы каталога без блокировки окна. */
            @Override protected List<Path> call() throws IOException { return FileManager.listFiles(directory); }
        };
        task.setOnSucceeded(event -> {
            if (version != refreshVersion) return;
            currentDirectory = directory;
            pathField.setText(directory.toString());
            entries.getItems().setAll(task.getValue());
            status.setText("Элементов: " + task.getValue().size() + ". Дважды щёлкните по папке.");
            LOG.info("Открыт каталог, элементов: {}", task.getValue().size());
        });
        task.setOnFailed(event -> {
            if (version == refreshVersion) showError("Не удалось прочитать папку", task.getException());
        });
        startTask(task, "directory-reader");
    }

    /** Выбирает файл и запускает копирование в указанную папку. */
    private void copySelectedFile() {
        Path source = entries.getSelectionModel().getSelectedItem();
        if (source == null || !Files.isRegularFile(source)) {
            showError("Для копирования выберите обычный файл", new IOException("Файл не выбран."));
            return;
        }
        File destination = chooser("Выберите папку назначения").showDialog(stage);
        if (destination == null) return;
        copyButton.setDisable(true);
        status.setText("Копирование файла...");
        Task<Path> task = new Task<>() {
            /** Копирует файл без перезаписи существующего результата. */
            @Override protected Path call() throws IOException { return FileManager.copyFile(source, destination.toPath()); }
        };
        task.setOnSucceeded(event -> {
            copyButton.setDisable(false);
            status.setText("Файл скопирован: " + task.getValue());
            LOG.info("Файл успешно скопирован");
        });
        task.setOnFailed(event -> {
            copyButton.setDisable(false);
            showError("Не удалось скопировать файл", task.getException());
        });
        startTask(task, "file-copy");
    }

    /** Запускает фоновое действие в отдельном потоке.
     * @param task выполняемая задача
     * @param name имя потока */
    private static void startTask(Task<?> task, String name) {
        Thread worker = new Thread(task, name);
        worker.setDaemon(true);
        worker.start();
    }

    /** Показывает ошибку и фиксирует причину через Log4j.
     * @param title описание операции
     * @param error исключение, вызвавшее отказ */
    private void showError(String title, Throwable error) {
        String details = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        if (error instanceof FileAlreadyExistsException) details = "Файл с таким именем уже существует: " + details;
        LOG.warn("{}: {}", title, details);
        status.setText(title + ": " + details);
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.initOwner(stage);
        alert.setTitle("Ошибка");
        alert.setHeaderText(title);
        alert.setContentText(details);
        alert.showAndWait();
    }

    /** Фиксирует завершение приложения в журнале. */
    @Override public void stop() { LOG.info("Приложение завершено"); }

    /** Запускает графическое приложение.
     * @param args аргументы командной строки */
    public static void main(String[] args) { launch(args); }
}
