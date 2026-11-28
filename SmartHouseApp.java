import javafx.animation.*;
import javafx.application.Application;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.*;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.scene.shape.*;
import javafx.stage.Stage;
import javafx.util.Duration;

import javafx.application.Platform;
import java.io.PrintWriter;
import java.net.InetSocketAddress;
import java.net.Socket;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Supplier;

/** Smart House: interface-only prototype for a Human-Machine Interface module. */
public class SmartHouseApp extends Application {
	
	
	
	
	
	  public static final String PHONE_IP = "192.168.1.7"; // change to your phone's IP
	  public static final int PHONE_PORT = 5000;
	
	
	
	
	
	
	
	

    // ---------- Icons (SVG paths on a 24x24 grid) ----------
    static final String HOME = "M3 11L12 3L21 11H19V21H14V15H10V21H5V11Z";
    static final String ROOMS = "M3 3h8v8H3z M13 3h8v8h-8z M3 13h8v8H3z M13 13h8v8h-8z";
    static final String SHIELD = "M12 2L20 5V11C20 16.5 16.5 20.5 12 22C7.5 20.5 4 16.5 4 11V5Z";
    static final String CAMERA = "M3 6h12v4l6-4v12l-6-4v4H3z";
    static final String BOLT = "M13 2L4 14H11L10 22L20 9H13Z";
    static final String SETTINGS = "M3 5h10v2H3z M17 5h4v2h-4z M14 3h2v6h-2z M3 11h4v2H3z M11 11h10v2H11z "
            + "M8 9h2v6H8z M3 17h12v2H3z M19 17h2v2h-2z M16 15h2v6h-2z";
    static final String BELL = "M12 2a2 2 0 0 1 2 2v.3c3 .9 5 3.5 5 6.7V16l2 2v1H3v-1l2-2v-5c0-3.2 2-5.8 5-6.7V4"
            + "a2 2 0 0 1 2-2z M10 20h4a2 2 0 0 1-4 0z";
    static final String BULB = "M12 2a7 7 0 0 0-4 12.7V17h8v-2.3A7 7 0 0 0 12 2z M9 18h6v2H9z M10 21h4v1h-4z";
    static final String THERMO = "M10 4a2 2 0 0 1 4 0v9.5a4.5 4.5 0 1 1-4 0z";
    static final String LOCK = "M6 10V8a6 6 0 0 1 12 0v2h1v12H5V10z M8 10h8V8a4 4 0 0 0-8 0z";
    static final String UNLOCK = "M5 10h11V8a4 4 0 0 0-8 0H6a6 6 0 0 1 12 0v2h1v12H5z";
    static final String WARNING = "M12 2L23 21H1Z M11 9h2v6h-2z M11 17h2v2h-2z";
    static final String CHECK = "M3 12l3-3 4 4 8-8 3 3-11 11z";
    static final String SUN = "M12 7a5 5 0 1 1 0 10a5 5 0 1 1 0-10z M11 1h2v4h-2z M11 19h2v4h-2z "
            + "M1 11h4v2H1z M19 11h4v2h-4z";
    static final String MOON = "M21 14.5A9 9 0 1 1 9.5 3a7.5 7.5 0 0 0 11.5 11.5z";
    static final String AWAY = "M3 3h10v4h-2V5H5v14h6v-2h2v4H3z M15 7l6 5-6 5v-4H8v-2h7z";
    static final String MOVIE = "M3 9h18v12H3z M3 3h18v4H3z";

    // ---------- Shared state (one source of truth, so all pages stay in sync) ----------
    final Room living = new Room("Living Room", true, 70);
    final Room bedroom = new Room("Bedroom", false, 40);
    final Room kitchen = new Room("Kitchen", true, 90);

    final BooleanProperty tv = bool(false), livingAc = bool(true), bedAc = bool(false);
    final BooleanProperty fan = bool(false), wake = bool(true), oven = bool(false), smoke = bool(false);
    final IntegerProperty curtain = num(60), livingTarget = num(23), bedTarget = num(22);
    final IntegerProperty ovenTemp = num(180), fridgeTemp = num(4);
    final StringProperty wakeTime = new SimpleStringProperty("07:00");

    final BooleanProperty armed = bool(true), locked = bool(true), alarmActive = bool(false);
    final BooleanProperty dark = bool(true), celsius = bool(true);
    final BooleanProperty notifySecurity = bool(true), notifyDoor = bool(true), notifyEnergy = bool(true);
    final StringProperty userName = new SimpleStringProperty("Student");
    final StringProperty clock = new SimpleStringProperty("");
    final StringProperty doorStatus = new SimpleStringProperty("No visitor at the door");
    final ObservableList<String> alerts = FXCollections.observableArrayList();

    // ---------- UI references ----------
    private Stage stage;
    private String cssUrl;
    private final StackPane root = new StackPane();
    private final BorderPane shell = new BorderPane();
    private final StackPane content = new StackPane();
    private final Label pageTitle = new Label();
    private final Map<String, Node> pages = new LinkedHashMap<>();
    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final Label toastLabel = new Label();
    private final PauseTransition toastTimer = new PauseTransition(Duration.seconds(3));
    private final HBox undoBar = new HBox(12);
    private final Label undoLabel = new Label();
    private final PauseTransition undoTimer = new PauseTransition(Duration.seconds(12));
    private List<Property<?>> sceneProps;
    private List<Object> snapshot;
    private VBox alertPanel;
    private StackPane fullscreenLayer;
    private Node focusBeforeFullscreen;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) throws IOException {
        this.stage = stage;
        cssUrl = createStylesheet();
        sceneProps = Arrays.asList(living.light, living.brightness, bedroom.light, bedroom.brightness,
                kitchen.light, kitchen.brightness, tv, livingAc, bedAc, fan, wake, oven, curtain,
                armed, locked);

        pages.put("Home", scroll(homePage()));
        pages.put("Rooms", scroll(roomsPage()));
        pages.put("Security", scroll(securityPage()));
        pages.put("Cameras", scroll(camerasPage()));
        pages.put("Energy", scroll(energyPage()));
        pages.put("Settings", scroll(settingsPage()));

        VBox center = new VBox(alarmBanner(), topBar(), content);
        VBox.setVgrow(content, Priority.ALWAYS);
        shell.setLeft(sidebar());
        shell.setCenter(center);

        root.getStyleClass().addAll("app", "dark");
        root.getChildren().addAll(shell, alarmFrame(), feedbackLayer(), alertPanel(), fullscreenLayer());
        dark.addListener((o, was, is) -> applyTheme(root));

        Scene scene = new Scene(root, 1200, 750);
        scene.getStylesheets().add(cssUrl);
        installKeyboard(scene);

        startClock();
        addAlert(true, "Welcome. All sample devices are ready.");
        showPage("Home");

        stage.setTitle("Smart House");
        stage.setMinWidth(1000);
        stage.setMinHeight(650);
        stage.setScene(scene);
        stage.show();
    }

    // =====================================================================
    // Main frame
    // =====================================================================
    private Node sidebar() {
        VBox box = new VBox(8);
        box.getStyleClass().add("sidebar");
        box.setMinWidth(200);
        box.setPrefWidth(200);
        Label brand = label("Smart House", "brand");
        brand.setGraphic(icon(HOME, 1.1));
        brand.setPadding(new Insets(4, 8, 16, 8));
        box.getChildren().add(brand);

        String[] names = {"Home", "Rooms", "Security", "Cameras", "Energy", "Settings"};
        String[] icons = {HOME, ROOMS, SHIELD, CAMERA, BOLT, SETTINGS};
        for (int i = 0; i < names.length; i++) {
            final String name = names[i];
            Button b = button(name, icons[i], () -> showPage(name), "nav");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setAlignment(Pos.CENTER_LEFT);
            tip(b, "Open " + name + " (Ctrl+" + (i + 1) + ")");
            navButtons.put(name, b);
            box.getChildren().add(b);
        }
        return box;
    }

    private Node topBar() {
        pageTitle.getStyleClass().add("page-title");
        Label time = bound(clock::get, clock);
        time.getStyleClass().add("clock");

        Button bell = button("", BELL, () -> {
            alertPanel.setVisible(!alertPanel.isVisible());
            if (alertPanel.isVisible()) alertPanel.toFront();
        });
        bell.textProperty().bind(Bindings.createStringBinding(() -> "Alerts (" + alerts.size() + ")", alerts));
        tip(bell, "Show or hide notifications");

        ToggleSwitch theme = new ToggleSwitch("Dark mode", dark, "Dark", "Light");
        theme.setOnAction(e -> toast(dark.get() ? "Dark mode enabled" : "Light mode enabled"));
        tip(theme, "Switch between dark and light mode");

        HBox bar = new HBox(16, pageTitle, spacer(), time, bell, theme);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(16, 24, 12, 24));
        return bar;
    }

    private void showPage(String name) {
        Node page = pages.get(name);
        pageTitle.setText(name);
        content.getChildren().setAll(page);
        alertPanel.setVisible(false);
        // Highlight uses a symbol and bold text as well as color.
        navButtons.forEach((key, b) -> {
            b.getStyleClass().remove("active");
            b.setText(key);
        });
        navButtons.get(name).getStyleClass().add("active");
        navButtons.get(name).setText(name + "  ◀");
        fade(page);
    }

    private void startClock() {
        DateTimeFormatter format = DateTimeFormatter.ofPattern("HH:mm:ss");
        clock.set(LocalTime.now().format(format));
        Timeline timer = new Timeline(new KeyFrame(Duration.seconds(1),
                e -> clock.set(LocalTime.now().format(format))));
        timer.setCycleCount(Animation.INDEFINITE);
        timer.play();
    }

    private void installKeyboard(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER && scene.getFocusOwner() instanceof ButtonBase) {
                ((ButtonBase) scene.getFocusOwner()).fire();
                e.consume();
            } else if (e.getCode() == KeyCode.ESCAPE) {
                if (fullscreenLayer.isVisible()) closeFullscreen();
                alertPanel.setVisible(false);
            } else if (e.isControlDown() && !fullscreenLayer.isVisible()) {
                KeyCode[] keys = {KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3,
                        KeyCode.DIGIT4, KeyCode.DIGIT5, KeyCode.DIGIT6};
                int index = Arrays.asList(keys).indexOf(e.getCode());
                if (index >= 0) showPage(new ArrayList<>(pages.keySet()).get(index));
            }
        });
    }

    // =====================================================================
    // Feedback: toast, undo, notifications, dialogs, alarm
    // =====================================================================
    private Node feedbackLayer() {
        toastLabel.getStyleClass().add("toast");
        toastLabel.setVisible(false);
        toastTimer.setOnFinished(e -> toastLabel.setVisible(false));

        Button undo = button("Undo", null, this::undoScene, "primary");
        Button dismiss = button("Dismiss", null, () -> undoBar.setVisible(false));
        undoBar.getChildren().addAll(undoLabel, undo, dismiss);
        undoBar.getStyleClass().add("toast");
        undoBar.setAlignment(Pos.CENTER_LEFT);
        undoBar.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        undoBar.setVisible(false);
        undoTimer.setOnFinished(e -> undoBar.setVisible(false));
        // Pause the countdown while the pointer is over the bar.
        undoBar.setOnMouseEntered(e -> undoTimer.pause());
        undoBar.setOnMouseExited(e -> undoTimer.play());

        VBox layer = new VBox(8, toastLabel, undoBar);
        layer.setAlignment(Pos.BOTTOM_CENTER);
        layer.setPadding(new Insets(0, 0, 20, 200));
        layer.setPickOnBounds(false);
        return layer;
    }

    private void toast(String message) {
        toastLabel.setText(message);
        toastLabel.setVisible(true);
        fade(toastLabel);
        toastTimer.playFromStart();
    }

    private Node alertPanel() {
        VBox items = new VBox(8);
        Runnable refresh = () -> {
            items.getChildren().clear();
            if (alerts.isEmpty()) items.getChildren().add(label("No notifications", "muted"));
            for (String text : alerts) items.getChildren().add(label(text, "alert-item"));
        };
        alerts.addListener((ListChangeListener<String>) c -> refresh.run());
        refresh.run();

        ScrollPane list = scroll(items);
        list.setPrefHeight(260);
        HBox actions = new HBox(8,
                button("Clear all", null, () -> {
                    alerts.clear();
                    toast("Notifications cleared");
                }),
                button("Close", null, () -> alertPanel.setVisible(false)));
        alertPanel = card("Notifications", list, actions);
        alertPanel.getStyleClass().add("floating");
        alertPanel.setMaxSize(360, Region.USE_PREF_SIZE);
        alertPanel.setVisible(false);
        StackPane.setAlignment(alertPanel, Pos.TOP_RIGHT);
        StackPane.setMargin(alertPanel, new Insets(76, 24, 0, 0));
        return alertPanel;
    }

    private void addAlert(boolean enabled, String message) {
        if (!enabled) return;
        alerts.add(0, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + "  " + message);
        if (alerts.size() > 20) alerts.remove(20, alerts.size());
    }

    /** Themed confirmation dialog. Cancel is the safe default. */
    private boolean confirm(String title, String message, String actionText) {
        ButtonType yes = new ButtonType(actionText, ButtonBar.ButtonData.OK_DONE);
        Alert dialog = new Alert(Alert.AlertType.CONFIRMATION, message, yes, ButtonType.CANCEL);
        dialog.initOwner(stage);
        dialog.setTitle("Confirm action");
        dialog.setHeaderText(title);
        dialog.setGraphic(icon(WARNING, 1.8));
        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().add(cssUrl);
        pane.getStyleClass().add("app");
        applyTheme(pane);
        ((Button) pane.lookupButton(yes)).setDefaultButton(false);
        ((Button) pane.lookupButton(ButtonType.CANCEL)).setDefaultButton(true);
        pane.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER && pane.getScene().getFocusOwner() instanceof Button) {
                ((Button) pane.getScene().getFocusOwner()).fire();
                e.consume();
            }
        });
        return dialog.showAndWait().orElse(ButtonType.CANCEL) == yes;
    }

    private void applyTheme(Node node) {
        node.getStyleClass().removeAll("dark", "light");
        node.getStyleClass().add(dark.get() ? "dark" : "light");
    }

    private Node alarmBanner() {
        Label text = label("ALARM ACTIVE: test alarm (visual simulation)", "alarm-text");
        text.setGraphic(icon(WARNING, 1.3));

        Button stop = button("Stop alarm", null, () -> {
            alarmActive.set(false);
            toast("Alarm stopped");
            addAlert(notifySecurity.get(), "Test alarm stopped");
        });

        Button send = button("Send to phone", null, this::sendAlarmToPhone);

        HBox banner = new HBox(16, text, spacer(), send, stop);
        banner.getStyleClass().add("alarm-banner");
        banner.setAlignment(Pos.CENTER_LEFT);
        banner.visibleProperty().bind(alarmActive);
        banner.managedProperty().bind(alarmActive);
        pulseWhileAlarm(text);
        return banner;
    }

    private void sendAlarmToPhone() {
        Thread thread = new Thread(() -> {
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(PHONE_IP, PHONE_PORT), 3000);

                PrintWriter out = new PrintWriter(socket.getOutputStream(), true, StandardCharsets.UTF_8);
                out.println("ALARM");

                if (out.checkError()) {
                    throw new IOException("Could not write the message");
                }
                Platform.runLater(() -> toast("ALARM sent"));
            } catch (IOException e) {
                Platform.runLater(() -> toast("Send failed: " + e.getMessage()));
            }
        });
        thread.setDaemon(true);
        thread.start();
    }

    private Node alarmFrame() {
        Region frame = new Region();
        frame.getStyleClass().add("alarm-frame");
        frame.setMouseTransparent(true);
        frame.visibleProperty().bind(alarmActive);
        pulseWhileAlarm(frame);
        return frame;
    }

    // Slow pulse (under 1 flash per second) to avoid uncomfortable flashing.
    private void pulseWhileAlarm(Node node) {
        FadeTransition pulse = new FadeTransition(Duration.millis(700), node);
        pulse.setFromValue(1);
        pulse.setToValue(0.45);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        alarmActive.addListener((o, was, is) -> {
            if (is) {
                pulse.playFromStart();
            } else {
                pulse.stop();
                node.setOpacity(1);
            }
        });
    }

    // =====================================================================
    // Home page and scenes
    // =====================================================================
    private Node homePage() {
        Label welcome = bound(() -> "Welcome home, " + userName.get() + "!", userName);
        welcome.getStyleClass().add("welcome");

        Supplier<String> lightText = () -> {
            int count = (living.light.get() ? 1 : 0) + (bedroom.light.get() ? 1 : 0)
                    + (kitchen.light.get() ? 1 : 0);
            return count + " of 3 on";
        };
        HBox summary = new HBox(16,
                summaryCard("Lights", BULB, "Rooms",
                        bound(lightText, living.light, bedroom.light, kitchen.light)),
                summaryCard("Temperature", THERMO, "Settings",
                        bound(() -> temp(23.5), celsius)),
                summaryCard("Security", SHIELD, "Security",
                        bound(() -> (armed.get() ? "✓ Armed" : "! Disarmed") + "\n"
                                + (locked.get() ? "Door locked" : "Door unlocked"), armed, locked)),
                summaryCard("Energy", BOLT, "Energy",
                        bound(() -> "14.8 kWh today\n" + load() + " W now", living.light, bedroom.light,
                                kitchen.light, living.brightness, bedroom.brightness, kitchen.brightness,
                                tv, livingAc, bedAc, fan, oven)));

        HBox scenes = new HBox(12,
                sceneButton("Morning", SUN, "Lights on, curtains open, wake-up alarm off"),
                sceneButton("Away", AWAY, "Devices off, curtains closed, door locked, system armed"),
                sceneButton("Night", MOON, "Dim bedroom light, alarm set, door locked, system armed"),
                sceneButton("Movie", MOVIE, "Dim living room, TV on, curtains closed"));

        return page(welcome, summary,
                card("Quick scenes", label("One click changes several devices. You can undo it.", "muted"),
                        scenes));
    }

    private Node summaryCard(String title, String path, String target, Label value) {
        value.getStyleClass().add("value");
        VBox body = new VBox(10, icon(path, 1.5), label(title, "muted"), value);
        Button card = button("", null, () -> showPage(target), "summary");
        card.setGraphic(body);
        card.setMinWidth(0);
        card.setPrefSize(180, 165);
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        card.accessibleTextProperty().bind(Bindings.concat(title, ": ", value.textProperty()));
        tip(card, "Open " + target);
        return card;
    }

    private Button sceneButton(String name, String path, String help) {
        Button b = button(name, path, () -> applyScene(name), "scene");
        b.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(b, Priority.ALWAYS);
        tip(b, help);
        return b;
    }

    private void applyScene(String name) {
        snapshot = new ArrayList<>();
        for (Property<?> p : sceneProps) snapshot.add(p.getValue());

        if (name.equals("Morning")) {
            living.set(true, 60);
            bedroom.set(true, 70);
            kitchen.set(true, 100);
            curtain.set(100);
            tv.set(false);
            fan.set(false);
            wake.set(false);
        } else if (name.equals("Away")) {
            living.light.set(false);
            bedroom.light.set(false);
            kitchen.light.set(false);
            for (BooleanProperty p : Arrays.asList(tv, livingAc, bedAc, fan, oven)) p.set(false);
            curtain.set(0);
            locked.set(true);
            armed.set(true);
        } else if (name.equals("Night")) {
            living.light.set(false);
            kitchen.light.set(false);
            bedroom.set(true, 10);
            tv.set(false);
            oven.set(false);
            curtain.set(0);
            wake.set(true);
            locked.set(true);
            armed.set(true);
        } else {
            living.set(true, 15);
            bedroom.light.set(false);
            kitchen.light.set(false);
            tv.set(true);
            curtain.set(0);
        }
        undoLabel.setText(name + " scene applied");
        undoBar.setVisible(true);
        fade(undoBar);
        undoTimer.playFromStart();
        addAlert(notifySecurity.get() && (name.equals("Away") || name.equals("Night")),
                name + " scene: system armed and door locked");
    }

    @SuppressWarnings("unchecked")
    private void undoScene() {
        undoTimer.stop();
        boolean wouldDisarm = armed.get() && !(Boolean) snapshot.get(sceneProps.indexOf(armed));
        boolean wouldUnlock = locked.get() && !(Boolean) snapshot.get(sceneProps.indexOf(locked));
        if ((wouldDisarm || wouldUnlock) && !confirm("Undo this scene?",
                "Undo will " + (wouldDisarm ? "disarm the system" : "")
                        + (wouldDisarm && wouldUnlock ? " and " : "")
                        + (wouldUnlock ? "unlock the front door" : "") + ".", "Undo scene")) {
            undoTimer.playFromStart();
            return;
        }
        for (int i = 0; i < sceneProps.size(); i++) {
            ((Property<Object>) sceneProps.get(i)).setValue(snapshot.get(i));
        }
        undoBar.setVisible(false);
        toast("Scene undone. Previous settings restored.");
    }

    // =====================================================================
    // Rooms page
    // =====================================================================
    private Node roomsPage() {
        TabPane tabs = new TabPane();
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Label curtainText = bound(() -> curtain.get() == 0 ? "Curtains: Closed"
                : "Curtains: " + curtain.get() + "% open", curtain);
        tabs.getTabs().add(tab("Living Room", grid(
                lightCard(living),
                deviceCard("Television", "TV", tv),
                climateCard("Living Room AC", livingAc, livingTarget),
                card("Curtains", curtainText,
                        slider("Curtain opening", curtain, 0, 100, 10)))));

        ComboBox<String> times = new ComboBox<>(FXCollections.observableArrayList(
                "05:30", "06:00", "06:30", "07:00", "07:30", "08:00", "08:30", "09:00"));
        times.valueProperty().bindBidirectional(wakeTime);
        times.setAccessibleText("Wake-up time");
        times.setOnAction(e -> toast("Wake-up time set to " + wakeTime.get()));
        VBox wakeCard = deviceCard("Wake-up alarm", "Wake-up alarm", wake);
        wakeCard.getChildren().addAll(
                bound(() -> wake.get() ? "Rings at " + wakeTime.get() : "No alarm scheduled",
                        wake, wakeTime), times);
        tabs.getTabs().add(tab("Bedroom", grid(
                lightCard(bedroom),
                climateCard("Bedroom AC", bedAc, bedTarget),
                deviceCard("Fan", "Fan", fan),
                wakeCard)));

        VBox ovenCard = deviceCard("Oven", "Oven", oven);
        ovenCard.getChildren().addAll(
                bound(() -> "Oven temperature: " + temp(ovenTemp.get()), ovenTemp, celsius),
                slider("Oven temperature", ovenTemp, 100, 250, 5));
        oven.addListener((o, was, is) -> addAlert(is && notifyEnergy.get(),
                "Oven is on: high energy use"));

        Label smokeText = bound(() -> smoke.get() ? "SMOKE DETECTED (simulation)"
                : "No smoke detected", smoke);
        smokeText.getStyleClass().add("value");
        smokeText.setGraphic(stateIcon(smoke, WARNING, CHECK));
        Button smokeButton = button("", null, () -> {
            smoke.set(!smoke.get());
            toast(smoke.get() ? "Smoke simulation started" : "Smoke simulation cleared");
            addAlert(smoke.get() && notifySecurity.get(), "Kitchen smoke detected (simulation)");
        });
        smokeButton.textProperty().bind(Bindings.when(smoke).then("Clear simulation")
                .otherwise("Simulate smoke"));

        tabs.getTabs().add(tab("Kitchen", grid(
                lightCard(kitchen),
                ovenCard,
                card("Fridge", bound(() -> "Fridge temperature: " + temp(fridgeTemp.get()),
                        fridgeTemp, celsius), slider("Fridge temperature", fridgeTemp, 1, 8, 1)),
                card("Smoke sensor", smokeText, smokeButton))));

        VBox box = page(tabs);
        return box;
    }

    private Tab tab(String name, Node body) {
        VBox wrapper = new VBox(body);
        wrapper.setPadding(new Insets(16, 0, 0, 0));
        return new Tab(name, wrapper);
    }

    private VBox lightCard(Room room) {
        VBox card = deviceCard("Light", room.name + " light", room.light);
        Slider level = slider(room.name + " brightness", room.brightness, 0, 100, 5);
        level.disableProperty().bind(room.light.not());
        card.getChildren().addAll(bound(() -> room.light.get()
                ? "Brightness: " + room.brightness.get() + "%"
                : "Brightness: turn the light on to adjust", room.light, room.brightness), level);
        return card;
    }

    private VBox climateCard(String name, BooleanProperty power, IntegerProperty target) {
        VBox card = deviceCard(name, name, power);
        Slider level = slider(name + " target temperature", target, 16, 30, 1);
        level.disableProperty().bind(power.not());
        card.getChildren().addAll(bound(() -> "Target: " + temp(target.get()), target, celsius), level);
        return card;
    }

    private VBox deviceCard(String title, String deviceName, BooleanProperty state) {
        ToggleSwitch control = new ToggleSwitch(deviceName, state, "On", "Off");
        control.setOnAction(e -> toast(deviceName + " turned " + (state.get() ? "on" : "off")));
        SVGPath mark = svg(BULB);
        if (!title.equals("Light")) mark.setContent(BOLT);
        mark.opacityProperty().bind(Bindings.when(state).then(1.0).otherwise(0.3));
        HBox line = new HBox(12, wrap(mark, 1.3), label("Power", "muted"), spacer(), control);
        line.setAlignment(Pos.CENTER_LEFT);
        return card(title, line);
    }

    // =====================================================================
    // Security page
    // =====================================================================
    private Node securityPage() {
        Label armText = bound(() -> armed.get() ? "System armed" : "System disarmed", armed);
        armText.getStyleClass().add("value");
        armText.setGraphic(stateIcon(armed, SHIELD, WARNING));
        Button armButton = button("", SHIELD, () -> {
            if (armed.get() && !confirm("Disarm the security system?",
                    "Your home will no longer be monitored.", "Disarm")) {
                toast("Cancelled. System is still armed.");
                return;
            }
            armed.set(!armed.get());
            String message = armed.get() ? "System armed" : "System disarmed";
            toast(message);
            addAlert(notifySecurity.get(), message);
        }, "primary");
        armButton.textProperty().bind(Bindings.when(armed).then("Disarm system").otherwise("Arm system"));

        Label lockText = bound(() -> locked.get() ? "Front door locked" : "Front door unlocked", locked);
        lockText.getStyleClass().add("value");
        lockText.setGraphic(stateIcon(locked, LOCK, UNLOCK));
        Button lockButton = button("", LOCK, () -> {
            if (locked.get() && !confirm("Unlock the front door?",
                    "Anyone will be able to open the door.", "Unlock door")) {
                toast("Cancelled. Door is still locked.");
                return;
            }
            locked.set(!locked.get());
            String message = locked.get() ? "Front door locked" : "Front door unlocked";
            toast(message);
            addAlert(notifySecurity.get(), message);
        }, "primary");
        lockButton.textProperty().bind(Bindings.when(locked).then("Unlock door").otherwise("Lock door"));

        StackPane door = feed("Front door", 190);
        Label visitor = bound(doorStatus::get, doorStatus);
        HBox bellActions = new HBox(8,
                button("Simulate doorbell", BELL, () -> {
                    doorStatus.set("Visitor at the door (rang at " + clock.get() + ")");
                    toast("Doorbell rang");
                    addAlert(notifyDoor.get(), "Someone rang the doorbell");
                }),
                button("Dismiss visitor", null, () -> {
                    doorStatus.set("No visitor at the door");
                    toast("Visitor notice dismissed");
                }));

        Button test = button("Test alarm", WARNING, () -> {
            alarmActive.set(true);
            toast("Test alarm started");
            addAlert(notifySecurity.get(), "Test alarm started");
        }, "danger");
        test.disableProperty().bind(alarmActive);

        return page(grid(
                card("Alarm system", armText, armButton),
                card("Front door", lockText, lockButton),
                card("Doorbell preview", door, visitor, bellActions),
                card("Alarm test", label("Shows a visual alert on every page until you stop it.",
                        "muted"), test)));
    }

    // =====================================================================
    // Cameras page and fullscreen view
    // =====================================================================
    private Node camerasPage() {
        HBox row = new HBox(16);
        for (String name : new String[]{"Living Room", "Bedroom", "Kitchen"}) {
            Button open = button("Fullscreen", CAMERA, () -> openFullscreen(name));
            tip(open, "View the " + name + " camera fullscreen (Esc to close)");
            VBox card = card(name, feed(name, 230), open);
            card.setMinWidth(0);
            card.setPrefWidth(260);
            HBox.setHgrow(card, Priority.ALWAYS);
            row.getChildren().add(card);
        }
        return page(label("Placeholder feeds: sample graphics, no real cameras connected.", "muted"), row);
    }

    /** Draws a placeholder camera picture using only shapes. */
    private StackPane feed(String name, double height) {
        StackPane pane = new StackPane();
        pane.getStyleClass().add("feed");
        pane.setMinSize(0, height);
        pane.setPrefHeight(height);

        Rectangle sofa = new Rectangle(110, 38);
        sofa.getStyleClass().add("feed-shape");
        sofa.setArcWidth(14);
        sofa.setArcHeight(14);
        Rectangle frame = new Rectangle(54, 70);
        frame.getStyleClass().add("feed-shape");
        Circle lamp = new Circle(12);
        lamp.getStyleClass().add("feed-shape");
        HBox furniture = new HBox(18, frame, sofa, lamp);
        furniture.setAlignment(Pos.BOTTOM_CENTER);
        furniture.setPadding(new Insets(0, 0, 38, 0));

        Label live = label("● LIVE (sample)", "feed-live");
        Label caption = bound(() -> name + "  |  " + clock.get(), clock);
        caption.getStyleClass().add("feed-caption");
        StackPane.setAlignment(live, Pos.TOP_LEFT);
        StackPane.setAlignment(caption, Pos.BOTTOM_LEFT);
        StackPane.setMargin(live, new Insets(10));
        StackPane.setMargin(caption, new Insets(10));
        pane.getChildren().addAll(furniture, live, caption);
        return pane;
    }

    private Node fullscreenLayer() {
        fullscreenLayer = new StackPane();
        fullscreenLayer.getStyleClass().add("fullscreen");
        fullscreenLayer.setVisible(false);
        return fullscreenLayer;
    }

    private void openFullscreen(String name) {
        focusBeforeFullscreen = stage.getScene().getFocusOwner();
        Button close = button("Close fullscreen (Esc)", null, this::closeFullscreen, "primary");
        StackPane view = feed(name, 400);
        VBox box = new VBox(16, view, close);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(24));
        VBox.setVgrow(view, Priority.ALWAYS);
        fullscreenLayer.getChildren().setAll(box);
        fullscreenLayer.setVisible(true);
        fullscreenLayer.toFront();
        shell.setDisable(true);
        alertPanel.setVisible(false);
        close.requestFocus();
        fade(fullscreenLayer);
    }

    private void closeFullscreen() {
        fullscreenLayer.setVisible(false);
        fullscreenLayer.getChildren().clear();
        shell.setDisable(false);
        if (focusBeforeFullscreen != null) focusBeforeFullscreen.requestFocus();
    }

    // =====================================================================
    // Energy page
    // =====================================================================
    private Node energyPage() {
        AreaChart<String, Number> daily = new AreaChart<>(new CategoryAxis(), new NumberAxis());
        fillChart(daily, new String[]{"00h", "03h", "06h", "09h", "12h", "15h", "18h", "21h"},
                new double[]{0.8, 0.6, 1.4, 1.9, 1.7, 2.1, 3.6, 2.7});
        BarChart<String, Number> weekly = new BarChart<>(new CategoryAxis(), new NumberAxis());
        fillChart(weekly, new String[]{"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"},
                new double[]{13.2, 14.1, 12.8, 15.0, 14.8, 17.3, 16.4});

        VBox day = card("Daily usage (kWh)", daily, label("Total 14.8 kWh. Peak at 18h: 3.6 kWh", "muted"));
        VBox week = card("Weekly usage (kWh)", weekly,
                label("Total 103.6 kWh. Highest: Saturday, 17.3 kWh", "muted"));
        HBox charts = new HBox(16, day, week);
        for (VBox c : Arrays.asList(day, week)) {
            c.setMinWidth(0);
            c.setPrefWidth(400);
            HBox.setHgrow(c, Priority.ALWAYS);
        }
        return page(label("Sample data", "muted"), charts,
                card("Usage per room today",
                        usageRow("Living Room", 6.1),
                        usageRow("Kitchen", 5.9),
                        usageRow("Bedroom", 2.8)));
    }

    private void fillChart(XYChart<String, Number> chart, String[] names, double[] values) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (int i = 0; i < names.length; i++) {
            series.getData().add(new XYChart.Data<>(names[i], values[i]));
        }
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.setPrefHeight(270);
        chart.getData().add(series);
        for (XYChart.Data<String, Number> d : series.getData()) {
            if (d.getNode() != null) {
                Tooltip.install(d.getNode(), new Tooltip(d.getXValue() + ": " + d.getYValue() + " kWh"));
            }
        }
    }

    private Node usageRow(String room, double kwh) {
        Label name = label(room, "body");
        name.setMinWidth(110);
        ProgressBar bar = new ProgressBar(kwh / 14.8);
        bar.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(bar, Priority.ALWAYS);
        Label value = label(String.format(Locale.US, "%.1f kWh (%.0f%%)", kwh, kwh / 14.8 * 100), "body");
        value.setMinWidth(140);
        HBox row = new HBox(12, name, bar, value);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMinHeight(40);
        return row;
    }

    // =====================================================================
    // Settings page
    // =====================================================================
    private Node settingsPage() {
        TextField name = new TextField(userName.get());
        name.setAccessibleText("User name");
        name.setMinHeight(40);
        Runnable save = () -> {
            String value = name.getText().trim();
            if (value.isEmpty() || value.length() > 20) {
                toast("Not saved: enter a name of 1 to 20 characters");
                return;
            }
            userName.set(value);
            toast("Name updated to " + value);
        };
        name.setOnAction(e -> save.run());

        return page(grid(
                card("Theme", choice(dark, "Dark mode", "Light mode", "Theme")),
                card("Temperature unit", choice(celsius, "Celsius (°C)", "Fahrenheit (°F)",
                        "Temperature unit")),
                card("Notifications",
                        check("Security alerts", notifySecurity),
                        check("Doorbell alerts", notifyDoor),
                        check("Energy alerts", notifyEnergy)),
                card("User name", label("Shown on the Home page (not saved after closing)", "muted"),
                        name, button("Save name", CHECK, save, "primary"))));
    }

    private Node choice(BooleanProperty state, String yesText, String noText, String title) {
        ToggleGroup group = new ToggleGroup();
        RadioButton yes = new RadioButton(yesText);
        RadioButton no = new RadioButton(noText);
        for (RadioButton r : Arrays.asList(yes, no)) {
            r.setToggleGroup(group);
            r.setMinHeight(40);
        }
        group.selectToggle(state.get() ? yes : no);
        state.addListener((o, was, is) -> group.selectToggle(is ? yes : no));
        yes.setOnAction(e -> {
            yes.setSelected(true);
            state.set(true);
            toast(title + ": " + yesText);
        });
        no.setOnAction(e -> {
            no.setSelected(true);
            state.set(false);
            toast(title + ": " + noText);
        });
        return new VBox(4, yes, no);
    }

    private CheckBox check(String text, BooleanProperty state) {
        CheckBox box = new CheckBox(text);
        box.setMinHeight(40);
        box.selectedProperty().bindBidirectional(state);
        box.setOnAction(e -> toast(text + (state.get() ? " enabled" : " disabled")));
        return box;
    }

    // =====================================================================
    // Reusable components
    // =====================================================================
    private VBox page(Node... nodes) {
        VBox box = new VBox(16, nodes);
        box.setPadding(new Insets(8, 24, 90, 24));
        return box;
    }

    private VBox card(String title, Node... nodes) {
        VBox box = new VBox(12, label(title, "card-title"));
        box.getChildren().addAll(nodes);
        box.getStyleClass().add("card");
        return box;
    }

    /** Two equal columns. */
    private GridPane grid(Node... cards) {
        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(16);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(50);
            grid.getColumnConstraints().add(column);
        }
        for (int i = 0; i < cards.length; i++) grid.add(cards[i], i % 2, i / 2);
        return grid;
    }

    private ScrollPane scroll(Node node) {
        ScrollPane pane = new ScrollPane(node);
        pane.setFitToWidth(true);
        pane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        return pane;
    }

    private Button button(String text, String iconPath, Runnable action, String... styles) {
        Button b = new Button(text);
        if (iconPath != null) b.setGraphic(icon(iconPath, 0.85));
        b.setGraphicTextGap(10);
        b.setMinHeight(42);
        b.getStyleClass().addAll(styles);
        b.setOnAction(e -> action.run());
        hover(b);
        return b;
    }

    private Slider slider(String name, IntegerProperty value, int min, int max, int step) {
        Slider s = new Slider(min, max, value.get());
        s.setBlockIncrement(step);
        s.setMinHeight(40);
        s.valueProperty().bindBidirectional(value);
        s.setAccessibleText(name);
        return s;
    }

    private Label label(String text, String style) {
        Label l = new Label(text);
        l.getStyleClass().add(style);
        l.setWrapText(true);
        l.setGraphicTextGap(10);
        return l;
    }

    private Label bound(Supplier<String> text, Observable... dependencies) {
        Label l = label("", "body");
        l.textProperty().bind(Bindings.createStringBinding(text::get, dependencies));
        return l;
    }

    private SVGPath svg(String path) {
        SVGPath shape = new SVGPath();
        shape.setContent(path);
        shape.setFillRule(path.equals(WARNING) ? FillRule.EVEN_ODD : FillRule.NON_ZERO);
        shape.getStyleClass().add("icon");
        return shape;
    }

    private StackPane wrap(SVGPath shape, double scale) {
        shape.setScaleX(scale);
        shape.setScaleY(scale);
        StackPane box = new StackPane(new Group(shape));
        box.setMinSize(24 * scale, 24 * scale);
        box.setMaxSize(24 * scale, 24 * scale);
        return box;
    }

    private StackPane icon(String path, double scale) {
        return wrap(svg(path), scale);
    }

    /** Icon whose shape changes with a state. */
    private StackPane stateIcon(BooleanProperty state, String whenTrue, String whenFalse) {
        SVGPath shape = svg(whenTrue);
        Runnable update = () -> {
            String path = state.get() ? whenTrue : whenFalse;
            shape.setContent(path);
            shape.setFillRule(path.equals(WARNING) ? FillRule.EVEN_ODD : FillRule.NON_ZERO);
        };
        state.addListener((o, was, is) -> update.run());
        update.run();
        return wrap(shape, 1.3);
    }

    private Region spacer() {
        Region r = new Region();
        HBox.setHgrow(r, Priority.ALWAYS);
        return r;
    }

    private void tip(Control control, String text) {
        Tooltip t = new Tooltip(text);
        t.setShowDelay(Duration.millis(300));
        control.setTooltip(t);
    }

    private void hover(Node node) {
        ScaleTransition animation = new ScaleTransition(Duration.millis(120), node);
        node.setOnMouseEntered(e -> scaleTo(animation, 1.02));
        node.setOnMouseExited(e -> scaleTo(animation, 1.0));
    }

    private void scaleTo(ScaleTransition animation, double size) {
        animation.stop();
        animation.setToX(size);
        animation.setToY(size);
        animation.playFromStart();
    }

    private void fade(Node node) {
        FadeTransition f = new FadeTransition(Duration.millis(220), node);
        f.setFromValue(0);
        f.setToValue(1);
        f.play();
    }

    private String temp(double c) {
        double value = celsius.get() ? c : c * 9 / 5 + 32;
        return String.format(Locale.US, "%.1f %s", value, celsius.get() ? "°C" : "°F");
    }

    /** Estimated power draw of the sample devices, in watts. */
    private int load() {
        int watts = 150; // fridge
        for (Room r : Arrays.asList(living, bedroom, kitchen)) {
            if (r.light.get()) watts += 12 * r.brightness.get() / 100;
        }
        if (tv.get()) watts += 110;
        if (livingAc.get()) watts += 900;
        if (bedAc.get()) watts += 900;
        if (fan.get()) watts += 50;
        if (oven.get()) watts += 2000;
        return watts;
    }

    private static BooleanProperty bool(boolean value) {
        return new SimpleBooleanProperty(value);
    }

    private static IntegerProperty num(int value) {
        return new SimpleIntegerProperty(value);
    }

    // ---------- Inner classes ----------
    static class Room {
        final String name;
        final BooleanProperty light;
        final IntegerProperty brightness;

        Room(String name, boolean on, int level) {
            this.name = name;
            light = bool(on);
            brightness = num(level);
        }

        void set(boolean on, int level) {
            light.set(on);
            brightness.set(level);
        }
    }

    /** Animated switch: works with mouse, Space and Enter, and shows its state as text. */
    class ToggleSwitch extends ToggleButton {
        ToggleSwitch(String name, BooleanProperty state, String onText, String offText) {
            Region track = new Region();
            track.getStyleClass().add("track");
            track.setMinSize(48, 26);
            track.setMaxSize(48, 26);
            Circle thumb = new Circle(10);
            thumb.getStyleClass().add("thumb-dot");
            StackPane slot = new StackPane(track, thumb);
            Label word = new Label();
            word.setMinWidth(38);
            HBox graphic = new HBox(8, slot, word);
            graphic.setAlignment(Pos.CENTER_LEFT);

            getStyleClass().setAll("switch");
            setGraphic(graphic);
            setMinHeight(42);
            setMinWidth(Region.USE_PREF_SIZE);
            selectedProperty().bindBidirectional(state);

            word.setText(state.get() ? onText : offText);
            thumb.setTranslateX(state.get() ? 11 : -11);
            setAccessibleText(name + ", " + word.getText());

            TranslateTransition slide = new TranslateTransition(Duration.millis(160), thumb);
            selectedProperty().addListener((o, was, is) -> {
                word.setText(is ? onText : offText);
                setAccessibleText(name + ", " + word.getText());
                slide.stop();
                slide.setToX(is ? 11 : -11);
                slide.playFromStart();
            });
            hover(this);
        }
    }

    // =====================================================================
    // Embedded CSS. A temporary file is used so it also works on JavaFX 11.
    // =====================================================================
    private String createStylesheet() throws IOException {
        String css = String.join("\n",
            ".app { -accent: #0f766e; -danger: #b91c1c; -fx-font-size: 14px; -fx-background-color: -bg; }",
            ".light { -bg: #f3f5f7; -card: #ffffff; -ink: #111827; -soft: #4b5563; -line: #c9ced6;",
            "  -over: #e5e9ed; -focus: #0f766e; }",
            ".dark { -bg: #000000; -card: #121212; -ink: #f5f5f5; -soft: #bdbdbd; -line: #3a3a3a;",
            "  -over: #252525; -focus: #2dd4bf; }",
            ".label, .body, .check-box, .radio-button { -fx-text-fill: -ink; }",
            ".muted { -fx-text-fill: -soft; }",
            ".brand { -fx-font-size: 18px; -fx-font-weight: bold; }",
            ".page-title { -fx-font-size: 26px; -fx-font-weight: bold; }",
            ".welcome { -fx-font-size: 24px; -fx-font-weight: bold; }",
            ".card-title { -fx-font-size: 17px; -fx-font-weight: bold; }",
            ".value { -fx-font-size: 17px; -fx-font-weight: bold; }",
            ".clock { -fx-font-size: 16px; }",
            ".icon { -fx-fill: -ink; }",
            ".sidebar { -fx-background-color: -card; -fx-padding: 16 12 16 12;",
            "  -fx-border-color: transparent -line transparent transparent; }",
            ".card { -fx-background-color: -card; -fx-background-radius: 14; -fx-padding: 18;",
            "  -fx-border-color: -line; -fx-border-radius: 14; }",
            ".floating { -fx-effect: dropshadow(gaussian, rgba(0,0,0,0.35), 18, 0, 0, 5); }",
            ".button { -fx-background-color: -card; -fx-text-fill: -ink; -fx-background-radius: 10;",
            "  -fx-border-color: -line; -fx-border-width: 2; -fx-border-radius: 10;",
            "  -fx-padding: 8 14 8 14; -fx-cursor: hand; }",
            ".button:hover { -fx-background-color: -over; }",
            ".button:pressed { -fx-opacity: 0.75; }",
            ".button.primary, .button.nav.active { -fx-background-color: -accent; -fx-text-fill: white;",
            "  -fx-font-weight: bold; }",
            ".button.danger { -fx-background-color: -danger; -fx-text-fill: white; -fx-font-weight: bold; }",
            ".button.primary .icon, .button.danger .icon, .button.nav.active .icon { -fx-fill: white; }",
            ".button.nav { -fx-border-color: transparent; }",
            ".button.summary { -fx-alignment: top-left; -fx-padding: 16; -fx-background-radius: 14;",
            "  -fx-border-radius: 14; }",
            ".button.scene { -fx-min-height: 64px; -fx-font-weight: bold; }",
            ".switch { -fx-background-color: transparent; -fx-text-fill: -ink; -fx-padding: 6;",
            "  -fx-border-color: transparent; -fx-border-width: 2; -fx-border-radius: 8; -fx-cursor: hand; }",
            ".switch .label { -fx-text-fill: -ink; }",
            ".track { -fx-background-color: #6b7280; -fx-background-radius: 13; }",
            ".switch:selected .track { -fx-background-color: -accent; }",
            ".thumb-dot { -fx-fill: white; }",
            // Visible keyboard focus (declared after the base styles so it wins)
            ".button:focused, .button.primary:focused, .button.danger:focused, .button.nav:focused,",
            ".switch:focused { -fx-border-color: -focus; }",
            ".button.primary:focused, .button.danger:focused, .button.nav.active:focused {",
            "  -fx-border-color: -ink; }",
            ".check-box .box, .radio-button .radio { -fx-background-color: -soft, -card;",
            "  -fx-background-insets: 0, 2; }",
            ".check-box:selected .mark, .radio-button:selected .dot { -fx-background-color: -ink; }",
            ".check-box:focused .box, .radio-button:focused .radio { -fx-background-color: -focus, -card;",
            "  -fx-background-insets: -2, 2; }",
            ".slider .track { -fx-background-color: -line; }",
            ".slider .thumb { -fx-background-color: -ink, -accent; -fx-background-insets: 0, 2;",
            "  -fx-padding: 10; }",
            ".slider:focused .thumb { -fx-background-color: -focus, -accent;",
            "  -fx-background-insets: -3, 2; }",
            ".text-field { -fx-background-color: -bg; -fx-text-fill: -ink; -fx-border-color: -line;",
            "  -fx-border-width: 2; -fx-border-radius: 8; -fx-background-radius: 8; }",
            ".text-field:focused { -fx-border-color: -focus; }",
            ".combo-box { -fx-background-color: -bg; -fx-border-color: -line; -fx-border-width: 2;",
            "  -fx-min-height: 42px; }",
            ".combo-box:focused { -fx-border-color: -focus; }",
            ".combo-box .list-cell { -fx-text-fill: -ink; -fx-background-color: transparent; }",
            ".combo-box-popup .list-view { -fx-background-color: -card; -fx-border-color: -line; }",
            ".combo-box-popup .list-view .list-cell { -fx-background-color: -card; -fx-text-fill: -ink;",
            "  -fx-min-height: 40px; }",
            ".combo-box-popup .list-view .list-cell:hover,",
            ".combo-box-popup .list-view .list-cell:selected { -fx-background-color: -accent;",
            "  -fx-text-fill: white; }",
            ".scroll-pane, .scroll-pane > .viewport { -fx-background-color: transparent;",
            "  -fx-background: transparent; }",
            ".scroll-bar, .scroll-bar .track { -fx-background-color: transparent; }",
            ".scroll-bar .thumb { -fx-background-color: -line; }",
            ".tab-pane { -fx-tab-min-height: 40px; -fx-tab-min-width: 120px; }",
            ".tab-pane > .tab-header-area > .tab-header-background { -fx-background-color: transparent; }",
            ".tab-pane > .tab-header-area > .headers-region > .tab { -fx-background-color: -card;",
            "  -fx-border-color: -line; }",
            ".tab-pane > .tab-header-area > .headers-region > .tab:selected {",
            "  -fx-background-color: -accent; }",
            ".tab .tab-label { -fx-text-fill: -ink; }",
            ".tab:selected .tab-label { -fx-text-fill: white; -fx-font-weight: bold; -fx-underline: true; }",
            ".tab-pane:focused > .tab-header-area > .headers-region > .tab:selected .focus-indicator {",
            "  -fx-border-color: white; -fx-border-width: 2; }",
            ".progress-bar { -fx-accent: -accent; -fx-min-height: 16px; }",
            ".progress-bar > .track { -fx-background-color: -line; }",
            ".chart-plot-background { -fx-background-color: transparent; }",
            ".axis { -fx-tick-label-fill: -soft; }",
            ".axis-tick-mark, .axis-minor-tick-mark { -fx-stroke: -soft; }",
            ".chart-vertical-grid-lines, .chart-horizontal-grid-lines { -fx-stroke: -line; }",
            ".chart-alternative-row-fill { -fx-fill: transparent; }",
            ".default-color0.chart-bar { -fx-bar-fill: -accent; }",
            ".default-color0.chart-series-area-line { -fx-stroke: -accent; }",
            ".default-color0.chart-series-area-fill { -fx-fill: rgba(15,118,110,0.35); }",
            ".default-color0.chart-area-symbol { -fx-background-color: -accent, -card; }",
            ".toast { -fx-background-color: -card; -fx-text-fill: -ink; -fx-padding: 12 18 12 18;",
            "  -fx-background-radius: 12; -fx-border-color: -focus; -fx-border-width: 2;",
            "  -fx-border-radius: 12; }",
            ".alert-item { -fx-padding: 8; -fx-background-color: -over; -fx-background-radius: 8; }",
            ".alarm-banner { -fx-background-color: -danger; -fx-padding: 12 24 12 24; }",
            ".alarm-banner .alarm-text { -fx-text-fill: white; -fx-font-size: 17px;",
            "  -fx-font-weight: bold; }",
            ".alarm-banner .alarm-text .icon { -fx-fill: white; }",
            ".alarm-frame { -fx-border-color: -danger; -fx-border-width: 6; }",
            // Camera pictures stay dark in both themes, like real video
            ".feed { -fx-background-color: linear-gradient(to bottom, #374151, #111827);",
            "  -fx-background-radius: 10; }",
            ".feed-shape { -fx-fill: #6b7280; }",
            ".feed .feed-live { -fx-text-fill: white; -fx-background-color: #b91c1c;",
            "  -fx-padding: 4 8 4 8; -fx-background-radius: 6; -fx-font-weight: bold; }",
            ".feed .feed-caption { -fx-text-fill: white; -fx-background-color: rgba(0,0,0,0.7);",
            "  -fx-padding: 4 8 4 8; }",
            ".fullscreen { -fx-background-color: -bg; }",
            ".tooltip { -fx-background-color: #262626; -fx-text-fill: white; -fx-font-size: 13px; }",
            ".dialog-pane { -fx-background-color: -card; }",
            ".dialog-pane > .header-panel { -fx-background-color: -card; }",
            ".dialog-pane > .header-panel .label, .dialog-pane > .content.label {",
            "  -fx-text-fill: -ink; }",
            ".dialog-pane > .button-bar > .container { -fx-background-color: -card; }"
        );
        Path file = Files.createTempFile("smarthouse", ".css");
        file.toFile().deleteOnExit();
        Files.write(file, css.getBytes(StandardCharsets.UTF_8));
        return file.toUri().toString();
    }
}
