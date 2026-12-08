package fields;
import java.util.Comparator;
import java.util.Optional;
import static fields.Game.AI;
import static fields.Game.HUMAN;
import static fields.Order.Kind.*;
/** Детерминированная стратегия компьютерного соперника. */
final class Opponent {
    /** Сравнивает расширение, развитие домов и полив по состоянию хозяйства. */
    static Order choose(Game game, Game.Rules rules) {
        Optional<Integer> target = game.available(AI, rules).boxed().min(Comparator
                .<Integer>comparingInt(cell -> game.adjacent(cell, HUMAN) ? 0 : 1)
                .thenComparingInt(cell -> game.cost(cell) - Game.terrain(cell).growthBonus)
                .thenComparingInt(Integer::intValue));
        Order claim = target.map(cell -> new Order(CLAIM, cell)).orElse(null);
        if (claim != null && (game.land(AI) == Game.TARGET - 1 || game.adjacent(claim.cell, HUMAN))) return claim;

        Order water = Order.of(WATER);
        Farm waiting = game.forecast(water, AI, rules);
        boolean needsWorkers = claim == null || game.forecast(claim, AI, rules).people <= 2 * waiting.houses;
        int housingGoal = claim == null ? 5 : 3;
        if (needsWorkers && waiting.houses < housingGoal) {
            Order build = Order.of(BUILD);
            Farm building = game.forecast(build, AI, rules);
            if (building != null && building.missed == 0) return build;
            if (game.value(game.day(), AI, 0) < Game.HOUSE_WATER && waiting.rice >= Game.HOUSE_RICE
                    && waiting.people >= 2 && waiting.water >= Game.HOUSE_WATER) return water;
        }

        if (needsWorkers && (waiting.missed > 0 || (waiting.houses < housingGoal && waiting.rice < Game.HOUSE_RICE))) {
            Order irrigate = Order.of(IRRIGATE);
            Farm watered = game.forecast(irrigate, AI, rules);
            if (watered != null && (watered.water >= Game.HOUSE_WATER || waiting.missed > 0)
                    && benefitsFromIrrigation(game, waiting, watered, rules.ricePerBirth)) return irrigate;
        }
        return claim == null ? water : claim;
    }

    /** Сравнивает варианты до дня, когда дополнительный урожай можно собрать. */
    private static boolean benefitsFromIrrigation(Game game, Farm waiting, Farm watered, int ricePerBirth) {
        int growth = game.riceGrowth(AI);
        waiting.settle(growth, false, ricePerBirth);
        watered.settle(growth, false, ricePerBirth);
        waiting.settle(growth, false, ricePerBirth);
        watered.settle(growth, false, ricePerBirth);
        return watered.people > waiting.people || watered.rice > waiting.rice;
    }

    /** Воспроизводит решения ИИ из сохранений версий 1 и 2. */
    static Order chooseLegacy(Game game, Game.Rules rules) {
        if (game.day() == 0) return Order.of(Order.Kind.WATER);
        Order build = Order.of(Order.Kind.BUILD);
        if (game.day() == 1 && game.problem(build, Game.AI, rules).isEmpty()) return build;
        Optional<Integer> cell = game.available(Game.AI, rules).boxed()
                .min(Comparator.comparingInt(game::cost).thenComparingInt(Integer::intValue));
        if (cell.isPresent()) return new Order(Order.Kind.CLAIM, cell.get());
        return game.problem(build, Game.AI, rules).isEmpty() ? build : Order.of(Order.Kind.WATER);
    }
}
