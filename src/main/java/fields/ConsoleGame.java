package fields;
import java.io.*;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.StringJoiner;
/** Текстовый интерфейс к модели партии. */
final class ConsoleGame {
    private static final String[] OWNERS = {".", "В", "И"};
    private Game game = new Game();
    /** Читает команды и обрабатывает ошибки ввода. */
    void run() throws IOException {
        BufferedReader input = new BufferedReader(new InputStreamReader(System.in));
        System.out.println("Властелин полей. Команда help покажет правила ввода.");
        board();
        String line;
        while ((line = input.readLine()) != null) {
            if (line.trim().equalsIgnoreCase("exit")) return;
            try {
                execute(line.trim());
            } catch (IllegalArgumentException | IOException | SecurityException ex) {
                System.out.println("Отказ: " + ex.getMessage());
                Journal.LOG.warn(String.valueOf(ex.getMessage()));
            }
        }
    }
    /** Преобразует строку ввода в команду. */
    private void execute(String line) throws IOException {
        String[] parts = line.split("\\s+", 2);
        String argument = parts.length == 2 ? parts[1] : "";
        switch (parts[0].toLowerCase(Locale.ROOT)) {
            case "help":
                System.out.println("water — вода; irrigate — полив; build — дом; claim СТРОКА СТОЛБЕЦ — освоить.");
                System.out.println("preview ПРИКАЗ — прогноз, например preview claim 5 4.");
                System.out.println("map — карта и баланс; history — таблица по дням; save ПУТЬ; load ПУТЬ; exit.");
                return;
            case "map": board(); return;
            case "history": history(); return;
            case "preview":
                String[] input = argument.split("\\s+", 2);
                Order order = argument.isEmpty() ? Order.of(Order.Kind.WATER)
                        : parseOrder(input[0], input.length == 2 ? input[1] : "");
                Farm next = game.forecast(order, Game.HUMAN);
                if (next == null) throw new IllegalArgumentException(game.problem(order, Game.HUMAN));
                System.out.println("Прогноз · " + order.label() + " | Сбор " + next.harvest
                        + " | Риса на рождение " + next.birthRice + " | Завтра крестьян " + next.people);
                stats(game.day(), Game.HUMAN, next);
                return;
            case "save":
                if (argument.isEmpty()) throw new IllegalArgumentException("Укажите путь.");
                SaveFile.write(game, Paths.get(argument));
                System.out.println("Партия сохранена.");
                return;
            case "load":
                if (argument.isEmpty()) throw new IllegalArgumentException("Укажите путь.");
                game = SaveFile.read(Paths.get(argument));
                board();
                return;
            default: play(parseOrder(parts[0], argument));
        }
    }
    /** Читает приказ из текстовой команды. */
    private Order parseOrder(String name, String argument) {
        switch (name.toLowerCase(Locale.ROOT)) {
            case "claim": return new Order(Order.Kind.CLAIM, cell(argument));
            case "water": case "build": case "irrigate":
                if (!argument.isEmpty()) throw new IllegalArgumentException("Лишний параметр.");
                return Order.of(Order.Kind.valueOf(name.toUpperCase(Locale.ROOT)));
            default: throw new IllegalArgumentException("Неизвестная команда. Введите help.");
        }
    }
    /** Преобразует экранную координату в индекс. */
    private int cell(String text) {
        String[] pair = text.split("\\s+");
        if (pair.length != 2) throw new IllegalArgumentException("Пример: claim 4 5");
        int row = Integer.parseInt(pair[0]), col = Integer.parseInt(pair[1]);
        if (row < 1 || row > Game.SIZE || col < 1 || col > Game.SIZE)
            throw new IllegalArgumentException("Координаты должны быть от 1 до 5.");
        return (row - 1) * Game.SIZE + col - 1;
    }
    /** Передаёт приказ модели и выводит результат. */
    private void play(Order order) {
        game.play(order);
        String message = "Вы: " + order.label() + ". ИИ: " + game.lastAI().label() + ".";
        Journal.LOG.info(message);
        System.out.println(message);
        board();
    }
    /** Печатает карту и текущие запасы. */
    private void board() {
        System.out.println("День " + game.day() + ". Карта: В — вы, И — ИИ, точка — свободно.");
        System.out.println("Р · плодородная (+1 к росту)     Ц · перекрёсток");
        for (int r = 0; r < Game.SIZE; r++) {
            StringJoiner cells = new StringJoiner("  ");
            for (int c = 0; c < Game.SIZE; c++) {
                int i = r * Game.SIZE + c;
                cells.add(OWNERS[game.owner(i)] + game.cost(i) + Game.terrain(i).mark);
            }
            System.out.println(cells);
        }
        Farm next = game.forecast(Order.of(Order.Kind.WATER), Game.HUMAN);
        if (next != null) System.out.println("Прогноз · Набрать воду");
        stats(game.day(), Game.HUMAN, next);
        stats(game.day(), Game.AI, null);
        if (game.winner() != 0) System.out.println(game.winner() == 1 ? "Вы победили!" : "Победил ИИ.");
    }
    /** Печатает показатели выбранной стороны. */
    private void stats(int day, int side, Farm next) {
        StringJoiner values = new StringJoiner(", ");
        for (int m = 0; m < Game.METRICS.length; m++) {
            String value = Game.METRICS[m] + "=" + game.value(day, side, m);
            if (next != null && m == 1) value += " (завтра " + next.rice + ")";
            if (next != null && m == 2) value += " (+" + next.born + " · " + next.missed + " не род.)";
            values.add(value);
        }
        System.out.println((side == 1 ? "Вы: " : "ИИ: ") + values);
    }
    /** Выводит все сохранённые снимки за дни партии. */
    private void history() {
        for (int d = 0; d <= game.day(); d++) {
            System.out.println("День " + d);
            stats(d, Game.HUMAN, null);
            stats(d, Game.AI, null);
        }
    }
}
