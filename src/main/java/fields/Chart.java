package fields;
import javax.swing.*;
import java.awt.*;
import java.util.stream.IntStream;
/** График показателя двух сторон за все дни. */
final class Chart extends JPanel {
    private Game game;
    private int metric;
    /** Выбирает показатель для вывода. */
    void showMetric(Game game, int metric) {
        this.game = game;
        this.metric = metric;
        repaint();
    }
    /** Рисует шкалы и данные обеих сторон. */
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (game == null) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int left = 54, top = 30, width = Math.max(1, getWidth() - 86);
        int height = Math.max(1, getHeight() - 83);
        int max = Math.max(1, IntStream.rangeClosed(0, game.day()).map(d ->
                Math.max(game.value(d, Game.HUMAN, metric), game.value(d, Game.AI, metric))).max().orElse(1));
        int ticks = Math.min(5, max);
        for (int i = 0; i <= ticks; i++) {
            int val = (int) Math.round(i * (double) max / ticks);
            int y = top + height - (int) Math.round(height * (double) val / max);
            g.setColor(new Color(218, 225, 219));
            g.drawLine(left, y, left + width, y);
            g.setColor(Color.DARK_GRAY);
            g.drawString(Integer.toString(val), 12, y + 4);
        }
        int days = game.day();
        for (int i = 0; i <= Math.min(6, days); i++) {
            int day = (int) Math.round(i * (double) days / Math.max(1, Math.min(6, days)));
            int x = left + (int) Math.round(width * (double) day / Math.max(1, days));
            g.drawString(Integer.toString(day), x - 3, top + height + 20);
        }
        g.drawString("Завершённый день", left, top + height + 43);
        for (int side = 1; side <= 2; side++) {
            drawSeries(g, side, left, top, width, height, max);
        }
        g.dispose();
    }
    /** Рисует ряд выбранной стороны. */
    private void drawSeries(Graphics2D g, int side, int x, int y, int w, int h, int max) {
        boolean human = side == Game.HUMAN;
        g.setColor(human ? GamePanel.GREEN : GamePanel.RUST);
        g.setStroke(human ? new BasicStroke(3) :
                new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[]{6, 4}, 0));
        int prevX = 0, prevY = 0;
        for (int d = 0; d <= game.day(); d++) {
            int px = x + (int) Math.round(w * (double) d / Math.max(1, game.day()));
            int py = y + h - (int) Math.round(h * (double) game.value(d, side, metric) / max);
            if (d > 0) g.drawLine(prevX, prevY, px, py);
            if (game.day() < 30) {
                if (human) g.fillOval(px - 4, py - 4, 8, 8);
                else g.drawRect(px - 5, py - 5, 10, 10);
            }
            prevX = px;
            prevY = py;
        }
    }
}
