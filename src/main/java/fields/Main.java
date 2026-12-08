package fields;
import java.awt.GraphicsEnvironment;
import javax.swing.*;
/** Точка входа исполняемого JAR. */
public final class Main {
    /** Запускает графический или текстовый интерфейс. */
    public static void main(String[] args) {
        if (args.length > 1 || (args.length == 1 && !"--console".equals(args[0]))) {
            System.out.println("Властелин полей: java -jar RiceFrontier.jar [--console]");
            return;
        }
        if (args.length == 1 || GraphicsEnvironment.isHeadless()) {
            try {
                new ConsoleGame().run();
            } catch (java.io.IOException ex) {
                System.err.println("Ошибка чтения: " + ex.getMessage());
            }
            return;
        }
        SwingUtilities.invokeLater(() -> {
            Journal.LOG.info("Начата партия");
            JFrame frame = new JFrame("Властелин полей");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(new GamePanel());
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
