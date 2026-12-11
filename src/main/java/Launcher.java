/** Запускает графический файловый менеджер. */
public final class Launcher {
    /** Запрет создания экземпляра служебного класса. */
    private Launcher() { }

    /** Передаёт управление точке входа JavaFX.
     * @param args аргументы командной строки */
    public static void main(String[] args) {
        FileManagerApplication.main(args);
    }
}
