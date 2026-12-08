package fields;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import static fields.Game.Terrain.*;
/** Модель партии, общая для игрока и компьютерного соперника. */
public final class Game {
    public static final int SIZE = 5, HUMAN = 1, AI = 2, TARGET = 13;
    static final int HOUSE_WATER = 4, HOUSE_RICE = 6, IRRIGATION_WATER = 2;
    static final String[] METRICS = {"Вода", "Рис в запасе", "Крестьяне", "Дома",
            "Территории", "Рис на поле", "Полив на завтра", "Собрано за день", "Прирост за день",
            "Родилось за день", "Не хватило риса для рождения"};
    private static final int[][] COST = {
        {1, 3, 4, 5, 2}, {2, 5, 3, 6, 4}, {4, 2, 6, 2, 4},
        {4, 6, 3, 5, 2}, {2, 5, 4, 3, 1}
    };
    private static final Terrain[][] TERRAIN = {
        {PLAIN, PLAIN, FERTILE, PLAIN, PLAIN},
        {PLAIN, FERTILE, PLAIN, PLAIN, FERTILE},
        {PLAIN, PLAIN, CROSSROADS, PLAIN, PLAIN},
        {FERTILE, PLAIN, PLAIN, FERTILE, PLAIN},
        {PLAIN, PLAIN, FERTILE, PLAIN, PLAIN}
    };
    private final int[][] owner = new int[SIZE][SIZE];
    private final Farm[] farms = {new Farm(), new Farm()};
    private final List<int[][]> history = new ArrayList<>();
    private final List<Turn> turns = new ArrayList<>();
    private Order lastAI;
    private int winner;

    /** Тип территории. Число на клетке задаёт расход крестьян отдельно от её свойств. */
    enum Terrain {
        PLAIN("Равнина", "", 0), FERTILE("Плодородная", "Р", 1), CROSSROADS("Перекрёсток", "Ц", 0);

        final String label, mark;
        final int growthBonus;

        Terrain(String label, String mark, int growthBonus) {
            this.label = label;
            this.mark = mark;
            this.growthBonus = growthBonus;
        }
    }

    /** Редакции правил от первой к текущей. */
    enum Rules {
        FREE_CLAIM(0), SETTLER_COST(0), RICE_BIRTHS(1), DOUBLE_RICE_BIRTHS(Farm.RICE_PER_BIRTH);

        final int ricePerBirth;

        Rules(int ricePerBirth) { this.ricePerBirth = ricePerBirth; }
    }

    /** Приказ игрока и правила, по которым завершился день. */
    static final class Turn {
        final Order order;
        final Rules rules;

        Turn(Order order, Rules rules) {
            this.order = order;
            this.rules = rules;
        }
    }
    /** Размещает поселения в углах поля и записывает день 0. */
    public Game() {
        owner[4][4] = HUMAN;
        owner[0][0] = AI;
        record();
    }
    /** Возвращает координаты клетки от единицы. */
    static String coordinate(int cell) {
        return "(" + (cell / SIZE + 1) + ", " + (cell % SIZE + 1) + ")";
    }
    /** Определяет владельца клетки по индексу. */
    int owner(int cell) { return owner[cell / SIZE][cell % SIZE]; }
    /** Возвращает число крестьян, необходимое для освоения. */
    int cost(int cell) { return COST[cell / SIZE][cell % SIZE]; }
    /** Возвращает тип участка. */
    static Terrain terrain(int cell) { return TERRAIN[cell / SIZE][cell % SIZE]; }
    /** Формирует подсказку с ценой и свойствами участка. */
    String cellDetails(int cell) {
        Terrain terrain = terrain(cell);
        String bonus = terrain.growthBonus == 0 ? "" : " (+" + terrain.growthBonus + " к приросту в день)";
        return coordinate(cell) + " · " + terrain.label + bonus + " · Цена " + cost(cell) + " кр.";
    }
    /** Подсчитывает число участков стороны по карте. */
    int land(int side) {
        return (int) Arrays.stream(owner).flatMapToInt(Arrays::stream).filter(v -> v == side).count();
    }
    /** Считает ежедневный прирост до бонуса полива. */
    int riceGrowth(int side) {
        return 1 + IntStream.range(0, SIZE * SIZE).filter(i -> owner(i) == side)
                .map(i -> 1 + terrain(i).growthBonus).sum();
    }
    /** Проверяет соседство по общей стороне. */
    boolean adjacent(int cell, int side) {
        int r = cell / SIZE, c = cell % SIZE;
        return (r > 0 && owner[r - 1][c] == side) || (r + 1 < SIZE && owner[r + 1][c] == side)
                || (c > 0 && owner[r][c - 1] == side) || (c + 1 < SIZE && owner[r][c + 1] == side);
    }
    /** Возвращает причину отказа или пустую строку для допустимого приказа. */
    String problem(Order order, int side) {
        return problem(order, side, Rules.DOUBLE_RICE_BIRTHS);
    }

    /** Проверяет допустимость приказа в редакции воспроизводимого дня. */
    String problem(Order order, int side, Rules rules) {
        Farm farm = farms[side - 1];
        if (winner != 0) return "Партия завершена.";
        if (order == null || order.kind == null) return "Выберите действие.";
        if (order.kind != Order.Kind.CLAIM && order.cell != -1) return "Лишняя координата.";
        switch (order.kind) {
            case CLAIM:
                if (order.cell < 0 || order.cell >= SIZE * SIZE) return "Выберите клетку на карте.";
                if (owner(order.cell) != 0) return "Клетка уже занята.";
                if (!adjacent(order.cell, side)) return "Нужна соседняя по стороне территория.";
                int cost = cost(order.cell);
                if (farm.people < cost) return "Недостаточно крестьян для освоения.";
                if (rules == Rules.DOUBLE_RICE_BIRTHS && farm.people == cost && land(side) < TARGET - 1
                        && farm.rice + Math.min(1, farm.crop) < rules.ricePerBirth) {
                    return "После освоения не хватит риса, чтобы восстановить крестьян. Сначала накопите рис или крестьян.";
                }
                break;
            case BUILD:
                if (farm.rice < HOUSE_RICE || farm.water < HOUSE_WATER || farm.people < 2)
                    return "Для дома нужны " + HOUSE_RICE + " риса, " + HOUSE_WATER + " воды и 2 крестьянина.";
                break;
            case IRRIGATE:
                if (farm.water < IRRIGATION_WATER) return "Для полива нужны " + IRRIGATION_WATER + " единицы воды.";
                break;
            default: break;
        }
        return "";
    }
    /** Списывает или прибавляет ресурсы по правилам приказа. */
    private void applyResources(Order order, Farm farm, Rules rules) {
        switch (order.kind) {
            case WATER: farm.water = Farm.add(farm.water, 4); break;
            case IRRIGATE: farm.water -= IRRIGATION_WATER; break;
            case BUILD:
                farm.water -= HOUSE_WATER;
                farm.rice -= HOUSE_RICE;
                farm.people--;
                farm.houses++;
                break;
            case CLAIM:
                if (rules != Rules.FREE_CLAIM) farm.people -= cost(order.cell);
                break;
            default: throw new AssertionError(order.kind);
        }
    }

    /** Выбирает приказ для предварительного расчёта на экране карты. */
    Order previewOrder(Order.Kind hovered, int selected) {
        Order claim = new Order(Order.Kind.CLAIM, selected);
        if (hovered != null) return hovered == Order.Kind.CLAIM ? claim : Order.of(hovered);
        return problem(claim, HUMAN).isEmpty() ? claim : Order.of(Order.Kind.WATER);
    }

    /** Рассчитывает хозяйство после приказа, оставляя текущую партию доступной для других вариантов. */
    Farm forecast(Order order, int side) {
        return forecast(order, side, Rules.DOUBLE_RICE_BIRTHS);
    }

    /** Рассчитывает прогноз по редакции правил, по которой действует ИИ. */
    Farm forecast(Order order, int side, Rules rules) {
        if (!problem(order, side, rules).isEmpty()) return null;
        Farm next = new Farm(farms[side - 1]);
        applyResources(order, next, rules);
        int growth = riceGrowth(side);
        if (order.kind == Order.Kind.CLAIM) growth += 1 + terrain(order.cell).growthBonus;
        next.settle(growth, order.kind == Order.Kind.IRRIGATE, rules.ricePerBirth);
        return next;
    }

    /** Применяет подтверждённый приказ к карте и ресурсам. */
    private void apply(Order order, int side, Rules rules) {
        applyResources(order, farms[side - 1], rules);
        if (order.kind == Order.Kind.CLAIM) owner[order.cell / SIZE][order.cell % SIZE] = side;
    }

    /** Проводит один день по действующим правилам экономики. */
    public void play(Order order) {
        replay(order, Rules.DOUBLE_RICE_BIRTHS);
    }

    /** Выполняет приказы обеих сторон и подводит итог дня. */
    void replay(Order order, Rules rules) {
        if (day() > 0 && rules.compareTo(turn(day() - 1).rules) < 0)
            throw new IllegalArgumentException("Нарушен порядок версий правил.");
        String error = problem(order, HUMAN, rules);
        if (!error.isEmpty()) throw new IllegalArgumentException(error);
        apply(order, HUMAN, rules);
        lastAI = rules.ricePerBirth > 0 ? Opponent.choose(this, rules) : Opponent.chooseLegacy(this, rules);
        apply(lastAI, AI, rules);
        settle(HUMAN, order, rules);
        settle(AI, lastAI, rules);
        if (land(HUMAN) >= TARGET) winner = HUMAN;
        if (land(AI) >= TARGET) winner = AI;
        turns.add(new Turn(order, rules));
        record();
    }
    /** Рассчитывает конец дня по правилам, действовавшим на момент хода. */
    private void settle(int side, Order order, Rules rules) {
        Farm farm = farms[side - 1];
        boolean watered = order.kind == Order.Kind.IRRIGATE;
        if (rules.ricePerBirth > 0) farm.settle(riceGrowth(side), watered, rules.ricePerBirth);
        else farm.settleLegacy(land(side) + 1, watered);
    }
    /** Отбирает доступные для освоения участки. */
    IntStream available(int side) {
        return available(side, Rules.DOUBLE_RICE_BIRTHS);
    }
    /** Отбирает доступные участки для соперника при воспроизведении дня. */
    IntStream available(int side, Rules rules) {
        return IntStream.range(0, SIZE * SIZE)
                .filter(i -> problem(new Order(Order.Kind.CLAIM, i), side, rules).isEmpty());
    }
    /** Записывает снимок ресурсов за завершённый день. */
    private void record() {
        history.add(new int[][]{farms[0].metrics(land(HUMAN)), farms[1].metrics(land(AI))});
    }
    /** Возвращает показатель выбранной стороны за указанный день. */
    int value(int day, int side, int metric) { return history.get(day)[side - 1][metric]; }
    /** Возвращает количество завершённых дней. */
    public int day() { return turns.size(); }
    /** Возвращает результат партии. */
    public int winner() { return winner; }
    /** Возвращает последний приказ компьютерного соперника. */
    Order lastAI() { return lastAI; }
    /** Возвращает приказ и редакцию правил дня по индексу в журнале. */
    Turn turn(int index) { return turns.get(index); }
}
