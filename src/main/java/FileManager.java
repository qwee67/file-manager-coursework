import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Операции просмотра каталогов и безопасного копирования файла. */
public final class FileManager {
    /** Запрет создания экземпляра служебного класса. */
    private FileManager() { }

    /** Проверяет существование каталога и возвращает нормализованный путь. */
    public static Path requireDirectory(Path path) throws IOException {
        Path absolute = path.toAbsolutePath().normalize();
        if (!Files.isDirectory(absolute)) throw new IOException("Каталог не существует или недоступен: " + absolute);
        return absolute;
    }

    /** Возвращает отсортированные элементы заданного каталога. */
    public static List<Path> listFiles(Path directory) throws IOException {
        List<Path> entries = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(requireDirectory(directory))) {
            for (Path entry : stream) entries.add(entry);
        }
        entries.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
        return entries;
    }

    /** Возвращает размер обычного файла в байтах. */
    public static long fileSize(Path file) throws IOException {
        if (!Files.isRegularFile(file)) throw new IOException("Это не обычный файл: " + file);
        return Files.size(file);
    }

    /** Копирует обычный файл в существующий каталог без перезаписи. */
    public static Path copyFile(Path source, Path destinationDirectory) throws IOException {
        Path src = source.toAbsolutePath().normalize();
        if (!Files.isRegularFile(src)) throw new IOException("Исходный файл не существует или не является обычным файлом: " + src);
        Path destination = requireDirectory(destinationDirectory).resolve(src.getFileName());
        return Files.copy(src, destination);
    }
}
