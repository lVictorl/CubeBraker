import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        // Запускаем создание UI в потоке диспетчеризации событий Swing
        SwingUtilities.invokeLater(() -> new CubeBreaker());
    }
}