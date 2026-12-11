import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Операции просмотра каталогов и безопасного копирования файла. */
public final class FileManager {
    /** Запрет создания экземпляра служебного класса. */
    private FileManager() { }

    /** Проверяет существование каталога и возвращает нормализованный путь.
     * @param path проверяемый путь
     * @return абсолютный нормализованный путь каталога
     * @throws IOException если каталог не существует или недоступен
     */
    public static Path requireDirectory(Path path) throws IOException {
        Path absolute = path.toAbsolutePath().normalize();
        if (!Files.isDirectory(absolute)) throw new IOException("Каталог не существует или недоступен: " + absolute);
        return absolute;
    }

    /** Возвращает изменяемый список элементов каталога, отсортированный по имени.
     * @param directory каталог для чтения
     * @return список элементов в порядке без учёта регистра
     * @throws IOException если каталог недоступен или возникает ошибка чтения
     */
    public static List<Path> listFiles(Path directory) throws IOException {
        try (Stream<Path> entries = Files.list(requireDirectory(directory))) {
            return entries.sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .collect(Collectors.toCollection(ArrayList::new));
        } catch (UncheckedIOException ex) {
            throw ex.getCause();
        }
    }

    /** Возвращает размер обычного файла в байтах.
     * @param file путь к файлу
     * @return размер файла в байтах
     * @throws IOException если файл недоступен или размер не удалось получить
     */
    public static long fileSize(Path file) throws IOException {
        if (!Files.isRegularFile(file)) throw new IOException("Это не обычный файл: " + file);
        return Files.size(file);
    }

    /** Копирует обычный файл в существующий каталог без перезаписи.
     * @param source исходный файл
     * @param destinationDirectory существующий каталог назначения
     * @return путь к созданной копии
     * @throws IOException если файл или каталог недоступен либо копия уже существует
     */
    public static Path copyFile(Path source, Path destinationDirectory) throws IOException {
        Path src = source.toAbsolutePath().normalize();
        if (!Files.isRegularFile(src)) throw new IOException("Исходный файл не существует или не является обычным файлом: " + src);
        Path destination = requireDirectory(destinationDirectory).resolve(src.getFileName());
        return Files.copy(src, destination);
    }
}
