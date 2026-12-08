package fields;
/** Ресурсы одного поселения и расчёт конца дня. */
final class Farm {
    private static final int LIMIT = 999;
    static final int RICE_PER_BIRTH = 2;
    int water = 3, rice = 5, people = 2, houses = 1, crop = 2;
    int irrigated, harvest, growth, born, missed, birthRice;

    Farm() {}

    /** Копирует состояние для расчёта будущего дня. */
    Farm(Farm source) {
        water = source.water;
        rice = source.rice;
        people = source.people;
        houses = source.houses;
        crop = source.crop;
        irrigated = source.irrigated;
    }

    /** Прибавляет запас с учётом вместимости. */
    static int add(int value, int amount) {
        return Math.min(LIMIT, value + amount);
    }

    /** Определяет доступные рождения по запасу и урожаю этого дня. */
    void settle(int baseGrowth, boolean wateredToday, int ricePerBirth) {
        int places = Math.min(houses, LIMIT - people);
        born = places;
        while (born * ricePerBirth > rice + collectible(people + born)) born--;
        missed = places - born;
        people += born;
        collect();
        birthRice = born * ricePerBirth;
        rice -= birthRice;
        grow(baseGrowth, wateredToday);
    }

    /** Воспроизводит расчёт дня из сохранений версий 1 и 2. */
    void settleLegacy(int baseGrowth, boolean wateredToday) {
        born = Math.min(houses, LIMIT - people);
        missed = 0;
        birthRice = 0;
        people += born;
        collect();
        grow(baseGrowth, wateredToday);
    }

    /** Переносит созревший рис на склад. */
    private void collect() {
        harvest = collectible(people);
        rice += harvest;
        crop -= harvest;
    }

    /** Ограничивает сбор объёмом спелых посевов, работниками и местом на складе. */
    private int collectible(int workers) {
        return Math.min(LIMIT - rice, Math.min(workers, crop));
    }

    /** Добавляет прирост, включая бонус вчерашнего полива. */
    private void grow(int baseGrowth, boolean wateredToday) {
        growth = Math.min(LIMIT - crop, baseGrowth + 3 * irrigated);
        crop += growth;
        irrigated = wateredToday ? 1 : 0;
    }
    /** Возвращает список показателей поселения. */
    int[] metrics(int land) {
        return new int[]{water, rice, people, houses, land, crop, irrigated, harvest, growth, born, missed};
    }
}
