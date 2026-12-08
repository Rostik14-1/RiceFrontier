package fields;
/** Один дневной приказ и индекс выбранной клетки. */
public final class Order {
    /** Виды игровых приказов. */
    public enum Kind { WATER, IRRIGATE, BUILD, CLAIM }
    public final Kind kind;
    public final int cell;
    /** Создаёт приказ с целью или индексом −1. */
    public Order(Kind kind, int cell) {
        this.kind = kind;
        this.cell = cell;
    }
    /** Создаёт хозяйственный приказ. */
    public static Order of(Kind kind) {
        return new Order(kind, -1);
    }
    /** Возвращает подпись приказа. */
    public String label() {
        switch (kind) {
            case WATER: return "Набрать воду";
            case IRRIGATE: return "Полить рис";
            case BUILD: return "Построить дом";
            default: return "Освоить " + Game.coordinate(cell);
        }
    }
}
