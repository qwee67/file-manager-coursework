import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

/** Проверки операций с файлами во временном каталоге. */
class FileManagerTest {
    @TempDir Path temp;

    /** Проверяет список файлов, размер и содержимое копии. */
    @Test void copiesFile() throws Exception {
        Path sourceDir = Files.createDirectory(temp.resolve("источник"));
        Path targetDir = Files.createDirectory(temp.resolve("назначение"));
        Path source = Files.writeString(sourceDir.resolve("пример.txt"), "Текст");
        assertTrue(FileManager.listFiles(sourceDir).contains(source));
        assertEquals(Files.size(source), FileManager.fileSize(source));
        assertEquals(Files.readString(source), Files.readString(FileManager.copyFile(source, targetDir)));
    }

    /** Повторное копирование не перезаписывает существующий файл. */
    @Test void doesNotOverwrite() throws Exception {
        Path source = Files.writeString(temp.resolve("данные.txt"), "новое");
        Path targetDir = Files.createDirectory(temp.resolve("результат"));
        Path target = Files.writeString(targetDir.resolve("данные.txt"), "старое");
        assertThrows(FileAlreadyExistsException.class, () -> FileManager.copyFile(source, targetDir));
        assertEquals("старое", Files.readString(target));
    }

    /** Отсутствующие пути и каталог вместо файла приводят к ошибке. */
    @Test void rejectsInvalidPaths() {
        assertThrows(IOException.class, () -> FileManager.listFiles(temp.resolve("нет")));
        assertThrows(IOException.class, () -> FileManager.fileSize(temp));
        assertThrows(IOException.class, () -> FileManager.copyFile(temp.resolve("нет"), temp));
    }

    /** Проверяет порядок имён без учёта регистра и изменяемость результата. */
    @Test void sortsEntriesIgnoringCase() throws IOException {
        Path zebra = Files.createFile(temp.resolve("zebra.txt"));
        Path apple = Files.createFile(temp.resolve("Apple.txt"));
        Path banana = Files.createDirectory(temp.resolve("banana"));
        List<Path> entries = FileManager.listFiles(temp);
        assertEquals(List.of(apple, banana, zebra), entries);
        entries.remove(apple);
        assertEquals(2, entries.size());
    }
}
