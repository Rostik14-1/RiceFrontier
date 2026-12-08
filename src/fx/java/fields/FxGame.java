package fields;
import java.io.File;
import java.io.IOException;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
/** Окно JavaFX с картой и графиками. */
public final class FxGame extends Application {
    private Game game = new Game();
    private final Button[] cells = new Button[Game.SIZE * Game.SIZE];
    private final Label score = new Label();
    private final TextFlow player = new TextFlow();
    private final Label opponent = new Label();
    private final Label forecast = new Label();
    private final Label status = new Label("Выберите соседнюю клетку или хозяйственный приказ.");
    private final ComboBox<String> metrics = new ComboBox<>();
    private final LineChart<Number, Number> chart = new LineChart<>(new NumberAxis(), new NumberAxis());
    private final HBox orders = new HBox(8);
    private Stage stage;
    private int selected = -1;
    private Order.Kind hovered;
    /** Открывает окно JavaFX. */
    @Override public void start(Stage window) {
        stage = window;
        Tab map = new Tab("Карта и приказы", mapPane());
        Tab history = new Tab("Графики", historyPane());
        TabPane tabs = new TabPane(map, history);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox summary = new VBox(4, score, player, opponent, forecast);
        VBox root = new VBox(10, summary, tabs, status);
        root.setPadding(new Insets(14));
        VBox.setVgrow(tabs, Priority.ALWAYS);
        stage.setTitle("Властелин полей · JavaFX");
        stage.setScene(new Scene(root, 900, 620));
        refresh();
        stage.show();
    }
    /** Создаёт карту и элементы управления. */
    private VBox mapPane() {
        GridPane board = new GridPane();
        board.setHgap(4);
        board.setVgap(4);
        for (int i = 0; i < cells.length; i++) {
            final int cell = i;
            cells[i] = button("", () -> select(cell));
            cells[i].setMinSize(95, 52);
            cells[i].setTooltip(new Tooltip(game.cellDetails(i)));
            board.add(cells[i], i % Game.SIZE, i / Game.SIZE);
        }
        orders.getChildren().addAll(
                orderButton("Набрать воду", Order.Kind.WATER),
                orderButton("Полить рис", Order.Kind.IRRIGATE),
                orderButton("Построить дом", Order.Kind.BUILD),
                orderButton("Освоить клетку", Order.Kind.CLAIM));
        HBox files = new HBox(8, button("Новая партия", this::restart),
                button("Сохранить…", () -> file(true)), button("Загрузить…", () -> file(false)));
        Label legend = new Label("Р · плодородная (+1 к росту)     Ц · перекрёсток");
        VBox box = new VBox(8, legend, board, orders, files);
        box.setPadding(new Insets(12));
        return box;
    }
    /** Создаёт вкладку истории и переключатель показателей. */
    private VBox historyPane() {
        metrics.getItems().addAll(Game.METRICS);
        metrics.getSelectionModel().selectFirst();
        metrics.setOnAction(event -> drawHistory());
        chart.setAnimated(false);
        chart.getXAxis().setLabel("Завершённый день");
        VBox box = new VBox(6, metrics, chart);
        VBox.setVgrow(chart, Priority.ALWAYS);
        return box;
    }
    /** Привязывает действие к кнопке. */
    private Button button(String text, Runnable action) {
        Button control = new Button(text);
        control.setOnAction(event -> action.run());
        return control;
    }
    /** Показывает предварительный расчёт при наведении на приказ. */
    private Button orderButton(String text, Order.Kind kind) {
        Button control = button(text, () -> issue(game.previewOrder(kind, selected)));
        control.hoverProperty().addListener((property, before, now) -> {
            if (now) hovered = kind;
            else if (hovered == kind) hovered = null;
            updateForecast();
        });
        return control;
    }
    /** Выделяет целевой участок. */
    private void select(int index) {
        selected = index;
        refresh();
        status.setText(game.cellDetails(index));
    }
    /** Передаёт приказ модели и показывает ответ. */
    private void issue(Order order) {
        try {
            game.play(order);
            String result = "День " + game.day() + ". Вы: " + order.label() + ". ИИ: " + game.lastAI().label();
            Journal.LOG.info(result);
            status.setText(result);
            refresh();
        } catch (IllegalArgumentException ex) {
            status.setText(ex.getMessage());
            Journal.LOG.warn(ex.getMessage());
        }
    }
    /** Обновляет показатели и карту. */
    private void refresh() {
        score.setText("День " + game.day() + "   |   Цель: " + Game.TARGET + " клеток");
        opponent.setText(balance(Game.AI));
        for (int i = 0; i < cells.length; i++) {
            int side = game.owner(i);
            Game.Terrain terrain = Game.terrain(i);
            String mark = terrain.mark.isEmpty() ? "" : "   " + terrain.mark;
            cells[i].setText((side == 0 ? "·" : side == Game.HUMAN ? "Вы" : "ИИ") + "   " + game.cost(i) + mark);
            String neutral = terrain == Game.Terrain.FERTILE ? "#f9e7ad"
                    : terrain == Game.Terrain.CROSSROADS ? "#dce5f3" : "#f8f7ed";
            String color = side == 0 ? neutral : side == Game.HUMAN ? "#94c5ac" : "#edba9e";
            cells[i].setStyle("-fx-background-color:" + color + ";"
                    + (selected == i ? "-fx-border-color:black;" : ""));
        }
        orders.setDisable(game.winner() != 0);
        updateForecast();
        if (game.winner() != 0) status.setText(game.winner() == Game.HUMAN ? "Вы победили!" : "Победил ИИ.");
        drawHistory();
    }
    /** Показывает завтрашний запас и число рождений рядом с текущими ресурсами. */
    private void updateForecast() {
        int day = game.day();
        int side = Game.HUMAN;
        Order order = game.winner() == 0 ? game.previewOrder(hovered, selected) : null;
        Farm next = order == null ? null : game.forecast(order, side);
        String rice = "   Рис в запасе: " + game.value(day, side, 1);
        if (next != null) rice += " (завтра " + next.rice + ")";
        String summary = "Вы   Вода: " + game.value(day, side, 0) + "   Дома: " + game.value(day, side, 3)
                + "   Территории: " + game.land(side) + rice + "   Крестьяне: " + game.value(day, side, 2);
        player.getChildren().setAll(new Text(summary));
        if (next != null) {
            Text born = new Text("+" + next.born);
            born.setFill(Color.web("#176747"));
            player.getChildren().addAll(new Text(" ("), born);
            if (next.missed > 0) {
                Text missed = new Text(next.missed + " не род.");
                missed.setFill(Color.web("#a82e30"));
                player.getChildren().addAll(new Text(" · "), missed);
            }
            player.getChildren().add(new Text(")"));
            forecast.setText("Прогноз · " + order.label() + "   |   Сбор " + next.harvest
                    + "   |   Риса на рождение " + next.birthRice + "   |   Завтра крестьян " + next.people);
        } else {
            forecast.setText(order == null ? "" : game.problem(order, side));
        }
    }
    /** Составляет сводку показателей одной стороны. */
    private String balance(int side) {
        StringBuilder text = new StringBuilder(side == Game.HUMAN ? "Вы" : "ИИ");
        for (int m = 0; m <= 4; m++) {
            text.append("   ").append(Game.METRICS[m]).append(": ").append(game.value(game.day(), side, m));
        }
        return text.toString();
    }
    /** Строит ряды обеих сторон по дням. */
    private void drawHistory() {
        int metric = metrics.getSelectionModel().getSelectedIndex();
        chart.getData().clear();
        for (int side = Game.HUMAN; side <= Game.AI; side++) {
            XYChart.Series<Number, Number> series = new XYChart.Series<>();
            series.setName(side == Game.HUMAN ? "Вы" : "ИИ");
            for (int d = 0; d <= game.day(); d++) {
                series.getData().add(new XYChart.Data<>(d, game.value(d, side, metric)));
            }
            chart.getData().add(series);
        }
    }
    /** Подтверждает сброс и начинает новую игру. */
    private void restart() {
        if (game.day() != 0 && new Alert(Alert.AlertType.CONFIRMATION, "Начать новую партию?")
                .showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        game = new Game();
        selected = -1;
        hovered = null;
        status.setText("Начата новая партия.");
        refresh();
    }
    /** Читает или записывает выбранный файл партии. */
    private void file(boolean save) {
        FileChooser chooser = new FileChooser();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Партия (*.rice)", "*.rice"));
        if (save) chooser.setInitialFileName("party.rice");
        File target = save ? chooser.showSaveDialog(stage) : chooser.showOpenDialog(stage);
        if (target == null) return;
        try {
            if (save) SaveFile.write(game, target.toPath());
            else {
                game = SaveFile.read(target.toPath());
                selected = -1;
                hovered = null;
            }
            status.setText((save ? "Сохранено: " : "Загружено: ") + target.getName());
            refresh();
        } catch (IOException | SecurityException ex) {
            status.setText("Ошибка файла: " + ex.getMessage());
            Journal.LOG.warn("Ошибка файла", ex);
        }
    }
}
