package fields;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

import static fields.Order.Kind.*;

final class Checks {
    static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    static int[] row(Game game, int side) {
        return IntStream.range(0, Game.METRICS.length)
                .map(i -> game.value(game.day(), side, i)).toArray();
    }

    static void opening() {
        Game game = new Game();
        check(game.day() == 0 && game.owner(24) == 1 && game.owner(0) == 2, "Углы");
        game.play(Order.of(WATER));
        check(Arrays.equals(row(game, 1), new int[]{7,5,3,1,1,2,0,2,2,1,0}), "Вода и расчёт дня");
    }

    static void building() {
        Game game = new Game();
        game.play(Order.of(IRRIGATE));
        game.play(Order.of(WATER));
        game.play(Order.of(WATER));
        game.play(Order.of(BUILD));
        check(Arrays.equals(row(game, 1), new int[]{5,0,6,2,1,2,0,2,2,2,0}), "Дом и оплата 4 риса за два рождения");
    }

    static void irrigation() {
        Game game = new Game();
        game.play(Order.of(IRRIGATE));
        check(game.value(1,1,0) == 1 && game.value(1,1,8) == 2 && game.value(1,1,6) == 1, "День полива");
        game.play(Order.of(WATER));
        check(game.value(2,1,8) == 5 && game.value(2,1,6) == 0, "Бонус завтра");
        game.play(Order.of(WATER));
        check(game.value(3,1,7) == 5 && game.value(3,1,8) == 2, "Сбор созревшего риса");
    }

    static void invalidOrders() {
        Game game = new Game();
        for (int cell : new int[]{24,0,1,18,23,-1,25}) reject(game, new Order(CLAIM, cell));
        reject(game, Order.of(BUILD));
        reject(game, new Order(WATER, 5));
        game.play(Order.of(IRRIGATE));
        reject(game, Order.of(IRRIGATE));

        Game empty = new Game();
        empty.play(Order.of(IRRIGATE));
        empty.play(Order.of(WATER));
        empty.play(new Order(CLAIM, 19));
        empty.play(Order.of(BUILD));
        Order lastWorkers = new Order(CLAIM, 14);
        check(empty.value(4, Game.HUMAN, 1) == 0 && empty.value(4, Game.HUMAN, 2) == empty.cost(14),
                "Условия необратимой потери работников");
        check(empty.problem(lastWorkers, Game.HUMAN).startsWith("После освоения"), "Проверка необратимого захвата");
        reject(empty, lastWorkers);
    }

    static void reject(Game game, Order order) {
        int day = game.day();
        int[] before = row(game, 1);
        try {
            game.play(order);
            throw new AssertionError("Ожидался отказ");
        } catch (IllegalArgumentException expected) {
            check(day == game.day() && Arrays.equals(before, row(game, 1)), "Отказ без затрат");
        }
    }

    static void expansion() {
        Game game = new Game();
        game.play(new Order(CLAIM, 19));
        check(game.land(1) == 2 && game.owner(19) == 1 && game.value(1,1,2) == 1, "Расход двух и рождение одного");
        Game second = new Game();
        second.play(Order.of(WATER));
        second.play(new Order(CLAIM, 23));
        check(second.cost(23) == 3 && second.value(2,1,2) == 1, "Цена три, списаны трое");
        Game opponent = new Game();
        do opponent.play(Order.of(WATER));
        while (opponent.lastAI().kind != CLAIM && opponent.day() < 10);
        check(opponent.lastAI().kind == CLAIM, "ИИ осваивает землю");
        int aiDay = opponent.day();
        int aiCost = opponent.cost(opponent.lastAI().cell);
        check(opponent.value(aiDay,2,2) == opponent.value(aiDay - 1,2,2) - aiCost
                + opponent.value(aiDay,2,9), "Расход у ИИ");
    }

    static void births() {
        Farm farm = new Farm();
        farm.rice = 0;
        farm.people = 1;
        farm.houses = 3;
        farm.crop = 10;
        farm.settle(2, false, Farm.RICE_PER_BIRTH);
        check(farm.people == 2 && farm.rice == 0 && farm.harvest == 2 && farm.born == 1
                && farm.missed == 2 && farm.birthRice == 2, "Сбор фактическим составом позволяет оплатить одно рождение");
        farm.rice = 0;
        farm.crop = 0;
        farm.settle(2, false, Farm.RICE_PER_BIRTH);
        check(farm.born == 0 && farm.missed == 3 && farm.people == 2 && farm.birthRice == 0,
                "Нулевой запас сохраняет прежних крестьян");
    }

    static void preview() {
        Game game = new Game();
        for (Order.Kind kind : new Order.Kind[]{IRRIGATE, WATER, WATER, BUILD}) {
            game.play(Order.of(kind));
        }
        int[] before = row(game, Game.HUMAN);
        Order water = Order.of(WATER);
        Farm predicted = game.forecast(water, Game.HUMAN);
        check(predicted.born == 1 && predicted.missed == 1 && predicted.rice == 0 && predicted.birthRice == 2,
                "Прогноз частичного рождения");
        check(game.day() == 4 && Arrays.equals(before, row(game, Game.HUMAN)), "Прогноз сохраняет состояние партии");
        check(game.forecast(new Order(CLAIM, 0), Game.HUMAN) == null, "Прогноз недопустимой клетки");
        game.play(water);
        check(Arrays.equals(predicted.metrics(game.land(Game.HUMAN)), row(game, Game.HUMAN)), "Прогноз совпадает с ходом");
    }

    static void terrain() {
        Game game = new Game();
        game.play(Order.of(WATER));
        game.play(new Order(CLAIM, 23));
        game.play(Order.of(WATER));
        game.play(Order.of(WATER));
        game.play(Order.of(WATER));
        int fertileCell = 22;
        check(Game.terrain(fertileCell) == Game.Terrain.FERTILE && game.cost(fertileCell) == 4,
                "Тип клетки и цена независимы");
        Order claim = new Order(CLAIM, fertileCell);
        Farm predicted = game.forecast(claim, Game.HUMAN);
        check(predicted.growth == 5, "Три клетки и плодородие дают пять единиц прироста");
        game.play(claim);
        check(game.owner(fertileCell) == Game.HUMAN && game.value(game.day(), Game.HUMAN, 8) == 5,
                "Плодородие работает с дня захвата");
    }

    static void opponent() {
        Game game = new Game();
        Order[] scenario = {new Order(CLAIM, 19), Order.of(IRRIGATE), Order.of(WATER), new Order(CLAIM, 23),
                Order.of(IRRIGATE), Order.of(WATER), Order.of(IRRIGATE), Order.of(BUILD),
                new Order(CLAIM, 22), new Order(CLAIM, 17), Order.of(WATER), Order.of(WATER), Order.of(IRRIGATE)};
        boolean built = false;
        boolean watered = false;
        for (Order order : scenario) {
            game.play(order);
            built |= game.lastAI().kind == BUILD;
            watered |= game.lastAI().kind == IRRIGATE;
        }
        check(built && watered, "ИИ использовал дом и полив");
        check(game.lastAI().kind == CLAIM && game.lastAI().cell == 12 && game.adjacent(12, Game.HUMAN),
                "ИИ вовремя забрал спорный перекрёсток");
    }

    static Order growthStrategy(Game game) {
        if (game.day() > 0 && game.value(game.day(), Game.HUMAN, 3) < 2) {
            Order order = Order.of(BUILD);
            return game.problem(order, Game.HUMAN).isEmpty() ? order : Order.of(WATER);
        }
        return game.available(Game.HUMAN).boxed()
                .min(Comparator.comparingInt(game::cost).thenComparingInt(Integer::intValue))
                .map(cell -> new Order(CLAIM, cell)).orElse(Order.of(WATER));
    }

    static void endings() {
        for (int expected = 1; expected <= 2; expected++) {
            Game game = new Game();
            while (game.winner() == 0 && game.day() < 40) {
                game.play(expected == Game.HUMAN ? growthStrategy(game) : Order.of(WATER));
            }
            check(game.winner() == expected && game.land(expected) == 13, "Победитель");
            check(game.day() == (expected == Game.HUMAN ? 23 : 22), "День победы");
            reject(game, Order.of(WATER));
            System.out.printf("Победитель %d, день %d, земли %d/%d%n",
                    expected, game.day(), game.land(1), game.land(2));
        }
    }

    static void equalGames(Game a, Game b) {
        check(a.day() == b.day() && a.winner() == b.winner(), "День и результат");
        for (int i = 0; i < 25; i++) check(a.owner(i) == b.owner(i), "Карта");
        for (int d = 0; d <= a.day(); d++) {
            if (d > 0) {
                Game.Turn first = a.turn(d - 1), second = b.turn(d - 1);
                check(first.rules == second.rules && first.order.kind == second.order.kind
                        && first.order.cell == second.order.cell, "Приказ дня " + d);
            }
            for (int s = 1; s <= 2; s++) {
                for (int m = 0; m < Game.METRICS.length; m++) {
                    check(a.value(d,s,m) == b.value(d,s,m), "История " + d);
                }
            }
        }
    }

    static void saves() throws IOException {
        Path file = Files.createTempFile("rice-check-", ".rice");
        try {
            Game a = new Game();
            a.play(Order.of(IRRIGATE));
            SaveFile.write(a, file);
            Game b = SaveFile.read(file);
            equalGames(a, b);
            while (a.winner() == 0) {
                a.play(Order.of(WATER));
                b.play(Order.of(WATER));
            }
            equalGames(a, b);
            SaveFile.write(a, file);
            equalGames(a, SaveFile.read(file));
            legacySave(file);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    static void legacySave(Path path) throws IOException {
        Files.write(path, Arrays.asList("RICE-FRONTIER/1", "WATER -1", "BUILD -1", "IRRIGATE -1",
                "STATE 2000020000000000000000001 1 5 6 2 1 2 1 2 2 3 5 6 2 2 3 0 2 3 0", "END 3"),
                StandardCharsets.UTF_8);
        Game old = SaveFile.read(path);
        check(old.turn(2).rules == Game.Rules.FREE_CLAIM && old.value(3,2,2) == 6, "Старое население ИИ");
        old.play(new Order(CLAIM, 19));
        check(old.value(4,1,2) == 6 && old.value(4,1,1) == 3, "Новый расход после миграции");
        SaveFile.write(old, path);
        equalGames(old, SaveFile.read(path));

        Files.write(path, Arrays.asList("RICE-FRONTIER/2", "OLD WATER -1", "BUILD -1", "IRRIGATE -1",
                "STATE 2000020000000000000000001 1 5 6 2 1 2 1 2 2 3 5 4 2 2 3 0 2 3 0", "END 3"),
                StandardCharsets.UTF_8);
        Game mixed = SaveFile.read(path);
        check(mixed.turn(0).rules == Game.Rules.FREE_CLAIM && mixed.turn(2).rules == Game.Rules.SETTLER_COST,
                "История с двумя прежними редакциями");
        mixed.play(Order.of(WATER));
        check(mixed.turn(3).rules == Game.Rules.DOUBLE_RICE_BIRTHS && mixed.value(4, Game.HUMAN, 1) == 3,
                "Продолжение партии по текущим правилам");
        SaveFile.write(mixed, path);
        equalGames(mixed, SaveFile.read(path));

        Files.write(path, Arrays.asList("RICE-FRONTIER/3", "WATER -1", "BUILD -1", "IRRIGATE -1",
                "STATE 2000020000000000000000001 1 0 6 2 1 2 1 2 2 2 0 3 0 4 2 2 3 0 2 3 2 0 0", "END 3"),
                StandardCharsets.UTF_8);
        Game oneRice = SaveFile.read(path);
        check(oneRice.turn(2).rules == Game.Rules.RICE_BIRTHS && oneRice.value(3, Game.HUMAN, 2) == 6,
                "Прежняя партия с ценой 1 рис");
        oneRice.play(Order.of(WATER));
        check(oneRice.value(4, Game.HUMAN, 9) == 1 && oneRice.value(4, Game.HUMAN, 10) == 1,
                "После загрузки рис оплачивает только одного нового крестьянина");
        SaveFile.write(oneRice, path);
        equalGames(oneRice, SaveFile.read(path));
    }

    static void badFiles() throws IOException {
        Path file = Files.createTempFile("rice-bad-", ".rice");
        try {
            for (String content : new String[]{"bad", SaveFile.MAGIC + "\n", SaveFile.MAGIC + "\nCLAIM 99",
                    SaveFile.MAGIC + "\nCLAIM 24", SaveFile.MAGIC + "\nWATER xx",
                    SaveFile.MAGIC + "\nSTATE 0000\nEND 0", SaveFile.MAGIC + "\nWATER -1\nV2 WATER -1\n"}) {
                Files.write(file, content.getBytes(StandardCharsets.UTF_8));
                expectBadFile(file);
            }
            SaveFile.write(new Game(), file);
            Files.write(file, Arrays.asList("лишняя строка"), StandardCharsets.UTF_8, StandardOpenOption.APPEND);
            expectBadFile(file);
            Files.delete(file);
            expectBadFile(file);
        } finally {
            Files.deleteIfExists(file);
        }
    }

    static void expectBadFile(Path file) {
        try {
            SaveFile.read(file);
            throw new AssertionError("Ожидалась ошибка файла");
        } catch (IOException expected) {
            check(expected.getMessage() != null, "Описание ошибки");
        }
    }

    static void capacity() {
        Farm farm = new Farm();
        farm.rice = 998;
        farm.crop = 10;
        farm.people = 999;
        farm.settle(2, false, Farm.RICE_PER_BIRTH);
        check(farm.people == 999 && farm.rice == 999 && farm.harvest == 1 && farm.crop == 11, "Вместимость");
    }
}
