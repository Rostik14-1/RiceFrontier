package fields;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
/** Текстовое сохранение с версией правил и журналом ходов. */
public final class SaveFile {
    static final String MAGIC = "RICE-FRONTIER/4";
    private static final String VERSION_1 = "RICE-FRONTIER/1";
    private static final String VERSION_2 = "RICE-FRONTIER/2";
    private static final String VERSION_3 = "RICE-FRONTIER/3";
    private static final int LEGACY_METRIC_COUNT = 9;
    /** Кодирует карту и показатели для сверки. */
    private static String snapshot(Game game, int metricCount) {
        StringBuilder text = new StringBuilder("STATE ");
        for (int i = 0; i < Game.SIZE * Game.SIZE; i++) text.append(game.owner(i));
        for (int side = 1; side <= 2; side++) {
            for (int m = 0; m < metricCount; m++) {
                text.append(' ').append(game.value(game.day(), side, m));
            }
        }
        return text.append(' ').append(game.winner()).toString();
    }
    /** Записывает партию через временный файл. */
    public static void write(Game game, Path path) throws IOException {
        Path target = path.toAbsolutePath();
        Path tmp = Files.createTempFile(target.getParent(), ".rice-", ".tmp");
        try {
            try (BufferedWriter out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                out.write(MAGIC + "\n");
                for (int i = 0; i < game.day(); i++) {
                    Game.Turn turn = game.turn(i);
                    if (turn.rules == Game.Rules.FREE_CLAIM) out.write("V1 ");
                    if (turn.rules == Game.Rules.SETTLER_COST) out.write("V2 ");
                    if (turn.rules == Game.Rules.RICE_BIRTHS) out.write("V3 ");
                    out.write(turn.order.kind.name() + " " + turn.order.cell + "\n");
                }
                out.write(snapshot(game, Game.METRICS.length) + "\n");
                out.write("END " + game.day() + "\n");
            }
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
    /** Восстанавливает партию и сверяет итоговый снимок. */
    public static Game read(Path path) throws IOException {
        Game copy = new Game();
        try (BufferedReader in = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String header = in.readLine();
            Game.Rules rules = rules(header);
            int metricCount = rules.ricePerBirth > 0 ? Game.METRICS.length : LEGACY_METRIC_COUNT;
            String line;
            while ((line = in.readLine()) != null) {
                if (line.startsWith("STATE ")) {
                    if (!line.equals(snapshot(copy, metricCount))) throw new IOException("Снимок не совпадает с ходами.");
                    if (!("END " + copy.day()).equals(in.readLine())) throw new IOException("Неверный конец файла.");
                    if (in.readLine() != null) throw new IOException("Лишние строки после END.");
                    return copy;
                }
                try {
                    replay(copy, line, rules);
                } catch (IllegalArgumentException ex) {
                    throw new IOException("Некорректный приказ за день " + (copy.day() + 1) + ".", ex);
                }
            }
            throw new IOException("Сохранение оборвано: отсутствует END.");
        }
    }

    /** Определяет правила для строк ходов без префикса. */
    private static Game.Rules rules(String header) throws IOException {
        if (VERSION_1.equals(header)) return Game.Rules.FREE_CLAIM;
        if (VERSION_2.equals(header)) return Game.Rules.SETTLER_COST;
        if (VERSION_3.equals(header)) return Game.Rules.RICE_BIRTHS;
        if (MAGIC.equals(header)) return Game.Rules.DOUBLE_RICE_BIRTHS;
        throw new IOException("Неизвестный формат сохранения.");
    }

    /** Читает приказ и префикс редакции для перенесённого хода. */
    private static void replay(Game game, String line, Game.Rules rules) {
        String[] parts = line.split(" ", -1);
        int offset = 0;
        if (parts.length == 3) {
            if (rules == Game.Rules.SETTLER_COST && parts[0].equals("OLD")) {
                rules = Game.Rules.FREE_CLAIM;
            } else if (rules.ricePerBirth > 0 && parts[0].equals("V1")) {
                rules = Game.Rules.FREE_CLAIM;
            } else if (rules.ricePerBirth > 0 && parts[0].equals("V2")) {
                rules = Game.Rules.SETTLER_COST;
            } else if (rules == Game.Rules.DOUBLE_RICE_BIRTHS && parts[0].equals("V3")) {
                rules = Game.Rules.RICE_BIRTHS;
            } else {
                throw new IllegalArgumentException("Неверная версия приказа.");
            }
            offset = 1;
        }
        if (parts.length != offset + 2) throw new IllegalArgumentException("Неверный формат приказа.");
        Order order = new Order(Order.Kind.valueOf(parts[offset]), Integer.parseInt(parts[offset + 1]));
        game.replay(order, rules);
    }
}
