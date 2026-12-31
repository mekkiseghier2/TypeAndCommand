package github.com.mekkiseghier.TypeAndCommand.tools.timing;

import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.WeakChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.DateCell;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.media.Media;
import javafx.scene.media.MediaPlayer;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;
import javafx.stage.Window;
import javafx.util.StringConverter;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Floating Alarms, Timers, and Reminders manager with snooze, persistence, and audio alerts.
 */
public class TimingTools extends VBox {
    private static final double SPINNERS_FONT_SIZE = 16;
    private static final List<Integer> SNOOZE_OPTIONS = List.of( 1, 2, 5, 10, 15, 30, 60, 120, 180, 360 );
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern( "HH:mm" );
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern( "EEE d MMM" );
    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern( "EEEE d MMMM yyyy" );
    private static final Comparator<Tool> ORDER =
            Comparator.comparing( ( Tool t ) -> !t.finished.get() )
                    .thenComparing( t -> !t.sortActive.get() )
                    .thenComparing( t -> t.sortRing.get() );

    private final Win32Bridge win32Bridge;
    private final AudioFX audioFX;
    private final Path savePath;
    private final Thread shutdownHook;

    private final Key closeBtn = new Key( "\u274C", false, Color.RED, "Close" );
    public final ListView<Tool> listView = new ListView<>();

    private final FontIcon titleIcon = FontIcon.of( FontAwesomeSolid.CLOCK, 15 );
    private final StackPane titleBadge = new StackPane( titleIcon );
    private final Label titleLabel = new Label( "Timing Tools" );
    private final Label statusLabel = new Label( "Ready" );
    private final VBox titleGroup = new VBox( 1, titleLabel, statusLabel );
    private final Region headerSpacer = new Region();
    private final Tooltip headerTooltip = new Tooltip();
    private final HBox header;

    final Button alarmBtn = new Button( "Alarm" );
    final Button timerBtn = new Button( "Timer" );
    final Button reminderBtn = new Button( "Reminder" );
    private final HBox quickAddBar = new HBox( 6, alarmBtn, timerBtn, reminderBtn );

    private final ToggleGroup filterGroup = new ToggleGroup();
    private final ToggleButton filterAllBtn = new ToggleButton( "All" );
    private final ToggleButton filterAlarmBtn = new ToggleButton( "Alarms" );
    private final ToggleButton filterTimerBtn = new ToggleButton( "Timers" );
    private final ToggleButton filterReminderBtn = new ToggleButton( "Reminders" );
    private final HBox filterBar = new HBox( 4, filterAllBtn, filterAlarmBtn, filterTimerBtn, filterReminderBtn );
    private Type activeFilter = null;

    private final Label placeholderTitle = new Label( "No alarms, timers or reminders yet" );
    private final Label placeholderHint = new Label( "Pick Alarm, Timer, or Reminder above to get started" );

    private final ObservableList<Tool> tools = FXCollections.observableArrayList(
            ( Tool t ) -> new Observable[]{t.name, t.paused, t.finished, t.nextRing, t.expanded,
                                           t.sortRing, t.sortActive, t.snoozeUntil}
    );
    private final SortedList<Tool> sorted = new SortedList<>( tools, ORDER );
    private final FilteredList<Tool> filtered = new FilteredList<>( sorted, t -> true );
    private final Set<ToolCell> liveCells = Collections.newSetFromMap( new WeakHashMap<>() );
    private final Set<Tool> ringingTools = new HashSet<>();
    private final Set<Tool> pendingStartupRings = new HashSet<>();
    private final Map<Tool, Consumer<Integer>> activeSnoozeActions = new HashMap<>();

    private LastAlert lastAlert;
    private final FontIcon lastAlertIcon = FontIcon.of( FontAwesomeSolid.BELL, 13 );
    private final StackPane lastAlertIconWrap = new StackPane( lastAlertIcon );
    private final Label lastAlertLabel = new Label( "" );
    private final Tooltip lastAlertTooltip = new Tooltip();
    private final ChoiceBox<Integer> lastSnoozeChoice = createSnoozeChoiceBox( 5 );
    private final Button lastSnoozeBtn = new Button( "Snooze" );
    private final Button lastAlertCloseBtn = new Button( "\u2715" );
    private final HBox lastAlertBar = new HBox( 7, lastAlertIconWrap, lastAlertLabel, lastSnoozeChoice, lastSnoozeBtn, lastAlertCloseBtn );

    private final Timeline ticker;
    private final PauseTransition saveDebounce = new PauseTransition( javafx.util.Duration.millis( 300 ) );
    private final AtomicReference<String> pendingSnapshot = new AtomicReference<>();
    private Consumer<Tool> onRing = this::defaultRing;
    private Color buttonColor;

    private record LastAlert(
            Type type,
            String name,
            LocalTime time,
            LocalDate date,
            Set<DayOfWeek> days,
            int snoozeMinutes,
            Tool liveTool
    ) {
    }

    public TimingTools(
            Group globalPane,
            Win32Bridge win32Bridge,
            AudioFX audioFX,
            Key timeBtn,
            Path savePath
    ) {
        Objects.requireNonNull( globalPane, "globalPane" );
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );
        this.audioFX = audioFX;
        this.savePath = Objects.requireNonNull( savePath, "savePath" );

        if ( audioFX != null ) {
            closeBtn.setAudioFX( audioFX );
        }
        closeBtn.getStyleClass().add( "kb-exit-key" );
        lockRoundKey( closeBtn, 25 );
        closeBtn.setOnClick( event -> {
        if ( timeBtn != null ) {
            timeBtn.setOnExternaly( false );
        }
        } );

        // Header
        titleIcon.getStyleClass().add( "kb-timing-title-icon" );
        titleIcon.setMouseTransparent( true );
        titleBadge.getStyleClass().add( "kb-timing-title-badge" );
        titleBadge.setMinSize( 30, 30 );
        titleBadge.setPrefSize( 30, 30 );
        titleBadge.setMaxSize( 30, 30 );
        titleBadge.setMouseTransparent( true );

        titleLabel.getStyleClass().add( "kb-timing-title" );
        titleLabel.setMinWidth( Region.USE_PREF_SIZE );
        statusLabel.getStyleClass().add( "kb-timing-subtitle" );
        statusLabel.setMinWidth( 0 );
        titleGroup.setAlignment( Pos.CENTER_LEFT );
        titleGroup.setMouseTransparent( true );

        headerSpacer.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( headerSpacer, Priority.ALWAYS );
        headerSpacer.setMouseTransparent( true );

        header = new HBox( 9, titleBadge, titleGroup, headerSpacer, closeBtn );
        header.getStyleClass().add( "kb-timing-header" );
        header.setAlignment( Pos.CENTER_LEFT );
        header.setFillHeight( false );
        headerTooltip.setText( "Timing Tools\nSave path: " + this.savePath.toAbsolutePath() );
        Tooltip.install( titleBadge, headerTooltip );
        Tooltip.install( titleGroup, headerTooltip );

        // Quick-add bar
        setupAddButton( alarmBtn, Type.ALARM, "kb-tool-add-alarm", "Add Alarm" );
        setupAddButton( timerBtn, Type.TIMER, "kb-tool-add-timer", "Add Timer" );
        setupAddButton( reminderBtn, Type.REMINDER, "kb-tool-add-reminder", "Add Reminder" );
        quickAddBar.getStyleClass().add( "kb-timing-toolbar" );
        quickAddBar.setAlignment( Pos.CENTER_LEFT );
        alarmBtn.setOnAction( event -> addTool( Type.ALARM ) );
        timerBtn.setOnAction( event -> addTool( Type.TIMER ) );
        reminderBtn.setOnAction( event -> addTool( Type.REMINDER ) );

        // Filter segmented bar
        setupFilterButton( filterAllBtn, null, "Show all items" );
        setupFilterButton( filterAlarmBtn, Type.ALARM, "Show alarms only" );
        setupFilterButton( filterTimerBtn, Type.TIMER, "Show timers only" );
        setupFilterButton( filterReminderBtn, Type.REMINDER, "Show reminders only" );
        filterAllBtn.setSelected( true );
        filterBar.getStyleClass().add( "kb-timing-filters" );
        filterBar.setAlignment( Pos.CENTER_LEFT );
        filterGroup.selectedToggleProperty().addListener( ( o, oldT, newT ) -> {
        if ( newT == null ) {
            // Keep one filter selected
            if ( oldT != null ) {
                oldT.setSelected( true );
            }
            else {
                filterAllBtn.setSelected( true );
            }
            return;
        }
        playFx( AudioFX.Effect.CLICK );
        Type selectedType = (Type) newT.getUserData();
        applyFilter( selectedType );
        } );

        VBox topControls = new VBox( 6, quickAddBar, filterBar );
        topControls.getStyleClass().add( "kb-timing-controls" );

        // List view
        listView.setItems( filtered );
        listView.setCellFactory( lv -> new ToolCell() );
        listView.setContextMenu( null );
        listView.addEventFilter( ContextMenuEvent.CONTEXT_MENU_REQUESTED, e -> {
        if ( !isInsideTextInput( e.getTarget() ) ) {
            e.consume();
        }
        } );
        addEventFilter( ContextMenuEvent.CONTEXT_MENU_REQUESTED, e -> {
        if ( !isInsideTextInput( e.getTarget() ) ) {
            e.consume();
        }
        } );

        FontIcon emptyIcon = FontIcon.of( FontAwesomeSolid.CLOCK, 28 );
        emptyIcon.getStyleClass().add( "kb-timing-empty-icon" );
        StackPane emptyBadge = new StackPane( emptyIcon );
        emptyBadge.getStyleClass().add( "kb-timing-empty-badge" );
        emptyBadge.setMinSize( 54, 54 );
        emptyBadge.setPrefSize( 54, 54 );
        emptyBadge.setMaxSize( 54, 54 );
        placeholderTitle.getStyleClass().add( "kb-timing-placeholder" );
        placeholderHint.getStyleClass().add( "kb-timing-placeholder-hint" );
        VBox placeholder = new VBox( 6, emptyBadge, placeholderTitle, placeholderHint );
        placeholder.setAlignment( Pos.CENTER );
        placeholder.getStyleClass().add( "kb-timing-empty" );
        listView.setPlaceholder( placeholder );
        VBox.setVgrow( listView, Priority.ALWAYS );

        saveDebounce.setOnFinished( e -> writePendingSnapshot() );
        shutdownHook = new Thread( this::writePendingSnapshot, "TimingTools-Save" );
        Runtime.getRuntime().addShutdownHook( shutdownHook );

        tools.addListener( (ListChangeListener<Tool>) c -> refreshSummaryAndFilters() );
        loadTools();
        refreshSummaryAndFilters();

        ticker = new Timeline( new KeyFrame( javafx.util.Duration.seconds( 1 ), e -> tick() ) );
        ticker.setCycleCount( Animation.INDEFINITE );
        ticker.play();
        sceneProperty().addListener( ( o, was, scene ) -> {
        if ( scene == null ) {
            ticker.pause();
        }
        else {
            ticker.play();
        }
        } );

        // Last alert banner
        lastAlertIcon.getStyleClass().add( "kb-last-alert-icon" );
        lastAlertIconWrap.getStyleClass().add( "kb-last-alert-icon-wrap" );
        lastAlertIconWrap.setMinSize( 26, 26 );
        lastAlertIconWrap.setPrefSize( 26, 26 );
        lastAlertIconWrap.setMaxSize( 26, 26 );

        lastAlertLabel.getStyleClass().add( "kb-last-alert-label" );
        lastAlertLabel.setMinWidth( 0 );
        lastAlertLabel.setMaxWidth( Double.MAX_VALUE );
        Tooltip.install( lastAlertLabel, lastAlertTooltip );
        HBox.setHgrow( lastAlertLabel, Priority.ALWAYS );

        lastSnoozeChoice.setPrefWidth( 86 );
        lastSnoozeChoice.setFocusTraversable( false );
        lastSnoozeChoice.getStyleClass().add( "kb-timing-choice" );

        lastSnoozeBtn.setFocusTraversable( false );
        lastSnoozeBtn.getStyleClass().add( "kb-last-alert-snooze" );
        lastSnoozeBtn.setTooltip( new Tooltip( "Snooze the last alert" ) );
        lastSnoozeBtn.setOnAction( e -> snoozeLastAlert() );

        lastAlertCloseBtn.getStyleClass().add( "kb-last-alert-close" );
        lastAlertCloseBtn.setFocusTraversable( false );
        lastAlertCloseBtn.setTooltip( new Tooltip( "Hide last alert bar" ) );
        lastAlertCloseBtn.setOnAction( e -> clearLastAlertBar() );

        lastAlertBar.getStyleClass().add( "kb-last-alert-bar" );
        lastAlertBar.setAlignment( Pos.CENTER_LEFT );
        lastAlertBar.setVisible( false );
        lastAlertBar.setManaged( false );

        getStyleClass().add( "kb-timing-tools" );
        getChildren().addAll( header, topControls, listView, lastAlertBar );
        if ( !globalPane.getChildren().contains( this ) ) {
            globalPane.getChildren().add( this );
        }
        ResizableDraggable.makeDraggableAndResizable( this, globalPane, false, header, titleBadge, titleGroup, headerSpacer );
        setVisible( false );
        setMinSize( 440, 440 );
        setPrefSize( 476, 540 );

        Platform.runLater( () -> {
        if ( getScene() != null ) {
            applyCss();
            layout();
            setLayoutX( ( getScene().getWidth() - getWidth() ) / 2 );
            setLayoutY( ( getScene().getHeight() - getHeight() ) / 2 );
            Utils.clampToScene( this );
        }
        } );
    }

    private void setupAddButton( Button btn, Type type, String styleClass, String tooltipText ) {
        FontIcon icon = FontIcon.of( type.icon, 12, Color.web( type.accentHex ) );
        icon.getStyleClass().add( "kb-tool-add-icon" );
        btn.setGraphic( icon );
        btn.setGraphicTextGap( 6 );
        btn.getStyleClass().addAll( "kb-tool-add-btn", styleClass );
        btn.setTooltip( new Tooltip( tooltipText ) );
        btn.setFocusTraversable( false );
        btn.setMinWidth( 0 );
        btn.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( btn, Priority.ALWAYS );
    }

    private void setupFilterButton( ToggleButton btn, Type type, String tooltipText ) {
        btn.setUserData( type );
        btn.setToggleGroup( filterGroup );
        btn.getStyleClass().add( "kb-timing-filter-btn" );
        if ( type != null ) {
            btn.getStyleClass().add( "kb-timing-filter-" + type.name().toLowerCase( Locale.ROOT ) );
        }
        btn.setTooltip( new Tooltip( tooltipText ) );
        btn.setFocusTraversable( false );
        btn.setMinWidth( 0 );
        btn.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( btn, Priority.ALWAYS );
    }

    private void applyFilter( Type type ) {
        this.activeFilter = type;
        filtered.setPredicate( t -> type == null || t.type == type );
        updatePlaceholderText();
    }

    private void ensureVisibleInFilter( Type type ) {
        if ( activeFilter != null && activeFilter != type ) {
            filterAllBtn.setSelected( true );
        }
    }

    private void updatePlaceholderText() {
        if ( activeFilter == null ) {
            placeholderTitle.setText( "No alarms, timers or reminders yet" );
            placeholderHint.setText( "Pick Alarm, Timer, or Reminder above to get started" );
        }
        else {
            String plural = activeFilter.label.toLowerCase( Locale.ROOT ) + "s";
            placeholderTitle.setText( "No " + plural + " yet" );
            placeholderHint.setText( "Click " + activeFilter.label + " above to create one" );
        }
    }

    private void refreshSummaryAndFilters() {
        int total = tools.size();
        int alarms = 0;
        int timers = 0;
        int reminders = 0;
        int active = 0;
        LocalDateTime now = LocalDateTime.now();
        Duration soonest = null;

        for ( Tool t : tools ) {
            switch ( t.type ) {
                case ALARM -> alarms++;
                case TIMER -> timers++;
                case REMINDER -> reminders++;
            }
            if ( t.isActive() ) {
                active++;
                Duration r = t.remaining( now );
                if ( r != null && ( soonest == null || r.compareTo( soonest ) < 0 ) ) {
                    soonest = r;
                }
            }
        }

        filterAllBtn.setText( total > 0 ? "All (" + total + ")" : "All" );
        filterAlarmBtn.setText( alarms > 0 ? "Alarms (" + alarms + ")" : "Alarms" );
        filterTimerBtn.setText( timers > 0 ? "Timers (" + timers + ")" : "Timers" );
        filterReminderBtn.setText( reminders > 0 ? "Reminders (" + reminders + ")" : "Reminders" );

        if ( total == 0 ) {
            statusLabel.setText( "No scheduled items" );
        }
        else if ( active == 0 ) {
            statusLabel.setText( total + ( total == 1 ? " item" : " items" ) + " \u2022 None active" );
        }
        else if ( soonest != null ) {
            statusLabel.setText( active + " active \u2022 Next in " + compactDuration( soonest ) );
        }
        else {
            statusLabel.setText( active + " active" );
        }
    }

    private static String compactDuration( Duration d ) {
        if ( d == null ) {
            return "";
        }
        long secs = Math.max( 0, ( d.toMillis() + 999 ) / 1000 );
        long days = secs / 86400;
        long h = ( secs % 86400 ) / 3600;
        long m = ( secs % 3600 ) / 60;
        long s = secs % 60;
        if ( days > 0 ) {
            return days + "d " + h + "h";
        }
        if ( h > 0 ) {
            return h + "h " + m + "m";
        }
        if ( m > 0 ) {
            return m + "m " + s + "s";
        }
        return s + "s";
    }

    public void setButtonsColor( Color color ) {
        if ( color == null ) {
            return;
        }
        this.buttonColor = color;
        for ( ToolCell cell : liveCells ) {
            cell.applyButtonTheme( color );
        }
    }

    public void shutdown() {
        try {
            Runtime.getRuntime().removeShutdownHook( shutdownHook );
        }
        catch ( IllegalStateException ignored ) {
        }
        ticker.stop();
        saveDebounce.stop();
        writePendingSnapshot();
        for ( Tool t : tools ) {
            t.dispose();
        }
    }

    private static void lockRoundKey( Key k, double size ) {
        k.s( size, size );
        k.setMaxSize( size, size );
        k.primaryLabel.setMinSize( size, size );
        k.primaryLabel.setMaxSize( size, size );
    }

    private static boolean isInsideTextInput( Object target ) {
        Node n = target instanceof Node node ? node : null;
        while ( n != null ) {
            if ( n instanceof TextInputControl ) {
                return true;
            }
            n = n.getParent();
        }
        return false;
    }

    private void playFx( AudioFX.Effect effect ) {
        if ( audioFX != null ) {
            audioFX.play( effect );
        }
    }

    private void playFx( AudioFX.Effect effect, double volume ) {
        if ( audioFX != null ) {
            audioFX.play( effect, volume );
        }
    }

    private static String formatSnoozeMinutes( int minutes ) {
        return switch ( minutes ) {
            case 1 -> "1 min";
            case 2 -> "2 min";
            case 5 -> "5 min";
            case 10 -> "10 min";
            case 15 -> "15 mins";
            case 30 -> "30 mins";
            case 60 -> "1 hour";
            case 120 -> "2 hours";
            case 180 -> "3 hours";
            case 360 -> "6 hours";
            default -> minutes + " min";
        };
    }

    private static ChoiceBox<Integer> createSnoozeChoiceBox( int initialMinutes ) {
        ChoiceBox<Integer> cb = new ChoiceBox<>( FXCollections.observableArrayList( SNOOZE_OPTIONS ) );
        cb.setConverter( new StringConverter<>() {
            @Override
            public String toString( Integer v ) {
                return v == null ? "" : formatSnoozeMinutes( v );
            }

            @Override
            public Integer fromString( String s ) {
                return cb.getValue();
            }
        } );
        cb.setValue( SNOOZE_OPTIONS.contains( initialMinutes ) ? initialMinutes : 5 );
        cb.setPrefWidth( 100 );
        return cb;
    }

    private static String fullName( Tool t ) {
        return t.name.get() == null || t.name.get().isBlank() ? t.type.label : t.name.get();
    }

    private static String displayName( Tool t ) {
        String n = t.name.get() == null ? "" : t.name.get().strip().replaceAll( "\\s+", " " );
        return n.isEmpty() ? t.type.label : n;
    }

    private static String daysList( Set<DayOfWeek> days ) {
        if ( days.size() == 7 ) {
            return "Every day";
        }
        if ( days.size() == 5
             && !days.contains( DayOfWeek.SATURDAY )
             && !days.contains( DayOfWeek.SUNDAY ) ) {
            return "Weekdays";
        }
        if ( days.size() == 2
             && days.contains( DayOfWeek.SATURDAY )
             && days.contains( DayOfWeek.SUNDAY ) ) {
            return "Weekends";
        }
        return Arrays.stream( DayOfWeek.values() )
                .filter( days::contains )
                .map( d -> d.getDisplayName( TextStyle.SHORT, Locale.getDefault() ) )
                .collect( Collectors.joining( ", " ) );
    }

    private static String metaText( Tool t, LocalDateTime now ) {
        if ( t.finished.get() ) {
            return t.type == Type.TIMER ? "Timer finished" : "Completed";
        }
        if ( t.snoozeUntil.get() != null ) {
            return "Snoozed until " + t.snoozeUntil.get().format( HH_MM );
        }
        String schedule = switch ( t.type ) {
            case ALARM -> t.time.get().format( HH_MM ) + " \u2022 " + daysList( t.days );
            case TIMER -> {
                LocalTime lt = t.time.get();
                int h = lt.getHour();
                int m = lt.getMinute();
                if ( h > 0 && m > 0 ) {
                    yield h + "h " + m + "m duration";
                }
                if ( h > 0 ) {
                    yield h + ( h == 1 ? " hour duration" : " hours duration" );
                }
                yield m + ( m == 1 ? " min duration" : " mins duration" );
            }
            case REMINDER -> {
                LocalDate d = t.date.get();
                LocalDate today = now.toLocalDate();
                String datePart;
                if ( d.equals( today ) ) {
                    datePart = "Today";
                }
                else if ( d.equals( today.plusDays( 1 ) ) ) {
                    datePart = "Tomorrow";
                }
                else if ( d.getYear() == today.getYear() ) {
                    datePart = d.format( SHORT_DATE );
                }
                else {
                    datePart = d.format( DateTimeFormatter.ofPattern( "d MMM yyyy" ) );
                }
                yield datePart + ", " + t.time.get().format( HH_MM );
            }
        };
        return t.paused.get() ? "Paused \u2022 " + schedule : schedule;
    }

    private static String describe( Tool t ) {
        StringBuilder sb = new StringBuilder( "-Name:\" " + fullName( t ) + " \"" ).append( '\n' );
        switch ( t.type ) {
            case ALARM -> sb.append( "-Rings at: " ).append( t.time.get().format( HH_MM ) )
                    .append( "\nDays: " ).append( daysList( t.days ) );
            case TIMER -> sb.append( "-Duration: " ).append( t.time.get().format( HH_MM ) ).append( " (h:mm)" );
            case REMINDER -> sb.append( "-Rings at: " ).append( t.time.get().format( HH_MM ) )
                    .append( "\n-Day: " ).append( t.date.get().format( LONG_DATE ) );
        }
        sb.append( "\n-Snooze: " ).append( formatSnoozeMinutes( t.snoozeMinutes.get() ) );
        return sb.toString();
    }

    private static String remainingText( Tool t, LocalDateTime now ) {
        Duration d = t.remaining( now );
        if ( d == null ) {
            return t.paused.get() ? "Paused" : "Done";
        }
        long secs = ( d.toMillis() + 999 ) / 1000;
        LocalDateTime end = now.plusSeconds( secs );

        long years = ChronoUnit.YEARS.between( now, end );
        LocalDateTime c = now.plusYears( years );
        long months = ChronoUnit.MONTHS.between( c, end );
        c = c.plusMonths( months );
        long totalDays = ChronoUnit.DAYS.between( c, end );
        c = c.plusDays( totalDays );
        long weeks = totalDays / 7;
        long days = totalDays % 7;
        long rest = Duration.between( c, end ).getSeconds();
        long h = rest / 3600;
        long m = rest / 60 % 60;
        long s = rest % 60;

        if ( years > 0 ) {
            return String.format( "%dy %dmo %dw", years, months, weeks );
        }
        if ( months > 0 ) {
            return String.format( "%dmo %dw %dd", months, weeks, days );
        }
        if ( weeks > 0 ) {
            return String.format( "%dw %dd %02dh", weeks, days, h );
        }
        if ( days > 0 ) {
            return String.format( "%dd %02dh %02dm", days, h, m );
        }
        return String.format( "%02d:%02d:%02d", h, m, s );
    }

    private Spinner<Integer> createSpinner( int max, char firstMax, int initial, double size ) {
        Spinner<Integer> sp = new Spinner<>();
        SpinnerValueFactory.IntegerSpinnerValueFactory vf =
                new SpinnerValueFactory.IntegerSpinnerValueFactory( 0, max, initial );
        vf.setWrapAround( true );
        vf.setConverter( new StringConverter<>() {
            @Override
            public String toString( Integer v ) {
                return String.format( "%02d", v == null ? 0 : v );
            }

            @Override
            public Integer fromString( String s ) {
                try {
                    return Math.min( max, Math.max( 0, Integer.parseInt( s.trim() ) ) );
                }
                catch ( RuntimeException e ) {
                    return 0;
                }
            }
        } );
        sp.setValueFactory( vf );
        sp.setEditable( true );
        TextField ed = sp.getEditor();
        win32Bridge.attachFocus( ed );
        UnaryOperator<TextFormatter.Change> filter = c -> {
        if ( !c.isContentChange() ) {
            return c;
        }
        String text = c.getControlNewText();
        if ( !text.matches( "\\d{0,2}" ) ) {
            return null;
        }
        if ( text.isEmpty() ) {
            return c;
        }
        boolean typed = c.getText().length() == 1;
        if ( typed && text.length() == 1 && text.charAt( 0 ) > firstMax ) {
            text = "0" + text;
            c.setRange( 0, c.getControlText().length() );
            c.setText( text );
            c.selectRange( 2, 2 );
        }
        if ( Integer.parseInt( text ) > max ) {
            return null;
        }
        if ( typed && text.length() == 2 ) {
            Platform.runLater( () -> {
            ed.commitValue();
            Runnable next = (Runnable) sp.getProperties().get( "afterTyped" );
            if ( next != null ) {
                next.run();
            }
            } );
        }
        return c;
        };
        TextFormatter<Integer> tf = new TextFormatter<>( vf.getConverter(), initial, filter );
        ed.setTextFormatter( tf );
        vf.valueProperty().bindBidirectional( tf.valueProperty() );
        ed.focusedProperty().addListener( ( o, was, focused ) -> {
        if ( focused ) {
            Platform.runLater( ed::selectAll );
        }
        else {
            ed.commitValue();
        }
        } );
        sp.setOnScroll( e -> {
        if ( e.getDeltaY() > 0 ) {
            sp.increment();
        }
        else if ( e.getDeltaY() < 0 ) {
            sp.decrement();
        }
        } );
        ed.setAlignment( Pos.CENTER );
        sp.getStyleClass().add( "kb-timing-spinner" );
        ed.getStyleClass().add( "kb-timing-spinner-editor" );

        sp.setPrefWidth( size * 1.6 + 44 );
        sp.setMinWidth( Region.USE_PREF_SIZE );
        sp.valueProperty().addListener( ( observable, oldValue, newValue ) -> playFx( AudioFX.Effect.CLICK ) );

        return sp;
    }

    private TextField nameField( Tool t ) {
        TextField f = new TextField( t.name.get() );
        f.getStyleClass().add( "kb-timing-textfield" );
        f.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( f, Priority.ALWAYS );
        win32Bridge.attachFocus( f );
        f.setPromptText( "Label or name" );
        f.textProperty().addListener( ( o, was, now ) -> t.name.set( now ) );
        return f;
    }

    public ObservableList<Tool> getTools() {
        return tools;
    }

    public void setOnRing( Consumer<Tool> onRing ) {
        this.onRing = onRing;
    }

    private void addTool( Type type ) {
        playFx( AudioFX.Effect.POP );
        ensureVisibleInFilter( type );
        Tool t = Tool.create( type, LocalDateTime.now(), audioFX );
        t.expanded.set( true );
        attachPersistenceListeners( t );
        tools.add( t );
        saveToolsNow();

        Platform.runLater( () -> {
        listView.refresh();
        listView.scrollTo( t );
        } );
    }

    private static Label caption( String s ) {
        Label l = new Label( s );
        l.getStyleClass().add( "kb-muted-caption" );
        return l;
    }

    private HBox snoozeRow( Tool tool ) {
        ChoiceBox<Integer> snoozeChoice = createSnoozeChoiceBox( tool.snoozeMinutes.get() );
        snoozeChoice.getStyleClass().add( "kb-timing-choice" );
        snoozeChoice.valueProperty().addListener( ( o, was, now ) -> {
        if ( now != null ) {
            playFx( AudioFX.Effect.CLICK );
            tool.snoozeMinutes.set( now );
        }
        } );
        tool.snoozeMinutes.addListener( new WeakChangeListener<>( ( o, was, now ) -> {
        if ( now != null && SNOOZE_OPTIONS.contains( now.intValue() )
             && !Objects.equals( snoozeChoice.getValue(), now.intValue() ) ) {
            snoozeChoice.setValue( now.intValue() );
        }
        } ) );

        FontIcon snoozeIcon = FontIcon.of( FontAwesomeSolid.BELL, 11 );
        snoozeIcon.getStyleClass().add( "kb-timing-caption-icon" );
        Label label = caption( "Snooze duration" );
        label.setGraphic( snoozeIcon );
        label.setGraphicTextGap( 6 );

        Region rowSpacer = new Region();
        rowSpacer.setMaxWidth( Double.MAX_VALUE );
        HBox.setHgrow( rowSpacer, Priority.ALWAYS );

        HBox box = new HBox( 8, label, rowSpacer, snoozeChoice );
        box.getStyleClass().add( "kb-tool-snooze-row" );
        box.setAlignment( Pos.CENTER_LEFT );
        return box;
    }

    private void setExpanded( Tool t, boolean expanded ) {
        playFx( AudioFX.Effect.JUMP );
        t.expanded.set( expanded );
        Platform.runLater( listView::refresh );
    }

    public static String formatPreview( String text ) {
        if ( text == null || text.isBlank() ) {
            return "";
        }
        String[] words = text.trim().split( "\\s+", 4 );
        boolean isTruncated = false;
        String result;
        if ( words.length > 3 ) {
            result = words[ 0 ] + " " + words[ 1 ] + " " + words[ 2 ];
            isTruncated = true;
        }
        else {
            result = String.join( " ", words );
        }
        if ( result.length() > 30 ) {
            result = result.substring( 0, 30 );
            isTruncated = true;
        }
        return isTruncated ? result + "..." : result;
    }

    private void styleDialog( Alert a ) {
        Utils.styleAlert( a, owner() );
        a.getDialogPane().getStyleClass().add( "kb-timing-alert" );
        a.getDialogPane().setPrefWidth( 340 );
        if ( getScene() != null && !getScene().getStylesheets().isEmpty() ) {
            for ( String sheet : getScene().getStylesheets() ) {
                if ( !a.getDialogPane().getStylesheets().contains( sheet ) ) {
                    a.getDialogPane().getStylesheets().add( sheet );
                }
            }
        }
    }

    private void confirmDelete( Tool t ) {
        playFx( AudioFX.Effect.JUMP );
        if ( t == null ) {
            return;
        }
        Alert a = new Alert( Alert.AlertType.CONFIRMATION, displayName( t ), ButtonType.YES, ButtonType.NO );
        a.setTitle( "Delete " + t.type.label.toLowerCase( Locale.ROOT ) );
        a.setContentText( "Delete this " + t.type.label.toLowerCase( Locale.ROOT ) + "? \n\" " + formatPreview( t.name.getValue() ) + " \"" );
        styleDialog( a );
        a.showAndWait().filter( bt -> bt == ButtonType.YES ).ifPresent( bt -> {
        t.stopRinging();
        removeTool( t );
        } );
    }

    private void removeTool( Tool t ) {
        playFx( AudioFX.Effect.ERASE, 0.6 );
        pendingStartupRings.remove( t );
        ringingTools.remove( t );
        t.expanded.set( false );
        t.dispose();
        tools.remove( t );
        saveToolsNow();
        Platform.runLater( listView::refresh );
    }

    private Window owner() {
        return getScene() == null ? null : getScene().getWindow();
    }

    private void tick() {
        LocalDateTime now = LocalDateTime.now();
        List<Tool> fired = new ArrayList<>();
        for ( Tool t : new ArrayList<>( tools ) ) {
            if ( t.tick( now ) ) {
                fired.add( t );
            }
        }
        for ( ToolCell c : new ArrayList<>( liveCells ) ) {
            c.updateTexts( now );
        }
        refreshSummaryAndFilters();
        fired.forEach( onRing );
    }

    private void updateLastAlertBar( Tool t ) {
        Set<DayOfWeek> daysCopy = t.days.isEmpty() ? EnumSet.noneOf( DayOfWeek.class ) : EnumSet.copyOf( t.days );
        lastAlert = new LastAlert( t.type, t.name.get(), t.time.get(), t.date.get(), daysCopy, t.snoozeMinutes.get(), t );
        lastAlertIcon.setIconCode( t.type.icon );
        lastAlertIcon.setIconColor( Color.web( t.type.accentHex ) );
        String shortName = displayName( t );
        lastAlertLabel.setText( "Last: " + shortName );
        lastAlertTooltip.setText( "Last alert: " + fullName( t ) );
        lastSnoozeChoice.setValue( SNOOZE_OPTIONS.contains( t.snoozeMinutes.get() ) ? t.snoozeMinutes.get() : 5 );
        lastAlertBar.setVisible( true );
        lastAlertBar.setManaged( true );
    }

    private void clearLastAlertBar() {
        lastAlert = null;
        lastAlertBar.setVisible( false );
        lastAlertBar.setManaged( false );
    }

    public boolean snoozeLastAlert() {
        if ( lastAlert == null ) {
            return false;
        }
        LastAlert snapshot = lastAlert;
        Integer selected = lastSnoozeChoice.getValue();
        int durationMins = selected != null ? selected : snapshot.snoozeMinutes();
        playFx( AudioFX.Effect.POP );

        Tool live = snapshot.liveTool();
        if ( live != null ) {
            Consumer<Integer> activeSnooze = activeSnoozeActions.get( live );
            if ( activeSnooze != null ) {
                activeSnooze.accept( durationMins );
                return true;
            }
            if ( tools.contains( live ) ) {
                ensureVisibleInFilter( live.type );
                live.snoozeMinutes.set( durationMins );
                live.snooze( LocalDateTime.now() );
                saveToolsNow();
                clearLastAlertBar();
                Platform.runLater( () -> {
                listView.refresh();
                listView.scrollTo( live );
                } );
                return true;
            }
        }

        // Recreate dismissed/removed Timer or Reminder as a newly snoozed tool
        ensureVisibleInFilter( snapshot.type() );
        Tool recreated = new Tool( snapshot.type(), audioFX );
        recreated.name.set( snapshot.name() == null ? "" : snapshot.name() );
        recreated.time.set( snapshot.time() );
        recreated.date.set( snapshot.date() );
        recreated.days.clear();
        recreated.days.addAll( snapshot.days() );
        recreated.snoozeMinutes.set( durationMins );
        LocalDateTime now = LocalDateTime.now();
        recreated.reconfigure( now );
        recreated.snooze( now );
        attachPersistenceListeners( recreated );
        tools.add( recreated );
        saveToolsNow();
        clearLastAlertBar();
        Platform.runLater( () -> {
        listView.refresh();
        listView.scrollTo( recreated );
        } );
        return true;
    }

    private void defaultRing( Tool t ) {
        if ( !ringingTools.add( t ) ) {
            return;
        }
        updateLastAlertBar( t );

        FontIcon headerIcon = FontIcon.of( t.type.icon, 24, Color.web( t.type.accentHex ) );
        headerIcon.getStyleClass().addAll( "kb-alert-tool-icon" );

        StackPane iconWrap = new StackPane( headerIcon );
        iconWrap.getStyleClass().addAll( "kb-alert-icon-badge", "kb-alert-badge-" + t.type.name().toLowerCase( Locale.ROOT ) );
        iconWrap.setMinSize( 46, 46 );
        iconWrap.setPrefSize( 46, 46 );
        iconWrap.setMaxSize( 46, 46 );

        ScaleTransition pulse = new ScaleTransition( javafx.util.Duration.millis( 480 ), headerIcon );
        pulse.setFromX( 0.90 );
        pulse.setFromY( 0.90 );
        pulse.setToX( 1.20 );
        pulse.setToY( 1.20 );
        pulse.setAutoReverse( true );
        pulse.setCycleCount( Animation.INDEFINITE );
        pulse.setInterpolator( Interpolator.EASE_BOTH );

        Label contentLabel = Utils.makeWrapOnlyVertically( new Label( fullName( t ) ) );
        contentLabel.getStyleClass().add( "kb-alert-content-label" );
        contentLabel.setAlignment( Pos.CENTER );
        contentLabel.setTextAlignment( TextAlignment.CENTER );
        contentLabel.setMaxWidth( Double.MAX_VALUE );

        Button dismissBtn = new Button( "Dismiss" );
        dismissBtn.getStyleClass().add( "kb-alert-dismiss-btn" );

        ChoiceBox<Integer> snoozeChoice = createSnoozeChoiceBox( t.snoozeMinutes.get() );
        snoozeChoice.getStyleClass().add( "kb-timing-choice" );
        Button snoozeBtn = new Button( "Snooze" );
        snoozeBtn.getStyleClass().add( "kb-alert-snooze-btn" );
        snoozeBtn.setDefaultButton( true );
        HBox snoozeBox = new HBox( 8, snoozeChoice, snoozeBtn );
        snoozeBox.setAlignment( Pos.CENTER );

        VBox dialogContent = new VBox( 14, contentLabel, dismissBtn, snoozeBox );
        dialogContent.setAlignment( Pos.CENTER );
        dialogContent.setFillWidth( true );
        dialogContent.setMinWidth( 0 );

        Alert a = new Alert( Alert.AlertType.NONE, "", ButtonType.CLOSE );
        a.setTitle( t.type.label );
        a.setHeaderText( t.type.label + " is ringing" );
        a.setGraphic( iconWrap );
        a.getDialogPane().setContent( dialogContent );
        a.getDialogPane().getStyleClass().add( "kb-timing-ring-alert" );
        styleDialog( a );

        final boolean[] snoozed = {false};
        Consumer<Integer> performSnooze = durationMins -> {
        if ( snoozed[ 0 ] ) {
            return;
        }
        snoozed[ 0 ] = true;
        activeSnoozeActions.remove( t );
        ringingTools.remove( t );
        pendingStartupRings.remove( t );
        t.stopRinging();
        int safeMins = durationMins != null ? durationMins : 5;
        if ( tools.contains( t ) ) {
            t.snoozeMinutes.set( safeMins );
            t.snooze( LocalDateTime.now() );
            saveToolsNow();
        }
        if ( lastAlert != null && lastAlert.liveTool() == t ) {
            clearLastAlertBar();
        }
        a.close();
        };
        activeSnoozeActions.put( t, performSnooze );

        snoozeBtn.setOnAction( ev -> performSnooze.accept( snoozeChoice.getValue() ) );
        dismissBtn.setOnAction( ev -> a.close() );

        a.setOnShown( ev -> {
        Node bar = a.getDialogPane().lookup( ".button-bar" );
        if ( bar != null ) {
            bar.setVisible( false );
            bar.setManaged( false );
        }
        snoozeBtn.requestFocus();
        pulse.play();
        } );

        a.setOnHidden( ev -> {
        pulse.stop();
        activeSnoozeActions.remove( t );
        ringingTools.remove( t );
        pendingStartupRings.remove( t );
        t.stopRinging();
        if ( !snoozed[ 0 ] && t.type != Type.ALARM ) {
            removeTool( t );
        }
        } );

        t.startRinging();
        a.show();
    }

    private void attachPersistenceListeners( Tool t ) {
        t.name.addListener( ( o, ov, nv ) -> scheduleSave() );
        t.time.addListener( ( o, ov, nv ) -> scheduleSave() );
        t.date.addListener( ( o, ov, nv ) -> scheduleSave() );
        t.paused.addListener( ( o, ov, nv ) -> saveToolsNow() );
        t.finished.addListener( ( o, ov, nv ) -> scheduleSave() );
        t.nextRing.addListener( ( o, ov, nv ) -> scheduleSave() );
        t.snoozeMinutes.addListener( ( o, ov, nv ) -> saveToolsNow() );
        t.snoozeUntil.addListener( ( o, ov, nv ) -> saveToolsNow() );
    }

    private void scheduleSave() {
        pendingSnapshot.set( serializeTools() );
        saveDebounce.playFromStart();
    }

    private void saveToolsNow() {
        saveDebounce.stop();
        pendingSnapshot.set( serializeTools() );
        writePendingSnapshot();
    }

    private void writePendingSnapshot() {
        String data = pendingSnapshot.getAndSet( null );
        if ( data == null ) {
            return;
        }
        try {
            Path parent = savePath.getParent();
            if ( parent != null ) {
                Files.createDirectories( parent );
            }
            Path tmp = savePath.resolveSibling( savePath.getFileName().toString() + ".tmp" );
            Files.writeString( tmp, data, StandardCharsets.UTF_8 );
            try {
                Files.move( tmp, savePath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE );
            }
            catch ( AtomicMoveNotSupportedException ignored ) {
                Files.move( tmp, savePath, StandardCopyOption.REPLACE_EXISTING );
            }
        }
        catch ( IOException e ) {
            e.printStackTrace();
        }
    }

    private String serializeTools() {
        StringBuilder sb = new StringBuilder();
        for ( Tool t : tools ) {
            if ( t.finished.get() && !pendingStartupRings.contains( t ) ) {
                continue;
            }
            String nameB64 = Base64.getEncoder().encodeToString(
                    ( t.name.get() == null ? "" : t.name.get() ).getBytes( StandardCharsets.UTF_8 )
            );
            String daysStr = t.days.stream().map( DayOfWeek::name ).collect( Collectors.joining( "," ) );
            String nextStr = t.nextRing.get() == null ? "" : t.nextRing.get().toString();
            String snoozeStr = t.snoozeUntil.get() == null ? "" : t.snoozeUntil.get().toString();

            sb.append( t.type.name() ).append( '\t' )
                    .append( nameB64 ).append( '\t' )
                    .append( t.time.get() ).append( '\t' )
                    .append( t.date.get() ).append( '\t' )
                    .append( daysStr ).append( '\t' )
                    .append( t.paused.get() ).append( '\t' )
                    .append( t.pausedRemaining.toMillis() ).append( '\t' )
                    .append( nextStr ).append( '\t' )
                    .append( t.snoozeMinutes.get() ).append( '\t' )
                    .append( snoozeStr ).append( '\n' );
        }
        return sb.toString();
    }

    private void loadTools() {
        if ( !Files.exists( savePath ) ) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<String> lines;
        try {
            lines = Files.readAllLines( savePath, StandardCharsets.UTF_8 );
        }
        catch ( IOException e ) {
            e.printStackTrace();
            return;
        }

        for ( String line : lines ) {
            if ( line.isBlank() ) {
                continue;
            }
            String[] p = line.split( "\t", -1 );
            if ( p.length < 10 ) {
                continue;
            }
            try {
                Type type = Type.valueOf( p[ 0 ] );
                Tool t = new Tool( type, audioFX );
                t.name.set( new String( Base64.getDecoder().decode( p[ 1 ] ), StandardCharsets.UTF_8 ) );
                t.time.set( LocalTime.parse( p[ 2 ] ) );
                t.date.set( LocalDate.parse( p[ 3 ] ) );
                t.days.clear();
                if ( !p[ 4 ].isBlank() ) {
                    for ( String d : p[ 4 ].split( "," ) ) {
                        if ( !d.isBlank() ) {
                            t.days.add( DayOfWeek.valueOf( d ) );
                        }
                    }
                }
                t.paused.set( Boolean.parseBoolean( p[ 5 ] ) );
                t.pausedRemaining = Duration.ofMillis( Math.max( 0, Long.parseLong( p[ 6 ] ) ) );
                t.nextRing.set( p[ 7 ].isEmpty() ? null : LocalDateTime.parse( p[ 7 ] ) );
                int snoozeMins = Integer.parseInt( p[ 8 ] );
                t.snoozeMinutes.set( SNOOZE_OPTIONS.contains( snoozeMins ) ? snoozeMins : 5 );
                t.snoozeUntil.set( p[ 9 ].isEmpty() ? null : LocalDateTime.parse( p[ 9 ] ) );

                if ( t.type == Type.ALARM ) {
                    if ( t.snoozeUntil.get() != null && !t.snoozeUntil.get().isAfter( now ) ) {
                        t.snoozeUntil.set( null );
                    }
                    if ( t.nextRing.get() == null || !t.nextRing.get().isAfter( now ) ) {
                        t.nextRing.set( t.nextAlarm( now ) );
                    }
                }
                else {
                    LocalDateTime eff = t.effectiveRing();
                    if ( !t.paused.get() && ( eff == null || !eff.isAfter( now ) ) ) {
                        t.snoozeUntil.set( null );
                        t.finished.set( true );
                        pendingStartupRings.add( t );
                    }
                }

                t.syncSort();
                attachPersistenceListeners( t );
                tools.add( t );
            }
            catch ( Exception ignored ) {
            }
        }

        if ( !pendingStartupRings.isEmpty() ) {
            PauseTransition startupDelay = new PauseTransition( javafx.util.Duration.seconds( 10 ) );
            startupDelay.setOnFinished( e -> {
            List<Tool> toRing = new ArrayList<>( pendingStartupRings );
            pendingStartupRings.clear();
            for ( Tool missed : toRing ) {
                if ( tools.contains( missed ) && missed.finished.get() ) {
                    onRing.accept( missed );
                }
            }
            } );
            startupDelay.play();
        }
    }

    public enum Type {
        ALARM( "Alarm", Color.RED, "kb-tool-cell-alarm", FontAwesomeSolid.BELL, "#f59e0b" ),
        TIMER( "Timer", Color.LIME, "kb-tool-cell-timer", FontAwesomeSolid.HOURGLASS_HALF, "#38bdf8" ),
        REMINDER( "Reminder", Color.CYAN, "kb-tool-cell-reminder", FontAwesomeSolid.STICKY_NOTE, "#a78bfa" );

        public final String label;
        public final Color color;
        public final String cellStyleClass;
        public final FontAwesomeSolid icon;
        public final String accentHex;

        Type( String label, Color color, String cellStyleClass, FontAwesomeSolid icon, String accentHex ) {
            this.label = label;
            this.color = color;
            this.cellStyleClass = cellStyleClass;
            this.icon = icon;
            this.accentHex = accentHex;
        }
    }

    public static final class Tool {
        public final Type type;
        public final StringProperty name = new SimpleStringProperty( "" );
        public final ObjectProperty<LocalTime> time = new SimpleObjectProperty<>( LocalTime.of( 6, 0 ) );
        public final ObjectProperty<LocalDate> date = new SimpleObjectProperty<>( LocalDate.now().plusDays( 1 ) );
        public final Set<DayOfWeek> days = EnumSet.noneOf( DayOfWeek.class );
        public final BooleanProperty paused = new SimpleBooleanProperty( false );
        public final BooleanProperty finished = new SimpleBooleanProperty( false );
        public final ObjectProperty<LocalDateTime> nextRing = new SimpleObjectProperty<>( LocalDateTime.now() );
        public final BooleanProperty expanded = new SimpleBooleanProperty( false );
        public final IntegerProperty snoozeMinutes = new SimpleIntegerProperty( 5 );
        public final ObjectProperty<LocalDateTime> snoozeUntil = new SimpleObjectProperty<>( null );

        final IntegerProperty detailsRevision = new SimpleIntegerProperty( 0 );
        final ObjectProperty<LocalDateTime> sortRing = new SimpleObjectProperty<>( LocalDateTime.now() );
        final BooleanProperty sortActive = new SimpleBooleanProperty( true );
        private final AudioFX audioFX;
        private Duration pausedRemaining = Duration.ZERO;
        private MediaPlayer ringingPlayer;

        private Tool( Type type, AudioFX audioFX ) {
            this.type = type;
            this.audioFX = audioFX;
            nextRing.addListener( ( o, a, b ) -> syncSort() );
            paused.addListener( ( o, a, b ) -> syncSort() );
            finished.addListener( ( o, a, b ) -> syncSort() );
            expanded.addListener( ( o, a, b ) -> syncSort() );
            snoozeUntil.addListener( ( o, a, b ) -> syncSort() );
            initRinging();
            syncSort();
        }

        protected void startRinging() {
            Platform.runLater( () -> {
            if ( ringingPlayer != null ) {
                ringingPlayer.stop();
                ringingPlayer.seek( javafx.util.Duration.ZERO );
                ringingPlayer.play();
            }
            } );
        }

        protected void stopRinging() {
            Platform.runLater( () -> {
            if ( ringingPlayer != null ) {
                ringingPlayer.stop();
            }
            } );
        }

        public void dispose() {
            if ( ringingPlayer != null ) {
                ringingPlayer.stop();
                ringingPlayer.dispose();
                ringingPlayer = null;
            }
        }

        public void initRinging() {
            URL url = getClass().getResource( "/sounds/ringing.wav" );
            if ( url == null ) {
                return;
            }
            try {
                ringingPlayer = new MediaPlayer( new Media( url.toExternalForm() ) );
                ringingPlayer.setCycleCount( MediaPlayer.INDEFINITE );
            }
            catch ( Throwable ignored ) {
                dispose();
            }
        }

        public static Tool create( Type type, LocalDateTime now, AudioFX audioFX ) {
            Tool t = new Tool( type, audioFX );
            switch ( type ) {
                case ALARM -> {
                    t.name.set( "Alarm" );
                    t.time.set( LocalTime.of( 6, 0 ) );
                    t.days.addAll( EnumSet.allOf( DayOfWeek.class ) );
                }
                case TIMER -> {
                    t.name.set( "Timer" );
                    t.time.set( LocalTime.of( 0, 15 ) );
                }
                case REMINDER -> {
                    t.name.set( "Reminder" );
                    t.time.set( LocalTime.of( 6, 0 ) );
                    t.date.set( LocalDate.now().plusDays( 1 ) );
                }
            }
            t.reconfigure( now );
            return t;
        }

        private void syncSort() {
            if ( expanded.get() ) {
                return;
            }
            sortRing.set( nextRing.get() );
            sortActive.set( isActive() );
        }

        public boolean isActive() {
            return !paused.get() && !finished.get();
        }

        public LocalDateTime effectiveRing() {
            return snoozeUntil.get() != null ? snoozeUntil.get() : nextRing.get();
        }

        public void snooze( LocalDateTime now ) {
            Duration len = Duration.ofMinutes( snoozeMinutes.get() );
            if ( paused.get() ) {
                pausedRemaining = len;
            }
            snoozeUntil.set( now.plus( len ) );
            if ( type != Type.ALARM ) {
                finished.set( false );
            }
        }

        public Duration remaining( LocalDateTime now ) {
            if ( finished.get() ) {
                return null;
            }
            if ( paused.get() ) {
                return type == Type.TIMER || snoozeUntil.get() != null ? pausedRemaining : null;
            }
            Duration d = Duration.between( now, effectiveRing() );
            return d.isNegative() ? Duration.ZERO : d;
        }

        double timerProgress( LocalDateTime now ) {
            if ( type != Type.TIMER || finished.get() ) {
                return 0.0;
            }
            Duration total = snoozeUntil.get() != null
                             ? Duration.ofMinutes( Math.max( 1, snoozeMinutes.get() ) )
                             : timerLength();
            long totalMs = total.toMillis();
            if ( totalMs <= 0 ) {
                return 0.0;
            }
            Duration rem = remaining( now );
            if ( rem == null ) {
                return 0.0;
            }
            double ratio = (double) rem.toMillis() / (double) totalMs;
            return Math.max( 0.0, Math.min( 1.0, ratio ) );
        }

        public void reconfigure( LocalDateTime now ) {
            snoozeUntil.set( null );
            finished.set( false );
            switch ( type ) {
                case ALARM -> nextRing.set( nextAlarm( now ) );
                case TIMER -> {
                    Duration len = timerLength();
                    pausedRemaining = len;
                    nextRing.set( now.plus( len ) );
                }
                case REMINDER -> {
                    LocalDateTime when = LocalDateTime.of( date.get(), time.get() );
                    nextRing.set( when );
                    if ( !when.isAfter( now ) ) {
                        finished.set( true );
                    }
                }
            }
        }

        public void setPaused( boolean pause, LocalDateTime now ) {
            if ( audioFX != null ) {
                audioFX.play( pause ? AudioFX.Effect.POWER_DOWN : AudioFX.Effect.POWER_UP, pause ? 0.6 : 1.0 );
            }
            if ( pause == paused.get() || finished.get() ) {
                return;
            }
            if ( pause ) {
                if ( type == Type.TIMER || snoozeUntil.get() != null ) {
                    Duration rest = Duration.between( now, effectiveRing() );
                    pausedRemaining = rest.isNegative() ? Duration.ZERO : rest;
                }
                paused.set( true );
            }
            else {
                if ( snoozeUntil.get() != null ) {
                    snoozeUntil.set( now.plus( pausedRemaining ) );
                    if ( type == Type.ALARM ) {
                        nextRing.set( nextAlarm( now ) );
                    }
                }
                else {
                    switch ( type ) {
                        case ALARM -> nextRing.set( nextAlarm( now ) );
                        case TIMER -> nextRing.set( now.plus( pausedRemaining ) );
                        case REMINDER -> {
                            if ( !nextRing.get().isAfter( now ) ) {
                                finished.set( true );
                            }
                        }
                    }
                }
                paused.set( false );
            }
        }

        boolean tick( LocalDateTime now ) {
            if ( finished.get() ) {
                return false;
            }
            if ( paused.get() ) {
                if ( type == Type.ALARM ) {
                    nextRing.set( nextAlarm( now ) );
                }
                return false;
            }
            if ( now.isBefore( effectiveRing() ) ) {
                return false;
            }
            if ( snoozeUntil.get() != null ) {
                snoozeUntil.set( null );
                if ( type != Type.ALARM ) {
                    finished.set( true );
                }
                return true;
            }
            if ( type == Type.ALARM ) {
                nextRing.set( nextAlarm( now ) );
            }
            else {
                finished.set( true );
            }
            return true;
        }

        private Duration timerLength() {
            LocalTime t = time.get();
            return Duration.ofHours( t.getHour() ).plusMinutes( t.getMinute() );
        }

        private LocalDateTime nextAlarm( LocalDateTime now ) {
            for ( int i = 0; i <= 7; i++ ) {
                LocalDateTime c = LocalDateTime.of( now.toLocalDate().plusDays( i ), time.get() );
                if ( c.isAfter( now ) && ( days.isEmpty() || days.contains( c.getDayOfWeek() ) ) ) {
                    return c;
                }
            }
            return now.plusDays( 1 );
        }
    }

    private final class TimeSpinners extends HBox {
        private final Spinner<Integer> hours;
        private final Spinner<Integer> minutes;
        private final Predicate<LocalTime> accept;
        private LocalTime lastValid;
        private boolean reverting;

        TimeSpinners( LocalTime initial, double size, Predicate<LocalTime> accept ) {
            super( 5 );
            this.accept = accept;
            this.lastValid = initial;
            setAlignment( Pos.CENTER );
            hours = createSpinner( 23, '2', initial.getHour(), size );
            minutes = createSpinner( 59, '5', initial.getMinute(), size );
            hours.setTooltip( new Tooltip( "Hours" ) );
            minutes.setTooltip( new Tooltip( "Minutes" ) );
            hours.getProperties().put( "afterTyped", (Runnable) () -> minutes.getEditor().requestFocus() );
            hours.valueProperty().addListener( ( o, a, b ) -> changed() );
            minutes.valueProperty().addListener( ( o, a, b ) -> changed() );

            Label colon = new Label( ":" );
            colon.getStyleClass().add( "kb-timing-colon" );
            colon.setAlignment( Pos.CENTER );

            getChildren().addAll( hours, colon, minutes );
        }

        private void changed() {
            if ( reverting || hours.getValue() == null || minutes.getValue() == null ) {
                return;
            }
            LocalTime t = LocalTime.of( hours.getValue(), minutes.getValue() );
            if ( accept.test( t ) ) {
                lastValid = t;
            }
            else {
                reverting = true;
                hours.getValueFactory().setValue( lastValid.getHour() );
                minutes.getValueFactory().setValue( lastValid.getMinute() );
                reverting = false;
            }
        }
    }

    private abstract static class Prompt extends VBox {
        Prompt() {
            super( 10 );
            setAlignment( Pos.CENTER_LEFT );
            getStyleClass().add( "kb-tool-prompt" );
        }
    }

    private final class AlarmPrompt extends Prompt {
        AlarmPrompt( Tool tool ) {
            TimeSpinners time = new TimeSpinners( tool.time.get(), SPINNERS_FONT_SIZE, t -> {
            tool.time.set( t );
            tool.reconfigure( LocalDateTime.now() );
            tool.detailsRevision.set( tool.detailsRevision.get() + 1 );
            return true;
            } );

            HBox topRow = new HBox( 10, nameField( tool ), time );
            topRow.setAlignment( Pos.CENTER_LEFT );

            HBox daysRow = new HBox( 5 );
            daysRow.setAlignment( Pos.CENTER );
            DayOfWeek firstDay = WeekFields.of( Locale.US ).getFirstDayOfWeek();

            for ( int i = 0; i < 7; i++ ) {
                DayOfWeek d = firstDay.plus( i );
                String shortName = d.getDisplayName( TextStyle.SHORT, Locale.getDefault() );
                ToggleButton chip = new ToggleButton( shortName );
                chip.getStyleClass().add( "kb-day-chip" );
                chip.setFocusTraversable( false );
                chip.setTooltip( new Tooltip( d.getDisplayName( TextStyle.FULL, Locale.getDefault() ) ) );
                chip.setMinWidth( 0 );
                chip.setMaxWidth( Double.MAX_VALUE );
                HBox.setHgrow( chip, Priority.ALWAYS );
                chip.setSelected( tool.days.contains( d ) );
                chip.selectedProperty().addListener( ( o, was, sel ) -> {
                playFx( AudioFX.Effect.CLICK );
                if ( sel ) {
                    tool.days.add( d );
                }
                else if ( tool.days.size() > 1 ) {
                    tool.days.remove( d );
                }
                else {
                    Platform.runLater( () -> chip.setSelected( true ) );
                    return;
                }
                tool.reconfigure( LocalDateTime.now() );
                tool.detailsRevision.set( tool.detailsRevision.get() + 1 );
                } );
                daysRow.getChildren().add( chip );
            }

            VBox daysBlock = new VBox( 5, caption( "Repeat on" ), daysRow );
            getChildren().addAll( topRow, daysBlock, snoozeRow( tool ) );
        }
    }

    private final class TimerPrompt extends Prompt {
        TimerPrompt( Tool tool ) {
            TimeSpinners time = new TimeSpinners( tool.time.get(), SPINNERS_FONT_SIZE, t -> {
            if ( t.equals( LocalTime.MIDNIGHT ) ) {
                return false;
            }
            tool.time.set( t );
            tool.reconfigure( LocalDateTime.now() );
            tool.detailsRevision.set( tool.detailsRevision.get() + 1 );
            return true;
            } );
            HBox topRow = new HBox( 10, nameField( tool ), time );
            topRow.setAlignment( Pos.CENTER_LEFT );
            getChildren().addAll( topRow, snoozeRow( tool ) );
        }
    }

    private final class ReminderPrompt extends Prompt {
        ReminderPrompt( Tool tool ) {
            TextArea note = new TextArea();
            note.getStyleClass().add( "kb-timing-textarea" );
            note.setWrapText( true );
            note.setFocusTraversable( false );
            note.setPromptText( "Todo note" );
            note.setPrefRowCount( 2 );
            win32Bridge.attachFocus( note );
            note.textProperty().addListener( ( o, was, now ) -> tool.name.set( now ) );
            note.setText( tool.name.get() );

            DatePicker picker = new DatePicker( tool.date.get() );
            picker.getStyleClass().add( "kb-timing-datepicker" );
            StrictDatePicker.install( picker );
            win32Bridge.attachFocus( picker );
            picker.setMaxWidth( Double.MAX_VALUE );
            HBox.setHgrow( picker, Priority.ALWAYS );
            picker.setDayCellFactory( p -> new DateCell() {
                @Override
                public void updateItem( LocalDate d, boolean empty ) {
                    super.updateItem( d, empty );
                    setDisable( empty || d.isBefore( LocalDate.now() ) );
                }
            } );
            picker.valueProperty().addListener( ( o, was, v ) -> {
            if ( v != null ) {
                tool.date.set( v );
                tool.reconfigure( LocalDateTime.now() );
                tool.detailsRevision.set( tool.detailsRevision.get() + 1 );
            }
            } );

            TimeSpinners time = new TimeSpinners( tool.time.get(), SPINNERS_FONT_SIZE, t -> {
            tool.time.set( t );
            tool.reconfigure( LocalDateTime.now() );
            tool.detailsRevision.set( tool.detailsRevision.get() + 1 );
            return true;
            } );

            HBox whenRow = new HBox( 10, picker, time );
            whenRow.setAlignment( Pos.CENTER_LEFT );
            getChildren().addAll( note, whenRow, snoozeRow( tool ) );
        }
    }

    private final class ToolCell extends ListCell<Tool> {
        private final FontIcon typeIcon = FontIcon.of( FontAwesomeSolid.BELL, 15 );
        private final StackPane iconBadge = new StackPane( typeIcon );
        private final Label name = new Label( "" );
        private final Label meta = new Label( "" );
        private final VBox textBox = new VBox( 2, name, meta );
        private final Label remaining = new Label( "" );
        private final ProgressBar timerProgress = new ProgressBar( 1.0 );

        private final FontIcon expandIcon = FontIcon.of( FontAwesomeSolid.ANGLE_DOWN, 13 );
        private final FontIcon pauseIcon = FontIcon.of( FontAwesomeSolid.PAUSE, 12 );
        private final FontIcon playIcon = FontIcon.of( FontAwesomeSolid.PLAY, 12, Color.BLACK );
        private final Key expandBtn = new Key( expandIcon, true, "Show or Hide Details" );
        private final Key pauseBtn = new Key( pauseIcon, true, "Pause or Resume" );
        private final Key deleteBtn = new Key( "\u274C", false, Color.RED, "Delete" );
        private final HBox actions = new HBox( 4, expandBtn, pauseBtn, deleteBtn );
        private final HBox row;
        private final VBox summaryBox = new VBox( 6 );
        private final VBox content = new VBox( 0 );
        private final Tooltip tooltip = new Tooltip();
        private boolean tooltipInstalled;

        private Tool boundTool;
        private final InvalidationListener tooltipListener = obs -> {
        if ( boundTool != null && getItem() == boundTool && !isEmpty() ) {
            tooltip.setText( describe( boundTool ) );
            meta.setText( metaText( boundTool, LocalDateTime.now() ) );
        }
        };

        private Tool configTool;
        private Node configNode;

        ToolCell() {
            liveCells.add( this );
            setContentDisplay( ContentDisplay.GRAPHIC_ONLY );
            setPrefWidth( 0 );
            getStyleClass().add( "kb-tool-cell" );
            setContextMenu( null );
            addEventFilter( ContextMenuEvent.CONTEXT_MENU_REQUESTED, e -> {
            if ( isEmpty() || getItem() == null ) {
                e.consume();
            }
            } );

            if ( audioFX != null ) {
                expandBtn.setAudioFX( audioFX );
                pauseBtn.setAudioFX( audioFX );
                deleteBtn.setAudioFX( audioFX );
            }
            lockRoundKey( expandBtn, 25 );
            lockRoundKey( pauseBtn, 25 );
            lockRoundKey( deleteBtn, 25 );

            typeIcon.getStyleClass().add( "kb-tool-type-icon" );
            typeIcon.setMouseTransparent( true );
            iconBadge.getStyleClass().add( "kb-tool-icon-badge" );
            iconBadge.setMinSize( 32, 32 );
            iconBadge.setPrefSize( 32, 32 );
            iconBadge.setMaxSize( 32, 32 );
            iconBadge.setMouseTransparent( true );

            name.getStyleClass().add( "kb-tool-name" );
            name.setMinWidth( 0 );
            name.setMaxWidth( Double.MAX_VALUE );
            meta.getStyleClass().add( "kb-tool-meta" );
            meta.setMinWidth( 0 );
            meta.setMaxWidth( Double.MAX_VALUE );
            textBox.setAlignment( Pos.CENTER_LEFT );
            textBox.setMinWidth( 0 );
            HBox.setHgrow( textBox, Priority.ALWAYS );
            textBox.setMouseTransparent( true );

            remaining.getStyleClass().add( "kb-tool-remaining" );
            remaining.setMinWidth( Region.USE_PREF_SIZE );
            remaining.setMouseTransparent( true );

            actions.setAlignment( Pos.CENTER_RIGHT );
            actions.setFillHeight( false );
            actions.setMinWidth( Region.USE_PREF_SIZE );

            row = new HBox( 8, iconBadge, textBox, remaining, actions );
            row.setAlignment( Pos.CENTER_LEFT );
            row.setFillHeight( false );

            timerProgress.getStyleClass().add( "kb-tool-progress" );
            timerProgress.setMaxWidth( Double.MAX_VALUE );
            timerProgress.setMouseTransparent( true );
            timerProgress.setVisible( false );
            timerProgress.setManaged( false );

            summaryBox.getChildren().addAll( row, timerProgress );
            summaryBox.getStyleClass().add( "kb-tool-summary" );
            content.getChildren().add( summaryBox );
            content.prefWidthProperty().bind( widthProperty().subtract( 34 ) );

            pauseBtn.onProperty.addListener( ( observable, oldValue, newValue ) -> syncPauseIcon() );
            if ( buttonColor != null ) {
                applyButtonTheme( buttonColor );
            }

            expandBtn.setOnClick( e -> {
            Tool t = getItem();
            if ( t != null ) {
                boolean exp = expandBtn.isOn();
                expandIcon.setRotate( exp ? 180 : 0 );
                setExpanded( t, exp );
            }
            } );
            pauseBtn.setOnClick( e -> {
            Tool t = getItem();
            if ( t != null ) {
                t.setPaused( pauseBtn.isOn(), LocalDateTime.now() );
            }
            } );
            deleteBtn.setOnClick( e -> {
            deleteBtn.stopHoldTimer();
            if ( e.getButton() == MouseButton.PRIMARY ) {
                Platform.runLater( () -> confirmDelete( getItem() ) );
            }
            } );
        }

        private void bindTooltipListeners( Tool t ) {
            if ( boundTool != null ) {
                boundTool.name.removeListener( tooltipListener );
                boundTool.time.removeListener( tooltipListener );
                boundTool.date.removeListener( tooltipListener );
                boundTool.nextRing.removeListener( tooltipListener );
                boundTool.snoozeMinutes.removeListener( tooltipListener );
                boundTool.snoozeUntil.removeListener( tooltipListener );
                boundTool.paused.removeListener( tooltipListener );
                boundTool.finished.removeListener( tooltipListener );
                boundTool.detailsRevision.removeListener( tooltipListener );
                boundTool = null;
            }
            if ( t != null ) {
                boundTool = t;
                t.name.addListener( tooltipListener );
                t.time.addListener( tooltipListener );
                t.date.addListener( tooltipListener );
                t.nextRing.addListener( tooltipListener );
                t.snoozeMinutes.addListener( tooltipListener );
                t.snoozeUntil.addListener( tooltipListener );
                t.paused.addListener( tooltipListener );
                t.finished.addListener( tooltipListener );
                t.detailsRevision.addListener( tooltipListener );
                tooltip.setText( describe( t ) );
            }
        }

        private void applyStyle() {
            getStyleClass().removeAll(
                    Type.ALARM.cellStyleClass, Type.TIMER.cellStyleClass, Type.REMINDER.cellStyleClass,
                    "kb-tool-paused", "kb-tool-finished", "kb-tool-snoozed"
            );
            Tool t = getItem();
            if ( !isEmpty() && t != null ) {
                getStyleClass().add( t.type.cellStyleClass );
                if ( t.finished.get() ) {
                    getStyleClass().add( "kb-tool-finished" );
                }
                else if ( t.paused.get() ) {
                    getStyleClass().add( "kb-tool-paused" );
                }
                if ( t.snoozeUntil.get() != null && !t.finished.get() ) {
                    getStyleClass().add( "kb-tool-snoozed" );
                }
            }
        }

        private Prompt createPrompt( Tool t ) {
            return switch ( t.type ) {
                case ALARM -> new AlarmPrompt( t );
                case TIMER -> new TimerPrompt( t );
                case REMINDER -> new ReminderPrompt( t );
            };
        }

        private void showConfig( Tool t ) {
            clearConfig();
            configNode = createPrompt( t );
            boolean paused = t.paused.get();
            configNode.setDisable( paused );
            configNode.setOpacity( paused ? 0.55 : 1.0 );
            configTool = t;
            content.getChildren().add( configNode );
        }

        private void clearConfig() {
            if ( configNode != null ) {
                content.getChildren().remove( configNode );
            }
            configNode = null;
            configTool = null;
        }

        void updateTexts( LocalDateTime now ) {
            Tool t = getItem();
            if ( t == null || isEmpty() ) {
                return;
            }
            remaining.setText( remainingText( t, now ) );
            meta.setText( metaText( t, now ) );

            boolean showBar = t.type == Type.TIMER && !t.finished.get();
            timerProgress.setVisible( showBar );
            timerProgress.setManaged( showBar );
            if ( showBar ) {
                timerProgress.setProgress( t.timerProgress( now ) );
            }
        }

        private void syncPauseIcon() {
            boolean paused = pauseBtn.isOn();
            FontIcon icon = paused ? playIcon : pauseIcon;
            pauseBtn.primaryLabel.setGraphic( icon );
            icon.setIconColor( paused ? Utils.contrastInk( pauseBtn.getOnColor() ) : pauseBtn.tcp );
        }

        void applyButtonTheme( Color color ) {
            if ( color == null ) {
                return;
            }
            boolean darker = Utils.contrastInk( color ).getRed() >= 0.5;
            expandBtn.setBackgroundColor( color, darker, expandBtn.radius ).applyAutoContrast( color );
            pauseBtn.setBackgroundColor( color, darker, pauseBtn.radius ).applyAutoContrast( color );
            deleteBtn.setBackgroundColor( color, darker, deleteBtn.radius ).tcp( darker ? Color.web( "#f87171" ) : Color.web( "#dc2626" ) );
            syncPauseIcon();
        }

        @Override
        protected void updateItem( Tool t, boolean empty ) {
            super.updateItem( t, empty );
            if ( empty || t == null ) {
                bindTooltipListeners( null );
                if ( tooltipInstalled ) {
                    Tooltip.uninstall( summaryBox, tooltip );
                    tooltipInstalled = false;
                }
                setGraphic( null );
                setContextMenu( null );
                clearConfig();
                applyStyle();
                return;
            }

            bindTooltipListeners( t );
            if ( !tooltipInstalled ) {
                Tooltip.install( summaryBox, tooltip );
                tooltipInstalled = true;
            }
            typeIcon.setIconCode( t.type.icon );
            typeIcon.setIconColor( Color.web( t.type.accentHex ) );
            name.setText( displayName( t ) );

            boolean paused = t.paused.get();
            pauseBtn.setOnExternaly( paused );
            syncPauseIcon();
            pauseBtn.setDisable( t.finished.get() );
            pauseBtn.setOpacity( t.finished.get() ? 0.40 : 1.0 );

            double dim = t.isActive() ? 1.0 : 0.60;
            iconBadge.setOpacity( dim );
            textBox.setOpacity( dim );
            remaining.setOpacity( t.isActive() ? 1.0 : 0.72 );
            timerProgress.setOpacity( t.isActive() ? 1.0 : 0.45 );

            boolean exp = t.expanded.get();
            expandBtn.setOnExternaly( exp );
            expandIcon.setRotate( exp ? 180 : 0 );
            if ( exp ) {
                if ( configTool != t || configNode == null ) {
                    showConfig( t );
                }
                if ( configNode != null ) {
                    configNode.setDisable( paused );
                    configNode.setOpacity( paused ? 0.55 : 1.0 );
                }
            }
            else {
                clearConfig();
            }
            updateTexts( LocalDateTime.now() );
            setGraphic( content );
            applyStyle();
        }
    }
}
