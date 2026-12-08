package fields;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
/** Карта, приказы и статистика в интерфейсе Swing. */
public final class GamePanel extends JPanel {
    static final Color GREEN = new Color(27, 94, 79), RUST = new Color(151, 66, 40);
    private static final Color PAPER = new Color(249, 248, 240), INK = new Color(35, 53, 48);
    private Game game = new Game();
    private int selected = -1;
    private Order.Kind hovered;
    private final JLabel day = new JLabel();
    private final JLabel[] stocks = {new JLabel(), new JLabel()};
    private final JLabel status = new JLabel("Выберите соседнюю клетку или хозяйственный приказ.");
    private final JButton[] cells = new JButton[Game.SIZE * Game.SIZE];
    private final JButton[] actions = new JButton[4];
    private final JComboBox<String> metric = new JComboBox<>(Game.METRICS);
    private final Chart chart = new Chart();
    private final JTabbedPane tabs = new JTabbedPane();
    /** Создаёт экран и показывает стартовое состояние. */
    public GamePanel() {
        super(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(14, 18, 12, 18));
        setBackground(PAPER);
        setPreferredSize(new Dimension(900, 610));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = new JLabel("Властелин полей");
        title.setFont(new Font("Dialog", Font.BOLD, 24));
        title.setForeground(INK);
        header.add(title, BorderLayout.WEST);
        header.add(day, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);
        tabs.addTab("Карта и приказы", fieldTab());
        tabs.addTab("Графики", chartTab());
        add(tabs, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        refresh();
    }
    /** Собирает вкладку карты и приказов. */
    private JPanel fieldTab() {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));
        panel.add(new JLabel("Р · плодородная (+1 к росту)     Ц · перекрёсток"), BorderLayout.NORTH);
        panel.add(boardPanel(), BorderLayout.CENTER);
        panel.add(actionPanel(), BorderLayout.EAST);
        panel.add(fileBar(), BorderLayout.SOUTH);
        return panel;
    }
    /** Создаёт кнопки выбора клетки. */
    private JPanel boardPanel() {
        JPanel board = new JPanel(new GridLayout(Game.SIZE, Game.SIZE, 3, 3));
        for (int i = 0; i < cells.length; i++) {
            final int index = i;
            cells[i] = button("", () -> select(index));
            board.add(cells[i]);
        }
        return board;
    }
    /** Создаёт панели состояния и приказов. */
    private JPanel actionPanel() {
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        for (JLabel stock : stocks) {
            stock.setAlignmentX(LEFT_ALIGNMENT);
            side.add(stock);
            side.add(Box.createVerticalStrut(8));
        }
        actions[0] = orderButton("Набрать воду  +4", Order.Kind.WATER);
        actions[1] = orderButton("Полить рис  −2 воды", Order.Kind.IRRIGATE);
        actions[2] = orderButton("Построить дом", Order.Kind.BUILD);
        actions[3] = orderButton("Освоить клетку", Order.Kind.CLAIM);
        JPanel controls = new JPanel(new GridLayout(0, 1, 0, 4));
        for (JButton action : actions) controls.add(action);
        controls.setAlignmentX(LEFT_ALIGNMENT);
        controls.setMaximumSize(new Dimension(Integer.MAX_VALUE, controls.getPreferredSize().height));
        side.add(controls);
        return side;
    }
    /** Группирует операции с партией. */
    private JPanel fileBar() {
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        tools.add(button("Новая партия", this::restart));
        tools.add(button("Сохранить…", () -> file(true)));
        tools.add(button("Загрузить…", () -> file(false)));
        tools.add(new JLabel("Клетка: владелец · расход крестьян"));
        return tools;
    }
    /** Создаёт вкладку графиков и легенду. */
    private JPanel chartTab() {
        JPanel panel = new JPanel(new BorderLayout());
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        toolbar.add(metric);
        toolbar.add(new JLabel("● Вы — сплошная       □ ИИ — штриховая"));
        metric.addActionListener(e -> chart.showMetric(game, metric.getSelectedIndex()));
        panel.add(toolbar, BorderLayout.NORTH);
        chart.setBackground(Color.WHITE);
        panel.add(chart, BorderLayout.CENTER);
        return panel;
    }
    /** Связывает кнопку с обработчиком. */
    private JButton button(String name, Runnable onClick) {
        JButton b = new JButton(name);
        b.addActionListener(e -> onClick.run());
        return b;
    }
    /** Показывает расчёт приказа при наведении на кнопку. */
    private JButton orderButton(String name, Order.Kind kind) {
        JButton button = button(name, () -> issue(game.previewOrder(kind, selected)));
        button.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent event) {
                hovered = kind;
                updateStock(Game.HUMAN);
            }
            @Override public void mouseExited(MouseEvent event) {
                if (hovered == kind) hovered = null;
                updateStock(Game.HUMAN);
            }
        });
        return button;
    }
    /** Выделяет клетку и показывает стоимость освоения. */
    private void select(int index) {
        selected = index;
        refresh();
        message(game.cellDetails(index), false);
    }
    /** Передаёт приказ модели и отображает результат. */
    private void issue(Order order) {
        try {
            game.play(order);
            String text = "День " + game.day() + ". Вы: " + order.label() + ". ИИ: " + game.lastAI().label() + ".";
            Journal.LOG.info(text);
            if (game.winner() != 0) text += game.winner() == Game.HUMAN ? " Вы победили!" : " Победил ИИ.";
            message(text, false);
            refresh();
        } catch (IllegalArgumentException ex) {
            Journal.LOG.warn(ex.getMessage());
            message(ex.getMessage(), true);
        }
    }
    /** Обновляет состояние игрового экрана. */
    private void refresh() {
        day.setText("День " + game.day() + "   |   Цель: " + Game.TARGET + " из 25");
        for (int i = 0; i < cells.length; i++) updateCell(i);
        for (int side = 1; side <= 2; side++) updateStock(side);
        for (JButton action : actions) action.setEnabled(game.winner() == 0);
        chart.showMetric(game, metric.getSelectedIndex());
    }
    /** Выводит владельца, стоимость и выделение участка. */
    private void updateCell(int i) {
        int side = game.owner(i);
        String label = side == Game.HUMAN ? "Вы" : side == Game.AI ? "ИИ" : "·";
        Game.Terrain terrain = Game.terrain(i);
        JButton b = cells[i];
        b.setText(label + "   " + game.cost(i) + (terrain.mark.isEmpty() ? "" : "   " + terrain.mark));
        b.setToolTipText(game.cellDetails(i));
        Color neutral = terrain == Game.Terrain.FERTILE ? new Color(249, 231, 173)
                : terrain == Game.Terrain.CROSSROADS ? new Color(220, 229, 243) : PAPER;
        b.setBackground(side == 0 ? neutral : side == Game.HUMAN ? GREEN : RUST);
        b.setForeground(side == 0 ? INK : Color.WHITE);
        b.setOpaque(true);
        b.setBorder(BorderFactory.createLineBorder(i == selected ? Color.BLACK : Color.LIGHT_GRAY,
                i == selected ? 3 : 1));
    }
    /** Показывает запасы и население стороны. */
    private void updateStock(int s) {
        JLabel label = stocks[s - 1];
        int day = game.day();
        Order order = s == Game.HUMAN && game.winner() == 0 ? game.previewOrder(hovered, selected) : null;
        Farm next = order == null ? null : game.forecast(order, s);
        String rice = "Рис " + game.value(day, s, 1);
        String people = "Крестьяне " + game.value(day, s, 2);
        String forecast = "";
        String detail = null;
        if (next != null) {
            rice += " (завтра " + next.rice + ")";
            people += " (<font color='#176747'>+" + next.born + "</font>";
            if (next.missed > 0) people += " · <font color='#a82e30'>" + next.missed + " не род.</font>";
            people += ")";
            forecast = "<br>Прогноз · " + order.label();
            detail = "Сбор: " + next.harvest + " · Риса на рождение: " + next.birthRice + " · Завтра крестьян: " + next.people;
        } else if (order != null) {
            forecast = "<br>Приказ пока недоступен";
            detail = game.problem(order, s);
        }
        label.setForeground(s == Game.HUMAN ? INK : RUST);
        label.setText("<html><b>" + (s == Game.HUMAN ? "Вы" : "ИИ") + " · " + game.land(s) + "/" + Game.TARGET
                + "</b><br>Вода " + game.value(day, s, 0) + " · Дома " + game.value(day, s, 3)
                + "<br>" + rice + "<br>" + people + forecast + "</html>");
        label.setToolTipText(detail);
    }
    /** Запрашивает подтверждение и начинает новую игру. */
    private void restart() {
        if (game.day() > 0 && JOptionPane.showConfirmDialog(this, "Начать партию заново?",
                "Новая партия", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        game = new Game();
        selected = -1;
        hovered = null;
        refresh();
        message("Начата новая партия.", false);
    }
    /** Открывает диалог обработки файла партии. */
    private void file(boolean save) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("Партия (*.rice)", "rice"));
        int result = save ? chooser.showSaveDialog(this) : chooser.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) return;
        File target = chooser.getSelectedFile();
        if (save && !target.getName().endsWith(".rice")) target = new File(target.getPath() + ".rice");
        try {
            if (save && !confirmReplace(target)) return;
            transfer(target, save);
            String end = game.winner() == 0 ? "" : game.winner() == 1 ? " Вы победили." : " Победил ИИ.";
            message((save ? "Сохранено: " : "Загружено: ") + target.getName() + "." + end, false);
            Journal.LOG.info(status.getText());
        } catch (IOException | SecurityException ex) {
            message("Ошибка файла: " + ex.getMessage(), true);
            Journal.LOG.warn("Ошибка файла", ex);
        }
    }
    /** Запрашивает согласие на замену сохранения. */
    private boolean confirmReplace(File target) {
        return !target.exists() || JOptionPane.showConfirmDialog(this, "Заменить существующий файл?",
                "Сохранение", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
    /** Читает или записывает выбранный файл. */
    private void transfer(File target, boolean save) throws IOException {
        if (save) {
            SaveFile.write(game, target.toPath());
        } else {
            game = SaveFile.read(target.toPath());
            selected = -1;
            hovered = null;
            refresh();
        }
    }
    /** Выводит сообщение в строке состояния. */
    private void message(String text, boolean error) {
        status.setForeground(error ? RUST : INK);
        status.setText(text);
    }
}
