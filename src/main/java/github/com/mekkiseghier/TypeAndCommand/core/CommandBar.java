package github.com.mekkiseghier.TypeAndCommand.core;

import com.sun.jna.platform.win32.WinDef;
import github.com.mekkiseghier.TypeAndCommand.bridge.BridgeEntryImporter;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandHub;
import github.com.mekkiseghier.TypeAndCommand.bridge.TypeAndCommandInstaller;
import github.com.mekkiseghier.TypeAndCommand.bridge.CustomBridgeRunner;
import github.com.mekkiseghier.TypeAndCommand.input.Key;
import github.com.mekkiseghier.TypeAndCommand.input.KeyMap;
import github.com.mekkiseghier.TypeAndCommand.input.KeySender;
import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager;
import github.com.mekkiseghier.TypeAndCommand.licensing.LicenseManager.LicenseState;
import github.com.mekkiseghier.TypeAndCommand.ui.ResizableDraggable;
import github.com.mekkiseghier.TypeAndCommand.ui.dialogs.AiEntriesPane;
import github.com.mekkiseghier.TypeAndCommand.ui.dialogs.BridgeConfigPane;
import github.com.mekkiseghier.TypeAndCommand.ui.dialogs.EntryDialog;
import github.com.mekkiseghier.TypeAndCommand.util.AudioFX;
import github.com.mekkiseghier.TypeAndCommand.util.TextMeasurer;
import github.com.mekkiseghier.TypeAndCommand.util.Utils;
import github.com.mekkiseghier.TypeAndCommand.win32.Win32Bridge;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.kordamp.ikonli.fontawesome6.FontAwesomeSolid;
import org.kordamp.ikonli.javafx.FontIcon;

import java.awt.Robot;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.stream.Collectors;

/**
 * Instance-owned command bar, launcher strip, group switcher, and entry dialogs coordinator.
 */
public final class CommandBar {
    private static final PseudoClass KB_ACTIVE = PseudoClass.getPseudoClass( "kb-active" );
    private static final PseudoClass DESC_MODE = PseudoClass.getPseudoClass( "desc-mode" );
    private static final PseudoClass TYPE_MODE = PseudoClass.getPseudoClass( "type-mode" );
    private static final PseudoClass NO_MATCH = PseudoClass.getPseudoClass( "no-match" );
    private static final PseudoClass SOLID_STYLE = PseudoClass.getPseudoClass( "solid-style" );
    private static final double BUTTON_FONT_SIZE = 12;
    private static final double BUTTON_EXTRA_SPACE = 22;
    private static final double GUI_CELL_HEIGHT = 25;

    private final Stage stage;
    private final Pane kbp;
    private final ObjectProperty<App> activeAppProperty;
    private final ObjectProperty<Gui> guiProperty;
    private final BooleanProperty hostConnected;
    private final StringProperty hostStatus;
    private final Function<String, App> appResolver;
    private final Win32Bridge win32Bridge;
    private final KeySender keySender;
    private final AudioFX audioFX;
    private final TextMeasurer textMeasurer;
    private final TypeAndCommandHub hub;
    private final TypeAndCommandInstaller installer;
    private final ExecutorService commandsExecutor;
    private final Robot robot;
    private final IntSupplier delayDurationMillisSupplier;
    private final IntSupplier pasteSettleMsSupplier;

    public final HBox kbBar = new HBox( 6 );
    public final TextField filter = new TextField();
    public final HBox top10Box = new HBox( 4 );
    public final Button moreButton = new Button( "\u2795" );
    public final ListView<Entry> moreButtonsListView = new ListView<>();
    public final StackPane moreBtnPane = new StackPane( moreButtonsListView );
    public final ObservableList<Entry> entries = FXCollections.observableArrayList();
    public final FilteredList<Entry> filtered = new FilteredList<>( entries, e -> true );
    public final SortedList<Entry> sorted = new SortedList<>(
            filtered, ( a, b ) -> Long.compare( b.getLast_usage(), a.getLast_usage() )
    );
    public final Key guiButton = new Key( "Default", "" );
    private final TextField inlineGuiRenameField = new TextField();
    private final PauseTransition guiClickDelay = new PauseTransition( Duration.millis( 210 ) );
    private boolean inlineRenaming = false;
    private long inlineRenameStartedNs = 0L;
    private Gui inlineRenameTarget = null;
    public final ListView<Gui> guisListView = new ListView<>();
    public final StackPane guiSug = new StackPane( guisListView );
    public final Label renameGroupTitleLabel = new Label( "Rename Group" );
    public final Label renameGroupCloseLabel = new Label( "X" );
    public final HBox renameGroupBar = new HBox( 8, renameGroupTitleLabel, renameGroupCloseLabel );
    public final VBox renameGroupDialog = new VBox( 8 );
    public final TextField renameGroupTextfield = new TextField();
    private final FontIcon bridgeIcon = FontIcon.of( FontAwesomeSolid.UNLINK, 10, Color.WHITE );
    public final Key bridgeStatueButton = new Key( bridgeIcon, false, "" );
    public final Tooltip bridgeTooltip = new Tooltip();
    private final Tooltip moreTooltip = new Tooltip( "Show Extra Buttons" );

    private final Label emptyTop10Label = new Label();
    private final Label trialDaysLabel = new Label();
    private final Key toolsMenuBtn = new Key( FontIcon.of( FontAwesomeSolid.BARS, 12 ), false, "Tools Menu" );
    private final VBox toolsMenuBox = new VBox( 5 );
    private final HBox infoMenuBox = new HBox( 5 );
    private final Key infoMenuBtn;
    private final List<Key> minimizedToolKeys;
    private final Pane expandedToolsParent;

    public final BridgeConfigPane bridgeConfigPane;
    public final EntryDialog entryDialog;
    public final AiEntriesPane aiEntriesPane;

    private final Map<Entry, Key> entryButtonCache = new IdentityHashMap<>();
    private final ObjectProperty<Entry> highlightedEntry = new SimpleObjectProperty<>();
    private int selectedCandidateIndex = 0;
    private int visibleTopCount = 0;
    private boolean morePaneOpenedByKeyboard = false;
    private boolean filterInputActive = false;
    private final ContextMenu cmdCm;
    private ContextMenu guiCm;
    public enum FilterMatchMode {
        EXACT_PHRASE( "Exact Phrase (Literal)" ),
        SMART( "Smart (Literal + Initials)" ),
        MULTI_WORD( "Multi-Word (Any Order)" );

        private final String label;

        FilterMatchMode( String label ) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum FilterVisualStyle {
        GLOW( "Subtle Border & Tint" ),
        SOLID( "Solid Fill" );

        private final String label;

        FilterVisualStyle( String label ) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum FilterSortMode {
        BEST_MATCH( "Best Match + Recent" ),
        RECENT( "Most Recent First" ),
        ALPHA( "Alphabetical (A–Z)" );

        private final String label;

        FilterSortMode( String label ) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public record FilterConfig(
            boolean descriptionModeEnabled,
            String descriptionPrefix,
            FilterMatchMode matchMode,
            boolean typePrefixesEnabled,
            boolean caseSensitive,
            boolean clearAfterRun,
            FilterSortMode sortMode,
            FilterVisualStyle visualStyle
    ) {
        public static final FilterConfig DEFAULTS = new FilterConfig(
                true, ".", FilterMatchMode.SMART, true, false, false,
                FilterSortMode.BEST_MATCH, FilterVisualStyle.GLOW
        );

        public FilterConfig {
            String trimmed = descriptionPrefix == null ? "" : descriptionPrefix.trim();
            descriptionPrefix = trimmed.isEmpty() ? "." : trimmed.substring( 0, 1 );
            if ( matchMode == null ) {
                matchMode = FilterMatchMode.SMART;
            }
            if ( sortMode == null ) {
                sortMode = FilterSortMode.BEST_MATCH;
            }
            if ( visualStyle == null ) {
                visualStyle = FilterVisualStyle.GLOW;
            }
        }
    }

    private record ParsedQuery(
            Class<? extends Entry> typeFilter,
            boolean descMode,
            String text
    ) {
        boolean hasTypeFilter() {
            return typeFilter != null;
        }
    }

    private Color buttonColor;
    private boolean boldButtons = false;
    private FilterConfig filterConfig = FilterConfig.DEFAULTS;

    private boolean selectingGui = false;
    private boolean syncingRenameField = false;
    private Gui boundGui = null;
    private Gui renamingTarget = null;
    private final ListChangeListener<Entry> boundGuiEntriesListener = c -> {
    if ( boundGui != null ) {
        Runnable sync = () -> {
        entries.setAll( boundGui.entries );
        pruneCache();
        };
        if ( Platform.isFxApplicationThread() ) {
            sync.run();
        }
        else {
            Platform.runLater( sync );
        }
    }
    };

    public CommandBar(
            Stage primaryStage,
            Group globalPane,
            Pane kbp,
            VBox keyboard,
            HBox container,
            Scene scene,
            double keyboardHeight,
            ObjectProperty<App> activeAppProperty,
            ObjectProperty<Gui> guiProperty,
            BooleanProperty hostConnected,
            StringProperty hostStatus,
            Function<String, App> appResolver,
            Win32Bridge win32Bridge,
            KeySender keySender,
            KeyMap keyMap,
            AudioFX audioFX,
            TextMeasurer textMeasurer,
            TypeAndCommandHub hub,
            TypeAndCommandInstaller installer,
            CustomBridgeRunner customBridgeRunner,
            BridgeEntryImporter entryImporter,
            ExecutorService commandsExecutor,
            Robot robot,
            IntSupplier delayDurationMillisSupplier,
            IntSupplier pasteSettleMsSupplier,
            Runnable onExitRequested
    ) {
        this.stage = Objects.requireNonNull( primaryStage, "primaryStage" );
        this.kbp = Objects.requireNonNull( kbp, "kbp" );
        this.activeAppProperty = Objects.requireNonNull( activeAppProperty, "activeAppProperty" );
        this.guiProperty = Objects.requireNonNull( guiProperty, "guiProperty" );
        this.hostConnected = Objects.requireNonNull( hostConnected, "hostConnected" );
        this.hostStatus = Objects.requireNonNull( hostStatus, "hostStatus" );
        this.appResolver = Objects.requireNonNull( appResolver, "appResolver" );
        this.win32Bridge = Objects.requireNonNull( win32Bridge, "win32Bridge" );
        this.keySender = Objects.requireNonNull( keySender, "keySender" );
        this.audioFX = audioFX;
        this.textMeasurer = Objects.requireNonNull( textMeasurer, "textMeasurer" );
        this.hub = Objects.requireNonNull( hub, "hub" );
        this.installer = Objects.requireNonNull( installer, "installer" );
        this.commandsExecutor = Objects.requireNonNull( commandsExecutor, "commandsExecutor" );
        this.robot = robot;
        this.delayDurationMillisSupplier = delayDurationMillisSupplier;
        this.pasteSettleMsSupplier = pasteSettleMsSupplier;

        this.infoMenuBtn = keyMap.infoMenuBtn;
        this.minimizedToolKeys = List.of(
                keyMap.pinButton,
                keyMap.clipboardBtn,
                keyMap.ssvBtn,
                keyMap.notePadBtn,
                keyMap.diagramBtn,
                keyMap.timeBtn,
                keyMap.settingsBtn,
                keyMap.infoMenuBtn
        );
        this.expandedToolsParent = keyMap.pinButton.getParent() instanceof Pane p ? p : null;

        this.bridgeConfigPane = new BridgeConfigPane(
                globalPane, kbp, installer, customBridgeRunner, this::refreshBridgeStatus, audioFX, win32Bridge
        );
        this.aiEntriesPane = new AiEntriesPane(
                globalPane, activeAppProperty, installer, entryImporter, audioFX
        );
        this.entryDialog = new EntryDialog( globalPane, win32Bridge, this );

        filter.focusedProperty().addListener( ( obs, oldV, newV ) -> {
        updateFilterStyle();
        if ( Boolean.TRUE.equals( newV ) && ( selectedCandidateIndex < 0 || selectedCandidateIndex >= sorted.size() ) ) {
            selectedCandidateIndex = 0;
        }
        updateCandidateHighlight();
        } );
        win32Bridge.kbForegroundProperty().addListener( ( obs, oldV, newV ) -> updateFilterStyle( Boolean.TRUE.equals( newV ) ) );
        updateFilterStyle();
        activeAppProperty.addListener( ( obs, oldApp, newApp ) -> {
        if ( !Objects.equals( oldApp, newApp ) ) {
            Runnable clearFilter = filter::clear;
            if ( Platform.isFxApplicationThread() ) {
                clearFilter.run();
            }
            else {
                Platform.runLater( clearFilter );
            }
        }
        } );
        guiProperty.addListener( ( obs, oldSub, newSub ) -> syncSelectedGui( newSub ) );

        keyMap.middleButtonModeButton.setOnClick( event ->
                keyMap.middleButtonModeButton.primaryLabel.setGraphic(
                        keyMap.middleButtonModeButton.isOn()
                        ? keyMap.middleButtonModeButtonIconActivated
                        : keyMap.middleButtonModeButtonIconPassive
                )
        );
        keyMap.middleButtonModeButton.setOnExternaly( true );
        keyMap.pinButton.onProperty.addListener( ( observable, oldValue, newValue ) -> {
        WinDef.HWND target = win32Bridge.getUnderlayingHwnd();
        if ( newValue && win32Bridge.isWindowAlive( target ) && !Objects.equals( target, win32Bridge.getKbHwnd() ) ) {
            win32Bridge.pinnedHwndProperty().setValue( target );
        }
        else {
            if ( newValue ) {
                keyMap.pinButton.setOnExternaly( false );
            }
            win32Bridge.pinnedHwndProperty().setValue( null );
        }
        } );

        if ( audioFX != null ) {
            bridgeStatueButton.setAudioFX( audioFX );
        }
        bridgeStatueButton.s( 24, 24 ).centerPrimary();
        bridgeStatueButton.setMaxSize( 24, 24 );
        bridgeStatueButton.setCursor( Cursor.HAND );
        bridgeStatueButton.setOnClick( event -> {
        if ( event.getButton() != MouseButton.PRIMARY ) {
            return;
        }
        bridgeConfigPane.rebuild( getApp() );
        showDialog( bridgeConfigPane );
        event.consume();
        } );
        updateCrownIcon();

        emptyTop10Label.setMouseTransparent( true );
        emptyTop10Label.getStyleClass().add( "kb-empty-bar-hint" );
        emptyTop10Label.setFont( Font.font( "Segoe UI", FontPosture.ITALIC, BUTTON_FONT_SIZE ) );
        emptyTop10Label.setMinWidth( 0 );
        emptyTop10Label.setMaxWidth( Double.MAX_VALUE );

        entries.addListener( (ListChangeListener<Entry>) c -> updateSuggestionUI() );
        top10Box.widthProperty().addListener( ( obs, oldW, newW ) -> updateSuggestionUI() );

        filter.getStyleClass().add( "kb-filter" );
        filter.setPromptText( "Search..." );
        updateFilterTooltip();
        filter.addEventFilter( KeyEvent.KEY_PRESSED, event -> {
        KeyCode code = event.getCode();
        if ( code == KeyCode.ENTER ) {
            if ( sorted.isEmpty() ) {
                if ( filter.getText() != null && !filter.getText().isEmpty() ) {
                    filter.setText( "" );
                }
                event.consume();
                return;
            }
            int idx = ( selectedCandidateIndex >= 0 && selectedCandidateIndex < sorted.size() )
                      ? selectedCandidateIndex
                      : 0;
            moreBtnPane.setVisible( false );
            morePaneOpenedByKeyboard = false;
            sorted.get( idx ).execute( this, true );
            maybeClearFilterAfterRun();
            event.consume();
        }
        else if ( code == KeyCode.ESCAPE ) {
            if ( filter.getText() != null && !filter.getText().isEmpty() ) {
                filter.clear();
                moreBtnPane.setVisible( false );
                morePaneOpenedByKeyboard = false;
                event.consume();
            }
            else if ( moreBtnPane.isVisible() ) {
                moreBtnPane.setVisible( false );
                morePaneOpenedByKeyboard = false;
                event.consume();
            }
        }
        else if ( code == KeyCode.DOWN || ( code == KeyCode.TAB && !event.isShiftDown() ) ) {
            if ( !sorted.isEmpty() ) {
                moveCandidateSelection( 1 );
            }
            event.consume();
        }
        else if ( code == KeyCode.UP || ( code == KeyCode.TAB && event.isShiftDown() ) ) {
            if ( !sorted.isEmpty() ) {
                moveCandidateSelection( -1 );
            }
            event.consume();
        }
        } );
        filter.addEventHandler( MouseEvent.MOUSE_PRESSED, event -> activateCommandLine() );
        top10Box.getStyleClass().add( "kb-top10-box" );
        top10Box.setAlignment( Pos.CENTER_LEFT );
        top10Box.setMinWidth( 0 );
        HBox.setHgrow( top10Box, Priority.ALWAYS );

        if ( audioFX != null ) {
            toolsMenuBtn.setAudioFX( audioFX );
        }
        toolsMenuBtn.setVisible( false );
        toolsMenuBtn.setManaged( false );
        toolsMenuBtn.setOnClick( event -> {
        if ( event.getButton() != MouseButton.PRIMARY ) {
            return;
        }
        if ( toolsMenuBox.isVisible() ) {
            toolsMenuBox.setVisible( false );
            infoMenuBox.setVisible( false );
        }
        else {
            showToolsMenu( globalPane );
        }
        event.consume();
        } );

        toolsMenuBox.getStyleClass().addAll( "kb-outer-pane", "kb-tools-menu-pane" );
        toolsMenuBox.setAlignment( Pos.CENTER );
        toolsMenuBox.setManaged( false );
        toolsMenuBox.setVisible( false );
        if ( !globalPane.getChildren().contains( toolsMenuBox ) ) {
            globalPane.getChildren().add( toolsMenuBox );
        }

        infoMenuBox.getStyleClass().addAll( "kb-outer-pane", "kb-tools-menu-pane" );
        infoMenuBox.setAlignment( Pos.CENTER );
        infoMenuBox.setManaged( false );
        infoMenuBox.setVisible( false );
        infoMenuBox.getChildren().setAll(
                keyMap.layoutModeBtn,
                keyMap.emojiBtn,
                keyMap.helpBtn,
                keyMap.aboutBtn,
                keyMap.licensesBtn
        );
        if ( !globalPane.getChildren().contains( infoMenuBox ) ) {
            globalPane.getChildren().add( infoMenuBox );
        }

        infoMenuBox.visibleProperty().addListener( ( obs, oldV, visible ) -> {
        if ( !visible ) {
            updateInfoMenuArrow( false );
        }
        } );
        updateInfoMenuArrow( false );

        keyMap.infoMenuBtn.setOnClick( event -> {
        if ( !LicenseManager.getInstance().isAllowed() || event.getButton() != MouseButton.PRIMARY ) {
            return;
        }
        if ( infoMenuBox.isVisible() ) {
            infoMenuBox.setVisible( false );
        }
        else {
            showInfoMenu( globalPane );
        }
        event.consume();
        } );

        trialDaysLabel.getStyleClass().add( "kb-trial-badge" );
        trialDaysLabel.setMinWidth( Region.USE_PREF_SIZE );
        trialDaysLabel.setCursor( Cursor.DEFAULT );
        trialDaysLabel.setVisible( false );
        trialDaysLabel.setManaged( false );
        LicenseManager.getInstance().stateProperty().addListener( ( obs, oldV, newV ) -> updateTrialBadge() );
        LicenseManager.getInstance().trialDaysRemainingProperty().addListener( ( obs, oldV, newV ) -> updateTrialBadge() );
        updateTrialBadge();

        kbBar.getStyleClass().add( "kb-bar" );
        kbBar.setMinHeight( 32 );
        kbBar.setPrefHeight( 32 );
        kbBar.setAlignment( Pos.CENTER_LEFT );
        HBox.setHgrow( kbBar, Priority.ALWAYS );
        kbBar.getChildren().setAll(
                bridgeStatueButton, guiButton, filter, top10Box, moreButton,
                trialDaysLabel, toolsMenuBtn, keyMap.middleButtonModeButton, keyMap.minimizeBtn, keyMap.exitBtn
        );
        moreButton.getStyleClass().add( "kb-more-btn" );
        moreButton.setFocusTraversable( false );
        moreButton.setTooltip( moreTooltip );
        moreButtonsListView.setFocusTraversable( false );
        for ( Key roundKey : List.of( toolsMenuBtn, keyMap.middleButtonModeButton, keyMap.minimizeBtn, keyMap.exitBtn ) ) {
            roundKey.s( 24, 24 ).centerPrimary();
            roundKey.setMaxSize( 24, 24 );
        }
        keyMap.exitBtn.getStyleClass().add( "kb-exit-key" );
        keyMap.exitBtn.setOnClick( event -> {
        if ( onExitRequested != null ) {
            onExitRequested.run();
        }
        } );
        keyMap.minimizeBtn.setOnClick( event -> {
        if ( audioFX != null ) {
            audioFX.play( AudioFX.Effect.JUMP, 0.5 );
        }
        infoMenuBox.setVisible( false );
        double visualTopBefore = kbp.localToParent( 0, 0 ).getY();
        if ( keyMap.minimizeBtn.isOn() ) {
            keyboard.getChildren().remove( container );
            double barH = kbBar.getHeight();
            keyboard.setPrefHeight( barH );
            kbp.setPrefHeight( barH );
            toolsMenuBox.getChildren().setAll( minimizedToolKeys );
            toolsMenuBtn.setVisible( true );
            toolsMenuBtn.setManaged( true );
        }
        else {
            toolsMenuBox.setVisible( false );
            toolsMenuBtn.setVisible( false );
            toolsMenuBtn.setManaged( false );
            if ( expandedToolsParent != null ) {
                expandedToolsParent.getChildren().setAll( minimizedToolKeys );
            }
            if ( !keyboard.getChildren().contains( container ) ) {
                keyboard.getChildren().add( container );
            }
            keyboard.setPrefHeight( keyboardHeight );
            kbp.setPrefHeight( keyboardHeight );
        }
        kbp.applyCss();
        kbp.layout();
        double visualTopAfter = kbp.localToParent( 0, 0 ).getY();
        if ( Math.abs( visualTopBefore - visualTopAfter ) > 0.01 ) {
            kbp.setLayoutY( kbp.getLayoutY() + ( visualTopBefore - visualTopAfter ) );
        }
        keyMap.minimizeBtn.primaryLabel.setGraphic( keyMap.minimizeBtn.isOn() ? keyMap.maxSymbol : keyMap.minSymbol );
        } );

        guisListView.getSelectionModel().selectedItemProperty().addListener( ( observable, oldValue, newValue ) -> {
        if ( selectingGui || newValue == null ) {
            return;
        }
        guiProperty.setValue( newValue );
        } );

        MenuItem addShortcutMI = new MenuItem("Add Shortcut Button");
        addShortcutMI.setOnAction(event -> {
        if (ensureSelectedGui() == null) {
            return;
        }
        ShortcutEntry entry = new ShortcutEntry();
        entry.setName(createNewName("Shortcut ", getButtonsNames()));
        addEntryToSelectedGui(entry);
        });

        MenuItem addTextMI = new MenuItem("Add Text Button");
        addTextMI.setOnAction(event -> {
        if (ensureSelectedGui() == null) {
            return;
        }
        TextEntry entry = new TextEntry("Text1", "");
        entry.setName(createNewName("Text ", getButtonsNames()));
        addEntryToSelectedGui(entry);
        });

        MenuItem addCommandMI = new MenuItem("Add Command Button");
        addCommandMI.setOnAction(event -> {
        App app = getApp();
        if (app == null) {
            return;
        }
        if ( !installer.hasBridge( app ) ) {
            bridgeConfigPane.rebuild(app);
            showDialog(bridgeConfigPane);
        } else if (ensureSelectedGui() != null) {
            String defaultKind = app.kinds.isEmpty() ? "command" : app.kinds.getFirst();
            CommandEntry entry = new CommandEntry(app.path, defaultKind, "");
            entry.setName(createNewName("Command ", getButtonsNames()));
            addEntryToSelectedGui(entry);
        }
        });

        MenuItem addFromAiMI = new MenuItem("Add From AI");
        addFromAiMI.setOnAction(event -> {
        App app = getApp();
        if (app == null) {
            return;
        }
        ensureSelectedGui();
        aiEntriesPane.setApp(app);
        showDialog(aiEntriesPane);
        });

        MenuItem clearAllCmdMI = new MenuItem( "Clear All" );
        clearAllCmdMI.setOnAction( event -> confirmClearAllButtons() );

        cmdCm = new ContextMenu(
                addShortcutMI, addTextMI, addCommandMI, addFromAiMI,
                new SeparatorMenuItem(), clearAllCmdMI
        );

        cmdCm.getStyleClass().add( "kb-context-menu" );

        top10Box.setOnContextMenuRequested( event -> {
        if ( event.getTarget() == top10Box ) {
            Gui selected = guiProperty.getValue();
            clearAllCmdMI.setDisable( selected == null || selected.entries.isEmpty() );
            cmdCm.show( top10Box, event.getScreenX(), event.getScreenY() );
            event.consume();
        }
        } );
        top10Box.addEventHandler( MouseEvent.MOUSE_PRESSED, event -> cmdCm.hide() );

        moreButton.setOnAction( e -> {
        if ( !moreBtnPane.isVisible() && !moreButtonsListView.getItems().isEmpty() ) {
            morePaneOpenedByKeyboard = false;
            showMorePane();
        }
        else {
            moreBtnPane.setVisible( false );
            morePaneOpenedByKeyboard = false;
        }
        } );
        moreButtonsListView.getStyleClass().add( "kb-more-list" );
        moreBtnPane.getStyleClass().addAll( "kb-outer-pane", "kb-more-pane" );
        moreBtnPane.setMinSize( Region.USE_PREF_SIZE, Region.USE_PREF_SIZE );
        moreBtnPane.setMaxSize( Region.USE_PREF_SIZE, Region.USE_PREF_SIZE );
        moreBtnPane.setVisible( false );
        if ( !kbp.getChildren().contains( moreBtnPane ) ) {
            kbp.getChildren().add( moreBtnPane );
        }

        filter.textProperty().addListener( ( obs, old, text ) -> applyFilterAndSort( text ) );

        scene.addEventFilter( MouseEvent.MOUSE_PRESSED, event -> {
        Node target = event.getTarget() instanceof Node n ? n : null;
        if ( infoMenuBox.isVisible() ) {
            if ( isDescendantOrSelf( target, infoMenuBox ) ) {
                Platform.runLater( () -> {
                infoMenuBox.setVisible( false );
                toolsMenuBox.setVisible( false );
                } );
            }
            else if ( !isDescendantOrSelf( target, infoMenuBtn ) ) {
                infoMenuBox.setVisible( false );
            }
        }
        if ( toolsMenuBox.isVisible() ) {
            if ( isDescendantOrSelf( target, toolsMenuBox ) ) {
                if ( !isDescendantOrSelf( target, infoMenuBtn ) ) {
                    Platform.runLater( () -> {
                    toolsMenuBox.setVisible( false );
                    infoMenuBox.setVisible( false );
                    } );
                }
            }
            else if ( !isDescendantOrSelf( target, toolsMenuBtn )
                      && !isDescendantOrSelf( target, infoMenuBox ) ) {
                toolsMenuBox.setVisible( false );
                infoMenuBox.setVisible( false );
            }
        }
        if ( guiSug.isHover() || guiButton.isHover() || moreBtnPane.isHover() || moreButton.isHover() ) {
            return;
        }
        cmdCm.hide();
        if ( guiCm != null ) {
            guiCm.hide();
        }
        guiSug.setVisible( false );
        moreBtnPane.setVisible( false );
        } );

        moreButtonsListView.getItems().addListener( (ListChangeListener<Entry>) change -> {
        if ( moreBtnPane.isVisible() && moreButtonsListView.getItems().isEmpty() ) {
            moreBtnPane.setVisible( false );
        }
        updateMoreTooltip();
        } );

        moreButtonsListView.setCellFactory( lv -> new ListCell<>() {
            private final Key cellKey = new Key( "", "" );
            private final ChangeListener<String> nameListener = ( o, ov, nv ) -> cellKey.setPrimaryText( nv );
            private final ChangeListener<String> tooltipListener = ( o, ov, nv ) -> updateCellTooltip();
            private final ChangeListener<String> descriptionListener = ( o, ov, nv ) -> updateCellTooltip();
            private Entry currentEntry;

            private void updateCellTooltip() {
                if ( currentEntry != null ) {
                    cellKey.tt( entryButtonTooltip( currentEntry ) );
                }
            }

            private void syncHighlight( Entry highlighted ) {
                boolean isCandidate = currentEntry != null && currentEntry == highlighted;
                if ( isCandidate ) {
                    if ( !cellKey.getStyleClass().contains( "kb-filter-candidate" ) ) {
                        cellKey.getStyleClass().add( "kb-filter-candidate" );
                    }
                }
                else {
                    cellKey.getStyleClass().remove( "kb-filter-candidate" );
                }
            }

            {
                if ( audioFX != null ) {
                    cellKey.setAudioFX( audioFX );
                }
                cellKey.s( 40, 20 ).fsp( BUTTON_FONT_SIZE );
                if ( boldButtons ) {
                    cellKey.fw();
                }
                else {
                    cellKey.fwn();
                }
                cellKey.setOnContextMenuRequested( event -> {
                if ( currentEntry != null ) {
                    showEntryDialog( currentEntry );
                    event.consume();
                }
                } );
                cellKey.setOnClick( event -> {
                if ( currentEntry != null && event.getButton() == MouseButton.PRIMARY ) {
                    currentEntry.execute( CommandBar.this, false );
                    maybeClearFilterAfterRun();
                    event.consume();
                }
                } );
                highlightedEntry.addListener( ( o, ov, nv ) -> syncHighlight( nv ) );
                autoResize( cellKey );
                getStyleClass().add( "kb-more-cell" );
                setAlignment( Pos.CENTER );
            }

            @Override
            protected void updateItem( Entry entry, boolean empty ) {
                if ( currentEntry != null ) {
                    currentEntry.nameProperty.removeListener( nameListener );
                    currentEntry.tooltipProperty.removeListener( tooltipListener );
                    currentEntry.descriptionProperty.removeListener( descriptionListener );
                }
                currentEntry = null;
                super.updateItem( entry, empty );
                if ( empty || entry == null ) {
                    setText( null );
                    setGraphic( null );
                    cellKey.getStyleClass().remove( "kb-filter-candidate" );
                }
                else {
                    currentEntry = entry;
                    Color bg = buttonColor != null ? buttonColor : Color.web( "#485063" );
                    boolean darker = Utils.contrastInk( bg ).getRed() >= 0.5;
                    cellKey.setBackgroundColor( bg, darker, cellKey.radius );
                    cellKey.setSecondaryText( "" );
                    cellKey.setSecondaryGraphic( createEntryDot( entry ) ).tcs( entryDotColor( entry ) ).anchorSecondaryTopRight( 3.5, 2.5 );
                    cellKey.getStyleClass().remove( "kb-entry-btn" );
                    if ( boldButtons ) {
                        cellKey.fw();
                    }
                    else {
                        cellKey.fwn();
                    }
                    cellKey.setPrimaryText( entry.getName() );
                    cellKey.tcp( entryTextColor( entry, bg ) ).tt( entryButtonTooltip( entry ) );
                    entry.nameProperty.addListener( nameListener );
                    entry.tooltipProperty.addListener( tooltipListener );
                    entry.descriptionProperty.addListener( descriptionListener );
                    syncHighlight( highlightedEntry.get() );
                    setGraphic( cellKey );
                }
            }
        } );

        setupGuiWidget( globalPane );
        Platform.runLater( this::updateSuggestionUI );
    }

    private void setupGuiWidget( Group globalPane ) {
        if ( audioFX != null ) {
            guiButton.setAudioFX( audioFX );
        }
        guiButton.fsp( 11.5 ).s( 92, 24 ).alignPrimaryLeft( 6 ).tcp( Color.web( "#f1f5f9" ) ).setBackgroundColor( Color.web( "#485063" ), true, 6 ).tt( "Switch or Manage Button Group" );
        guiButton.setMaxHeight( 24 );
        guiSug.getStyleClass().addAll( "kb-outer-pane", "kb-gui-sug" );
        guiSug.setVisible( false );
        guiSug.setPadding( new Insets( 2 ) );
        guiSug.setPrefSize( 120, 170 );
        guiSug.setMaxHeight( 150 );
        if ( !kbp.getChildren().contains( guiSug ) ) {
            kbp.getChildren().add( guiSug );
        }
        MenuItem addNewGroupMI = new MenuItem("Add New Group");
        addNewGroupMI.setOnAction(ev -> addNewGroup());

        MenuItem renameGroupMI = new MenuItem("Rename");
        renameGroupMI.setOnAction(ev -> startInlineGuiRename());

        MenuItem clearAllMI = new MenuItem("Clear all buttons");
        clearAllMI.setOnAction(ev -> confirmClearAllButtons());

        guiCm = new ContextMenu(addNewGroupMI, renameGroupMI, clearAllMI);
        guiCm.getStyleClass().add("kb-context-menu");

        guiButton.setOnContextMenuRequested(event -> {
        guiClickDelay.stop();
        guiSug.setVisible(false);
        cmdCm.hide();
        Gui selected = guiProperty.getValue();
        clearAllMI.setDisable(selected == null || selected.entries.isEmpty());
        guiCm.show(guiButton, event.getScreenX(), event.getScreenY());
        event.consume();
        });


        guisListView.setCellFactory( param -> new ListCell<>() {
            {
                addEventFilter( MouseEvent.MOUSE_PRESSED, event -> {
                if ( event.isPrimaryButtonDown() ) {
                    Platform.runLater( () -> guiSug.setVisible( false ) );
                }
                } );
                setOnContextMenuRequested( event -> {
                Gui gui = getItem();
                if ( isEmpty() || gui == null ) {
                    return;
                }
                MenuItem deleteMI = new MenuItem("Delete");
                if (!gui.deletable) {
                    deleteMI.setDisable(true);
                }
                deleteMI.setOnAction(ev -> deleteGui(gui));

                ContextMenu cellMenu = new ContextMenu(deleteMI);

                cellMenu.getStyleClass().add( "kb-context-menu" );
                cellMenu.show( this, event.getScreenX(), event.getScreenY() );
                event.consume();
                } );
            }

            @Override
            protected void updateItem( Gui gui, boolean empty ) {
                super.updateItem( gui, empty );
                if ( empty || gui == null ) {
                    setText( null );
                    setGraphic( null );
                }
                else {
                    setText( gui.getName() );
                }
            }
        } );

        renameGroupBar.setAlignment( Pos.CENTER_LEFT );
        Utils.makeWrapOnlyVertically( renameGroupTitleLabel );
        HBox.setHgrow( renameGroupTitleLabel, Priority.ALWAYS );
        HBox.setHgrow( renameGroupTextfield, Priority.ALWAYS );
        renameGroupCloseLabel.setMinSize( 25, 25 );
        renameGroupCloseLabel.getStyleClass().add( "kb-rename-close" );
        renameGroupCloseLabel.setOnMousePressed( event -> renameGroupDialog.setVisible( false ) );
        renameGroupDialog.getStyleClass().addAll( "kb-outer-pane", "kb-rename-dialog" );
        renameGroupDialog.getChildren().setAll( renameGroupBar, renameGroupTextfield );
        renameGroupDialog.setVisible( false );
        renameGroupDialog.setManaged( false );
        renameGroupDialog.setMinSize( 220, Region.USE_PREF_SIZE );
        renameGroupDialog.setPrefSize( 240, Region.USE_COMPUTED_SIZE );
        renameGroupDialog.setMaxSize( 340, Region.USE_PREF_SIZE );
        renameGroupDialog.visibleProperty().addListener( ( o, wasVis, isVis ) -> {
        if ( !isVis ) {
            renamingTarget = null;
        }
        } );
        if ( !globalPane.getChildren().contains( renameGroupDialog ) ) {
            globalPane.getChildren().add( renameGroupDialog );
        }
        ResizableDraggable.makeDraggable( renameGroupDialog, globalPane, false, renameGroupBar );
        win32Bridge.attachFocus( renameGroupTextfield );

        renameGroupTextfield.addEventHandler( KeyEvent.KEY_PRESSED, event -> {
        if ( event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.ESCAPE ) {
            renameGroupDialog.setVisible( false );
            event.consume();
        }
        } );
        renameGroupTextfield.textProperty().addListener( ( observable, oldValue, newValue ) -> {
        if ( syncingRenameField ) {
            return;
        }
        Gui target = renamingTarget != null ? renamingTarget : guiProperty.getValue();
        if ( target == null || newValue == null ) {
            return;
        }
        String trimmed = newValue.trim();
        if ( trimmed.isEmpty() ) {
            return;
        }
        if ( !isDuplicateGroupName( trimmed, target ) ) {
            target.setName( trimmed );
            if ( Objects.equals( guiProperty.getValue(), target ) ) {
                guiButton.setPrimaryText( "\u25BC " + target.getName() );
            }
            sortGuisSafely();
            guisListView.refresh();
        }
        } );

        inlineGuiRenameField.getStyleClass().add( "kb-inline-rename" );
        inlineGuiRenameField.setMinSize( 92, 24 );
        inlineGuiRenameField.setPrefSize( 92, 24 );
        inlineGuiRenameField.setMaxSize( 120, 24 );
        inlineGuiRenameField.setManaged( false );
        inlineGuiRenameField.setVisible( false );
        win32Bridge.attachFocus( inlineGuiRenameField );
        inlineGuiRenameField.addEventFilter( KeyEvent.KEY_PRESSED, event -> {
        if ( event.getCode() == KeyCode.ENTER ) {
            finishInlineGuiRename( true );
            event.consume();
        }
        else if ( event.getCode() == KeyCode.ESCAPE ) {
            finishInlineGuiRename( false );
            event.consume();
        }
        } );
        inlineGuiRenameField.focusedProperty().addListener( ( obs, wasFocused, isFocused ) -> {
        if ( wasFocused && !isFocused && inlineRenaming ) {
            // Ignore transient focus drops right after opening during double-click / Win32 foreground handoff.
            if ( System.nanoTime() - inlineRenameStartedNs < 350_000_000L ) {
                return;
            }
            finishInlineGuiRename( true );
        }
        } );

        guiClickDelay.setOnFinished( ev -> {
        if ( !inlineRenaming ) {
            toggleGuiSuggestions();
        }
        } );

        guiButton.setOnClick( event -> {
        if ( !event.isPrimaryButtonDown() ) {
            return;
        }
        guiCm.hide();
        cmdCm.hide();
        if ( event.getClickCount() >= 2 ) {
            guiClickDelay.stop();
            guiSug.setVisible( false );
            startInlineGuiRename();
            return;
        }
        if ( !inlineRenaming ) {
            guiClickDelay.playFromStart();
        }
        } );
    }

    private void toggleGuiSuggestions() {
        Bounds bounds = kbp.sceneToLocal( guiButton.localToScene( guiButton.getBoundsInLocal() ) );
        if ( !guiSug.isVisible() ) {
            updateGuiSugHeight();
            guiSug.relocate( bounds.getMinX(), bounds.getMaxY() + 2 );
            guiSug.setVisible( true );
            guiSug.toFront();
        }
        else {
            guiSug.setVisible( false );
        }
    }

    private void startInlineGuiRename() {
        Gui target = ensureSelectedGui();
        if ( target == null || inlineRenaming ) {
            return;
        }
        int idx = kbBar.getChildren().indexOf( guiButton );
        if ( idx < 0 ) {
            return;
        }
        guiClickDelay.stop();
        inlineRenaming = true;
        inlineRenameStartedNs = System.nanoTime();
        inlineRenameTarget = target;
        guiSug.setVisible( false );
        inlineGuiRenameField.setText( target.getName() == null ? "" : target.getName() );
        inlineGuiRenameField.setManaged( true );
        inlineGuiRenameField.setVisible( true );
        guiButton.setVisible( false );
        guiButton.setManaged( false );
        if ( !kbBar.getChildren().contains( inlineGuiRenameField ) ) {
            kbBar.getChildren().add( idx, inlineGuiRenameField );
        }
        Platform.runLater( () -> {
        if ( !inlineRenaming ) {
            return;
        }
        inlineRenameStartedNs = System.nanoTime();
        win32Bridge.requestFocus( inlineGuiRenameField );
        inlineGuiRenameField.selectAll();
        } );
    }

    private void finishInlineGuiRename( boolean commit ) {
        if ( !inlineRenaming ) {
            return;
        }
        inlineRenaming = false;
        Gui target = inlineRenameTarget;
        inlineRenameTarget = null;
        if ( commit && target != null ) {
            String raw = inlineGuiRenameField.getText();
            String trimmed = raw == null ? "" : raw.trim();
            if ( !trimmed.isEmpty() && !isDuplicateGroupName( trimmed, target ) ) {
                target.setName( trimmed );
                if ( Objects.equals( guiProperty.getValue(), target ) ) {
                    guiButton.setPrimaryText( "\u25BC " + target.getName() );
                }
                sortGuisSafely();
                guisListView.refresh();
            }
        }
        inlineGuiRenameField.setVisible( false );
        inlineGuiRenameField.setManaged( false );
        kbBar.getChildren().remove( inlineGuiRenameField );
        guiButton.setManaged( true );
        guiButton.setVisible( true );
    }

    public App resolveApp( String path ) {
        return appResolver.apply( path );
    }

    public Stage getStage() {
        return stage;
    }

    public Win32Bridge getWin32Bridge() {
        return win32Bridge;
    }

    public KeySender getKeySender() {
        return keySender;
    }

    public AudioFX getAudioFX() {
        return audioFX;
    }

    public TypeAndCommandHub getHub() {
        return hub;
    }

    public ExecutorService getCommandsExecutor() {
        return commandsExecutor;
    }

    public Robot getRobot() {
        return robot;
    }

    public int getDelayDurationMillis() {
        return delayDurationMillisSupplier.getAsInt();
    }

    public int getPasteSettleMs() {
        return pasteSettleMsSupplier.getAsInt();
    }

    public ObjectProperty<App> getActiveAppProperty() {
        return activeAppProperty;
    }

    public ObjectProperty<Gui> getGuiProperty() {
        return guiProperty;
    }

    public BooleanProperty getHostConnected() {
        return hostConnected;
    }

    public StringProperty getHostStatus() {
        return hostStatus;
    }

    public boolean isBarDragTarget( Object target ) {
        return target == kbBar || target == top10Box;
    }

    public void hidePopups() {
        guiClickDelay.stop();
        moreBtnPane.setVisible( false );
        guiSug.setVisible( false );
        toolsMenuBox.setVisible( false );
        infoMenuBox.setVisible( false );
        if ( inlineRenaming && ( System.nanoTime() - inlineRenameStartedNs >= 400_000_000L ) ) {
            finishInlineGuiRename( false );
        }
        renameGroupDialog.setVisible( false );
        entryDialog.hideDialog();
        bridgeConfigPane.setVisible( false );
        aiEntriesPane.setVisible( false );
    }

    private void showToolsMenu( Group globalPane ) {
        infoMenuBox.setVisible( false );
        if ( toolsMenuBox.getChildren().isEmpty() ) {
            toolsMenuBox.getChildren().setAll( minimizedToolKeys );
        }
        guiSug.setVisible( false );
        moreBtnPane.setVisible( false );
        cmdCm.hide();
        if ( guiCm != null ) {
            guiCm.hide();
        }

        toolsMenuBox.setVisible( true );
        toolsMenuBox.toFront();
        toolsMenuBox.applyCss();
        toolsMenuBox.layout();

        double menuW = toolsMenuBox.prefWidth( -1 );
        double menuH = toolsMenuBox.prefHeight( menuW );
        toolsMenuBox.resize( menuW, menuH );

        Bounds btnBounds = globalPane.sceneToLocal( toolsMenuBtn.localToScene( toolsMenuBtn.getBoundsInLocal() ) );
        Bounds kbpBounds = globalPane.sceneToLocal( kbp.localToScene( kbp.getBoundsInLocal() ) );
        double sceneW = Utils.sceneWidth( toolsMenuBox );
        double sceneH = Utils.sceneHeight( toolsMenuBox );

        boolean dropUp = kbpBounds.getCenterY() >= sceneH * 0.5;
        if ( !dropUp && btnBounds.getMaxY() + 6 + menuH > sceneH - 6 && btnBounds.getMinY() - 6 - menuH >= 6 ) {
            dropUp = true;
        }
        else if ( dropUp && btnBounds.getMinY() - 6 - menuH < 6 && btnBounds.getMaxY() + 6 + menuH <= sceneH - 6 ) {
            dropUp = false;
        }

        double x = Math.max( 6, Math.min( btnBounds.getCenterX() - menuW * 0.5, sceneW - menuW - 6 ) );
        double y = dropUp ? btnBounds.getMinY() - menuH - 6 : btnBounds.getMaxY() + 6;
        y = Math.max( 6, Math.min( y, sceneH - menuH - 6 ) );
        toolsMenuBox.relocate( x, y );
    }

    private void showInfoMenu( Group globalPane ) {
        guiSug.setVisible( false );
        moreBtnPane.setVisible( false );
        cmdCm.hide();
        if ( guiCm != null ) {
            guiCm.hide();
        }

        infoMenuBox.setVisible( true );
        infoMenuBox.toFront();
        infoMenuBox.applyCss();
        infoMenuBox.layout();

        double menuW = infoMenuBox.prefWidth( -1 );
        double menuH = infoMenuBox.prefHeight( menuW );
        infoMenuBox.resize( menuW, menuH );

        Bounds btnBounds = globalPane.sceneToLocal( infoMenuBtn.localToScene( infoMenuBtn.getBoundsInLocal() ) );
        double sceneW = Utils.sceneWidth( infoMenuBox );
        double sceneH = Utils.sceneHeight( infoMenuBox );

        boolean expandedLeft = false;
        double x = btnBounds.getMaxX() + 6;
        if ( x + menuW > sceneW - 6 && btnBounds.getMinX() - 6 - menuW >= 6 ) {
            x = btnBounds.getMinX() - menuW - 6;
            expandedLeft = true;
        }
        x = Math.max( 6, Math.min( x, sceneW - menuW - 6 ) );
        double y = Math.max( 6, Math.min( btnBounds.getCenterY() - menuH * 0.5, sceneH - menuH - 6 ) );
        infoMenuBox.relocate( x, y );
        updateInfoMenuArrow( expandedLeft );
    }

    private void updateInfoMenuArrow( boolean expandedLeft ) {
        KeyMap.infoMenuIcon.setRotate( infoMenuBox.isVisible() ? 90 : 0 );
    }

    public void raisePopupsAboveKeyboard() {
        if ( toolsMenuBox.isVisible() ) {
            toolsMenuBox.toFront();
        }
        if ( infoMenuBox.isVisible() ) {
            infoMenuBox.toFront();
        }
    }

    private static boolean isDescendantOrSelf( Node node, Node ancestor ) {
        Node cur = node;
        while ( cur != null ) {
            if ( cur == ancestor ) {
                return true;
            }
            cur = cur.getParent();
        }
        return false;
    }

    public void updateFilterStyle() {
        updateFilterStyle( win32Bridge.isKbForeground() );
    }

    public void updateFilterStyle( boolean kbForeground ) {
        Runnable apply = () -> {
        boolean active = filter.isFocused() && kbForeground && filter.isVisible() && filter.isEditable() && !filter.isDisabled();
        filterInputActive = active;
        ParsedQuery pq = parseQuery( filter.getText(), filterConfig );
        filter.pseudoClassStateChanged( KB_ACTIVE, active );
        filter.pseudoClassStateChanged( DESC_MODE, active && pq.descMode() );
        filter.pseudoClassStateChanged( TYPE_MODE, active && pq.hasTypeFilter() && !pq.descMode() );
        filter.pseudoClassStateChanged( SOLID_STYLE, filterConfig.visualStyle() == FilterVisualStyle.SOLID );
        updateNoMatchState();
        updateCandidateHighlight();
        };
        if ( Platform.isFxApplicationThread() ) {
            apply.run();
        }
        else {
            Platform.runLater( apply );
        }
    }

    public void setFilterConfig( FilterConfig config ) {
        this.filterConfig = config != null ? config : FilterConfig.DEFAULTS;
        updateFilterTooltip();
        applyFilterAndSort( filter.getText() );
        updateFilterStyle();
    }

    public FilterConfig getFilterConfig() {
        return filterConfig;
    }

    private void updateFilterTooltip() {
        StringBuilder tip = new StringBuilder();
        tip.append( "Search Buttons (" ).append( filterConfig.matchMode().label() ).append( ")\n" );
        tip.append( "\u2022 Type to filter buttons by name\n" );
        if ( filterConfig.descriptionModeEnabled() ) {
            tip.append( "\u2022 Prefix with \"" ).append( filterConfig.descriptionPrefix() )
                    .append( "\" to search descriptions & content\n" );
        }
        if ( filterConfig.typePrefixesEnabled() ) {
            tip.append( "\u2022 Type @c (Commands), @s (Shortcuts), or @t (Text) to filter by type\n" );
        }
        tip.append( "\u2022 Enter runs the first match \u2022 Esc clears search" );
        filter.setTooltip( new Tooltip( tip.toString() ) );
    }

    private void maybeClearFilterAfterRun() {
        if ( !filterConfig.clearAfterRun() ) {
            return;
        }
        String text = filter.getText();
        if ( text != null && !text.isEmpty() ) {
            Platform.runLater( () -> {
            filter.clear();
            moreBtnPane.setVisible( false );
            morePaneOpenedByKeyboard = false;
            } );
        }
    }

    private static ParsedQuery parseQuery( String rawQuery, FilterConfig cfg ) {
        if ( rawQuery == null || rawQuery.isBlank() ) {
            return new ParsedQuery( null, false, "" );
        }
        String rest = rawQuery.stripLeading();
        Class<? extends Entry> typeFilter = null;
        if ( cfg.typePrefixesEnabled() && rest.startsWith( "@" ) ) {
            int wsIdx = -1;
            for ( int i = 0; i < rest.length(); i++ ) {
                if ( Character.isWhitespace( rest.charAt( i ) ) ) {
                    wsIdx = i;
                    break;
                }
            }
            String token = ( wsIdx >= 0 ? rest.substring( 0, wsIdx ) : rest ).toLowerCase( Locale.ROOT );
            Class<? extends Entry> matchedType = switch ( token ) {
                case "@c", "@cmd", "@command" -> CommandEntry.class;
                case "@s", "@key", "@shortcut" -> ShortcutEntry.class;
                case "@t", "@txt", "@text" -> TextEntry.class;
                default -> null;
            };
            if ( matchedType != null ) {
                typeFilter = matchedType;
                rest = wsIdx >= 0 ? rest.substring( wsIdx + 1 ) : "";
            }
        }
        boolean descMode = false;
        String descLead = rest.stripLeading();
        if ( cfg.descriptionModeEnabled() && descLead.startsWith( cfg.descriptionPrefix() ) ) {
            descMode = true;
            rest = descLead.substring( cfg.descriptionPrefix().length() );
        }
        return new ParsedQuery( typeFilter, descMode, rest );
    }

    private App getApp() {
        return activeAppProperty.get();
    }

    private void addNewGroup() {
        App app = getApp();
        if ( app == null ) {
            return;
        }
        Gui newGui = new Gui( createNewName( "Group ", getGroupsNames() ) );
        app.guis.add( newGui );
        if ( guisListView.getItems() != app.guis ) {
            guisListView.setItems( app.guis );
        }
        sortGuisSafely();
        guiProperty.setValue( newGui );
        app.selectedGui = newGui;
        updateGuiSugHeight();
        guisListView.refresh();
    }

    private void showRenameGroupDialog() {
        Gui target = ensureSelectedGui();
        if ( target == null ) {
            return;
        }
        renamingTarget = target;
        updateRenameFieldQuietly( target.getName() );
        showDialog( renameGroupDialog );
        Platform.runLater( () -> {
        win32Bridge.requestFocus( renameGroupTextfield );
        renameGroupTextfield.selectAll();
        } );
    }

    private void confirmClearAllButtons() {
        Gui target = ensureSelectedGui();
        if ( target == null || target.entries.isEmpty() ) {
            return;
        }
        Alert alert = Utils.styleAlert( new Alert( Alert.AlertType.WARNING ), stage );
        alert.setTitle( "Clear All Buttons" );
        alert.setHeaderText( "Clear all buttons from \"" + target.getName() + "\"?" );
        alert.setContentText( "This will remove all " + target.entries.size() + " button(s) in this group." );

        ButtonType clearBtn = new ButtonType( "Clear All", ButtonBar.ButtonData.OK_DONE );
        alert.getButtonTypes().setAll( clearBtn, ButtonType.CANCEL );

        alert.showAndWait().ifPresent( response -> {
        if ( response == clearBtn ) {
            Entry openEntry = entryDialog.entryProperty.getValue();
            if ( openEntry != null && target.entries.contains( openEntry ) ) {
                entryDialog.hideDialog();
                entryDialog.entryProperty.setValue( null );
            }
            target.entries.clear();
            entries.clear();
            entryButtonCache.clear();
            filter.clear();
            updateSuggestionUI();
            if ( audioFX != null ) {
                audioFX.play( AudioFX.Effect.ERASE, 0.6 );
            }
        }
        } );
    }

    private void deleteGui( Gui gui ) {
        App app = getApp();
        if ( app == null || gui == null || !gui.deletable || app.guis.isEmpty() ) {
            return;
        }
        boolean wasSelected = Objects.equals( guiProperty.getValue(), gui );
        app.guis.remove( gui );
        if ( Objects.equals( renamingTarget, gui ) ) {
            renamingTarget = null;
            renameGroupDialog.setVisible( false );
        }
        if ( app.guis.isEmpty() ) {
            guiProperty.setValue( null );
            guiSug.setVisible( false );
        }
        else if ( wasSelected || guiProperty.getValue() == null || !app.guis.contains( guiProperty.getValue() ) ) {
            Gui first = app.guis.getFirst();
            guiProperty.setValue( first );
            app.selectedGui = first;
        }
        updateGuiSugHeight();
    }

    public void syncSelectedGui( Gui newSub ) {
        if ( boundGui != null ) {
            boundGui.entries.removeListener( boundGuiEntriesListener );
            boundGui = null;
        }
        if ( newSub == null ) {
            entries.clear();
            pruneCache();
            guiButton.setPrimaryText( "\u25BC Default" );
            updateRenameFieldQuietly( "" );
            updateSuggestionUI();
            return;
        }
        boundGui = newSub;
        boundGui.entries.addListener( boundGuiEntriesListener );

        App app = getApp();
        if ( app != null ) {
            app.selectedGui = newSub;
        }
        if ( !Objects.equals( guisListView.getSelectionModel().getSelectedItem(), newSub ) ) {
            selectingGui = true;
            try {
                guisListView.getSelectionModel().select( newSub );
            }
            finally {
                selectingGui = false;
            }
        }
        guiButton.setPrimaryText( "\u25BC " + newSub.getName() );
        entries.setAll( newSub.entries );
        pruneCache();
        updateRenameFieldQuietly( newSub.getName() );
        updateSuggestionUI();
    }

    public void sortGuisSafely() {
        ObservableList<Gui> items = guisListView.getItems();
        if ( items == null || items.size() <= 1 ) {
            return;
        }
        Gui selected = guiProperty.getValue();
        selectingGui = true;
        try {
            FXCollections.sort( items, Comparator.comparing(
                    g -> g.getName() == null ? "" : g.getName(), String::compareToIgnoreCase
            ) );
            if ( selected != null && items.contains( selected ) ) {
                guisListView.getSelectionModel().select( selected );
            }
        }
        finally {
            selectingGui = false;
        }
        guisListView.refresh();
    }

    public void updateGuiSugHeight() {
        App app = getApp();
        int count = app == null ? 0 : app.guis.size();
        double h = Math.clamp( GUI_CELL_HEIGHT * count + 4, GUI_CELL_HEIGHT + 4, 150 );
        guiSug.setPrefHeight( h );
    }

    private void updateRenameFieldQuietly( String text ) {
        syncingRenameField = true;
        try {
            renameGroupTextfield.setText( text == null ? "" : text );
        }
        finally {
            syncingRenameField = false;
        }
    }

    private boolean isDuplicateGroupName( String candidate, Gui exclude ) {
        App app = getApp();
        if ( app == null || candidate == null ) {
            return false;
        }
        for ( Gui g : app.guis ) {
            if ( g != exclude && g.getName() != null && g.getName().equalsIgnoreCase( candidate ) ) {
                return true;
            }
        }
        return false;
    }

    private Gui ensureSelectedGui() {
        App app = getApp();
        if ( app == null ) {
            return null;
        }
        Gui selected = guiProperty.getValue();
        if ( selected == null || !app.guis.contains( selected ) ) {
            selected = app.selectedGui;
        }
        if ( selected == null || !app.guis.contains( selected ) ) {
            if ( !app.guis.isEmpty() ) {
                selected = app.guis.getFirst();
            }
            else {
                selected = new Gui( "Default" );
                selected.deletable = false;
                app.guis.add( selected );
            }
        }
        app.selectedGui = selected;
        if ( guiProperty.getValue() != selected ) {
            guiProperty.setValue( selected );
        }
        return selected;
    }

    private void addEntryToSelectedGui( Entry entry ) {
        if ( !LicenseManager.getInstance().isAllowed() ) {
            return;
        }
        Gui targetGui = ensureSelectedGui();
        if ( targetGui == null || entry == null ) {
            return;
        }
        if ( !targetGui.entries.contains( entry ) ) {
            targetGui.entries.add( entry );
        }
        if ( !entries.contains( entry ) ) {
            entries.add( entry );
        }
        updateSuggestionUI();
        showEntryDialog( entry );
    }

    public void activateCommandLine() {
        if ( !LicenseManager.getInstance().isAllowed() ) {
            return;
        }
        entryDialog.hideDialog();
        win32Bridge.toForeground();
        filter.requestFocus();
        updateFilterStyle( win32Bridge.isKbForeground() );
    }

    public List<String> getGroupsNames() {
        App app = getApp();
        if ( app == null ) {
            return List.of();
        }
        return app.guis.stream().map( g -> g.getName() == null ? "" : g.getName().toLowerCase() ).toList();
    }

    public List<String> getButtonsNames() {
        Gui selected = ensureSelectedGui();
        if ( selected == null ) {
            return List.of();
        }
        return selected.entries.stream().map( e -> e.getName() == null ? "" : e.getName().toLowerCase() ).toList();
    }

    public static String createNewName( String prefix, Collection<String> existing ) {
        Set<String> lower = existing.stream().map( String::toLowerCase ).collect( Collectors.toSet() );
        int i = 0;
        while ( true ) {
            String candidate = prefix + i;
            if ( !lower.contains( candidate.toLowerCase() ) ) {
                return candidate;
            }
            i++;
        }
    }

    private void pruneCache() {
        if ( entryButtonCache.isEmpty() ) {
            return;
        }
        Set<Entry> live = Collections.newSetFromMap( new IdentityHashMap<>() );
        live.addAll( entries );
        entryButtonCache.keySet().retainAll( live );
    }

    public void setButtonsColor( Color color ) {
        if ( color == null ) {
            return;
        }
        this.buttonColor = color;
        boolean darker = Utils.contrastInk( color ).getRed() >= 0.5;
        guiButton.setBackgroundColor( color, darker, guiButton.radius ).applyAutoContrast( color );
        toolsMenuBtn.setBackgroundColor( color, darker, toolsMenuBtn.radius ).applyAutoContrast( color );
        for ( Map.Entry<Entry, Key> item : entryButtonCache.entrySet() ) {
            Key b = item.getValue();
            b.setBackgroundColor( color, darker, b.radius ).tcp( entryTextColor( item.getKey(), color ) );
        }
        moreButtonsListView.refresh();
    }

    public void resetButtonsColor() {
        this.buttonColor = null;
        Color defaultToolColor = Color.web( "#485063" );
        Color defaultEntryColor = Color.web( "#485063" );
        guiButton.setBackgroundColor( defaultToolColor, true, guiButton.radius ).applyAutoContrast( defaultToolColor );
        toolsMenuBtn.setBackgroundColor( defaultToolColor, true, toolsMenuBtn.radius ).applyAutoContrast( defaultToolColor );
        for ( Map.Entry<Entry, Key> item : entryButtonCache.entrySet() ) {
            Key b = item.getValue();
            b.setBackgroundColor( defaultEntryColor, true, b.radius ).tcp( entryTextColor( item.getKey(), defaultEntryColor ) );
        }
        moreButtonsListView.refresh();
    }

    private static Color entryTextColor( Entry entry, Color bg ) {
        Color safeBg = bg != null ? bg : Color.web( "#485063" );
        boolean lightBg = Utils.contrastInk( safeBg ).getRed() < 0.5;
        Color effectiveFace = safeBg.deriveColor( 0, 1.0, lightBg ? 0.95 : 0.72, 1.0 );
        return Utils.contrastInk( effectiveFace );
    }

    public void setButtonsBold( boolean bold ) {
        this.boldButtons = bold;
        if ( bold ) {
            guiButton.fw();
            toolsMenuBtn.fw();
        }
        else {
            guiButton.fwn();
            toolsMenuBtn.fwn();
        }
        for ( Key b : entryButtonCache.values() ) {
            if ( bold ) {
                b.fw();
            }
            else {
                b.fwn();
            }
        }
        moreButtonsListView.refresh();
        updateSuggestionUI();
    }

    private static Color entryDotColor( Entry entry ) {
        if ( entry instanceof TextEntry ) {
            return Color.web( "#00e5ff" ); // Cyan = Text
        }
        if ( entry instanceof ShortcutEntry ) {
            return Color.web( "#84cc16" ); // Lime = Shortcut
        }
        return Color.web( "#ff4d5a" ); // Red = Command
    }

    private static Circle createEntryDot( Entry entry ) {
        Circle dot = new Circle( 2.4, entryDotColor( entry ) );
        dot.setStroke( Color.rgb( 0, 0, 0, 0.35 ) );
        dot.setStrokeWidth( 0.45 );
        dot.setMouseTransparent( true );
        return dot;
    }

    private Key getOrCreateEntryButton( Entry entry ) {
        return entryButtonCache.computeIfAbsent(
                entry, e -> {
                Color bg = buttonColor != null ? buttonColor : Color.web( "#485063" );
                boolean darker = Utils.contrastInk( bg ).getRed() >= 0.5;
                Key b = new Key( e.getName(), false, bg, darker, BUTTON_FONT_SIZE );
                if ( audioFX != null ) {
                    b.setAudioFX( audioFX );
                }
                b.setBackgroundColor( bg, darker, 6 ).s( 30, 24 ).tcp( entryTextColor( e, bg ) ).tt( entryButtonTooltip( e ) );
                b.setSecondaryGraphic( createEntryDot( e ) ).tcs( entryDotColor( e ) ).anchorSecondaryTopRight( 3.5, 2.5 );
                if ( boldButtons ) {
                    b.fw();
                }
                else {
                    b.fwn();
                }
                b.setOnClick( event -> {
                if ( event.getButton() != MouseButton.PRIMARY ) {
                    return;
                }
                e.execute( CommandBar.this, false );
                maybeClearFilterAfterRun();
                } );
                e.nameProperty.addListener( ( observable, oldValue, newValue ) -> b.setPrimaryText( newValue ) );
                e.tooltipProperty.addListener( ( o, ov, nv ) -> b.tt( entryButtonTooltip( e ) ) );
                e.descriptionProperty.addListener( ( o, ov, nv ) -> b.tt( entryButtonTooltip( e ) ) );
                b.setOnContextMenuRequested( event -> {
                showEntryDialog( e );
                event.consume();
                } );
                autoResize( b );
                return b;
                }
        );
    }

    private static String entryButtonTooltip( Entry entry ) {
        StringBuilder sb = new StringBuilder();
        sb.append( "Type : " ).append( entry.getType() );
        String shortcut = entry.getTooltip();
        if ( shortcut != null && !shortcut.isBlank() ) {
            sb.append( '\n' ).append( shortcut );
        }
        String description = entry.getDescription();
        if ( description != null && !description.isBlank() ) {
            sb.append( "\nDescription: " ).append( description );
        }
        return sb.toString();
    }

    private void updateMoreTooltip() {
        List<Entry> extras = moreButtonsListView.getItems();
        int count = extras.size();
        if ( count <= 0 ) {
            moreTooltip.setText( "No Extra Buttons" );
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append( count == 1 ? "Show 1 Extra Button" : "Show " + count + " Extra Buttons" );
        int previewLimit = Math.min( count, 8 );
        for ( int i = 0; i < previewLimit; i++ ) {
            sb.append( "\n\u2022 " ).append( extras.get( i ).getName() );
        }
        if ( count > previewLimit ) {
            sb.append( "\n\u2026and " ).append( count - previewLimit ).append( " more" );
        }
        moreTooltip.setText( sb.toString() );
    }

    public void createButton( Entry entry ) {
        Key b = getOrCreateEntryButton( entry );
        if ( !top10Box.getChildren().contains( b ) ) {
            top10Box.getChildren().add( b );
        }
    }

    public void autoResize( Key b ) {
        Runnable applyWidth = () -> {
        double w = textMeasurer.computeWidth( b.primaryLabel.getText(), b.primaryLabel.getFont() ) + BUTTON_EXTRA_SPACE;
        w = Math.clamp( w, 30, 160 );
        b.primaryLabel.setPrefWidth( w );
        b.setPrefWidth( w );
        };
        applyWidth.run();
        b.primaryLabel.textProperty().addListener( ( observable, oldValue, newValue ) -> applyWidth.run() );
        b.primaryLabel.fontProperty().addListener( ( observable, oldValue, newValue ) -> applyWidth.run() );
    }

    public double measureRequiredWidth( String t ) {
        Font font = Font.font( "Segoe UI", boldButtons ? FontWeight.BOLD : FontWeight.NORMAL, BUTTON_FONT_SIZE );
        return Math.clamp( textMeasurer.computeWidth( t, font ) + BUTTON_EXTRA_SPACE, 30, 160 );
    }

    public int computeMaxButtonsThatFit( HBox box, List<Entry> sortedEntries ) {
        double hboxWidth = box.getWidth();
        if ( hboxWidth <= 0 ) {
            return 0;
        }
        double spacing = box.getSpacing();
        double used = box.getPadding().getLeft() + box.getPadding().getRight();
        int count = 0;
        for ( Entry e : sortedEntries ) {
            double w = measureRequiredWidth( e.getName() );
            double needed = w + ( count == 0 ? 0 : spacing );
            if ( used + needed > hboxWidth ) {
                break;
            }
            used += needed;
            count++;
        }
        return count;
    }

    private void showMorePane() {
        if ( moreButtonsListView.getItems().isEmpty() ) {
            return;
        }
        Bounds b = kbp.sceneToLocal( moreButton.localToScene( moreButton.getBoundsInLocal() ) );
        moreBtnPane.applyCss();
        moreBtnPane.layout();
        double pw = moreBtnPane.getWidth() > 0 ? moreBtnPane.getWidth() : 164;
        double x = b.getMaxX() - pw;
        double y = b.getMaxY() + 6;
        moreBtnPane.relocate( x, y );
        moreBtnPane.setVisible( true );
        moreBtnPane.toFront();
    }

    private void moveCandidateSelection( int delta ) {
        if ( sorted.isEmpty() ) {
            selectedCandidateIndex = 0;
            updateCandidateHighlight();
            return;
        }
        int size = sorted.size();
        int base = ( selectedCandidateIndex >= 0 && selectedCandidateIndex < size ) ? selectedCandidateIndex : 0;
        selectedCandidateIndex = Math.floorMod( base + delta, size );
        updateCandidateHighlight();
    }

    private void updateCandidateHighlight() {
        if ( !filterInputActive || sorted.isEmpty() ) {
            highlightedEntry.set( null );
            for ( Key k : entryButtonCache.values() ) {
                k.getStyleClass().remove( "kb-filter-candidate" );
            }
            if ( morePaneOpenedByKeyboard ) {
                moreBtnPane.setVisible( false );
                morePaneOpenedByKeyboard = false;
            }
            return;
        }
        int size = sorted.size();
        if ( selectedCandidateIndex < 0 || selectedCandidateIndex >= size ) {
            selectedCandidateIndex = 0;
        }
        Entry target = sorted.get( selectedCandidateIndex );
        highlightedEntry.set( target );
        for ( Map.Entry<Entry, Key> me : entryButtonCache.entrySet() ) {
            Key k = me.getValue();
            boolean match = me.getKey() == target && selectedCandidateIndex < visibleTopCount;
            if ( match ) {
                if ( !k.getStyleClass().contains( "kb-filter-candidate" ) ) {
                    k.getStyleClass().add( "kb-filter-candidate" );
                }
            }
            else {
                k.getStyleClass().remove( "kb-filter-candidate" );
            }
        }
        if ( selectedCandidateIndex >= visibleTopCount && !moreButtonsListView.getItems().isEmpty() ) {
            int moreIdx = selectedCandidateIndex - visibleTopCount;
            if ( moreIdx >= 0 && moreIdx < moreButtonsListView.getItems().size() ) {
                if ( !moreBtnPane.isVisible() ) {
                    showMorePane();
                    morePaneOpenedByKeyboard = true;
                }
                moreButtonsListView.scrollTo( moreIdx );
            }
        }
        else if ( morePaneOpenedByKeyboard ) {
            moreBtnPane.setVisible( false );
            morePaneOpenedByKeyboard = false;
        }
    }

    private void applyFilterAndSort( String rawText ) {
        String query = rawText == null ? "" : rawText;
        String trimmed = query.trim();
        FilterConfig cfg = this.filterConfig;
        ParsedQuery pq = parseQuery( query, cfg );
        filter.pseudoClassStateChanged( DESC_MODE, filterInputActive && pq.descMode() );
        filter.pseudoClassStateChanged( TYPE_MODE, filterInputActive && pq.hasTypeFilter() && !pq.descMode() );
        filter.pseudoClassStateChanged( SOLID_STYLE, cfg.visualStyle() == FilterVisualStyle.SOLID );
        selectedCandidateIndex = 0;

        if ( trimmed.isEmpty() ) {
            filtered.setPredicate( e -> true );
        }
        else {
            filtered.setPredicate( entry -> scoreEntry( pq, entry, cfg ) > 0 );
        }

        sorted.setComparator( ( a, b ) -> {
        return switch ( cfg.sortMode() ) {
            case RECENT -> {
                int byRecent = Long.compare( b.getLast_usage(), a.getLast_usage() );
                if ( byRecent != 0 ) {
                    yield byRecent;
                }
                yield a.getName().compareToIgnoreCase( b.getName() );
            }
            case ALPHA -> {
                int byName = a.getName().compareToIgnoreCase( b.getName() );
                if ( byName != 0 ) {
                    yield byName;
                }
                yield Long.compare( b.getLast_usage(), a.getLast_usage() );
            }
            case BEST_MATCH -> {
                if ( !trimmed.isEmpty() ) {
                    int byScore = Integer.compare( scoreEntry( pq, b, cfg ), scoreEntry( pq, a, cfg ) );
                    if ( byScore != 0 ) {
                        yield byScore;
                    }
                }
                yield Long.compare( b.getLast_usage(), a.getLast_usage() );
            }
        };
        } );

        updateNoMatchState();
        updateSuggestionUI();
    }

    private void updateNoMatchState() {
        String rawText = filter.getText();
        boolean hasQuery = rawText != null && !rawText.trim().isEmpty();
        boolean noMatch = filterInputActive && hasQuery && sorted.isEmpty();
        filter.pseudoClassStateChanged( NO_MATCH, noMatch );
    }

    public void updateSuggestionUI() {
        Platform.runLater( () -> {
        top10Box.getChildren().clear();
        if ( sorted.isEmpty() ) {
            visibleTopCount = 0;
            moreButton.setVisible( false );
            moreButtonsListView.getItems().clear();
            updateMoreTooltip();
            moreBtnPane.setVisible( false );
            morePaneOpenedByKeyboard = false;
            if ( entries.isEmpty() ) {
                App app = getApp();
                String appName = ( app != null && app.getName() != null && !app.getName().isBlank() )
                                 ? app.getName()
                                 : "this app";
                emptyTop10Label.getStyleClass().remove( "kb-no-matches" );
                emptyTop10Label.setText( "Right Click to add button for " + appName );
            }
            else {
                if ( !emptyTop10Label.getStyleClass().contains( "kb-no-matches" ) ) {
                    emptyTop10Label.getStyleClass().add( "kb-no-matches" );
                }
                emptyTop10Label.setText( "No matches" );
            }
            top10Box.getChildren().add( emptyTop10Label );
            updateNoMatchState();
            updateCandidateHighlight();
            return;
        }
        updateNoMatchState();
        int num = computeMaxButtonsThatFit( top10Box, sorted );
        int limit = Math.min( num, sorted.size() );
        visibleTopCount = limit;
        for ( int i = 0; i < limit; i++ ) {
            createButton( sorted.get( i ) );
        }
        if ( sorted.size() > num ) {
            moreButtonsListView.getItems().setAll( sorted.subList( num, sorted.size() ) );
            moreButton.setVisible( true );
        }
        else {
            moreButtonsListView.getItems().clear();
            moreButton.setVisible( false );
            moreBtnPane.setVisible( false );
            morePaneOpenedByKeyboard = false;
        }
        updateMoreTooltip();
        updateCandidateHighlight();
        } );
    }

    public static boolean match( String filterText, String entryName ) {
        return scoreText( filterText, entryName, FilterConfig.DEFAULTS ) > 0;
    }

    private static int scoreEntry( ParsedQuery pq, Entry entry, FilterConfig cfg ) {
        if ( entry == null ) {
            return 0;
        }
        if ( pq.hasTypeFilter() && !pq.typeFilter().isInstance( entry ) ) {
            return 0;
        }
        if ( pq.descMode() ) {
            if ( pq.text().isBlank() ) {
                return !entry.getDescription().isBlank() ? 2 : 1;
            }
            int descScore = scoreText( pq.text(), entry.getDescription(), cfg );
            int secondaryScore = scoreSecondaryContent( pq.text(), entry, cfg );
            return descScore > 0 ? descScore * 10 + secondaryScore : secondaryScore;
        }
        if ( pq.text().isBlank() ) {
            return pq.hasTypeFilter() ? 2 : 1;
        }
        return scoreText( pq.text(), entry.getName(), cfg );
    }

    private static int scoreSecondaryContent( String query, Entry entry, FilterConfig cfg ) {
        if ( entry instanceof CommandEntry ce ) {
            int cmdScore = scoreText( query, ce.getCommand(), cfg );
            int kindScore = scoreText( query, ce.getKind(), cfg );
            return Math.max( cmdScore, kindScore );
        }
        if ( entry instanceof ShortcutEntry se ) {
            String raw = se.getShortcutText();
            String compact = raw.replace( "[ ", "" ).replace( " ]", "" );
            String spaced = compact.replace( '+', ' ' );
            return Math.max(
                    scoreText( query, raw, cfg ),
                    Math.max( scoreText( query, compact, cfg ), scoreText( query, spaced, cfg ) )
            );
        }
        if ( entry instanceof TextEntry te ) {
            return scoreText( query, te.getText(), cfg );
        }
        return 0;
    }

    /**
     * Ranked text score governed by FilterMatchMode:
     * 4 = exact match, 3 = prefix match, 2 = true word-start / CamelCase initials (SMART, single token),
     * 1 = literal substring (or all words match in MULTI_WORD), 0 = no match.
     */
    private static int scoreText( String query, String candidate, FilterConfig cfg ) {
        if ( query == null || query.isBlank() ) {
            return 1;
        }
        if ( candidate == null || candidate.isBlank() ) {
            return 0;
        }
        String cTrim = candidate.trim();
        String qCmp = cfg.caseSensitive() ? query : query.toLowerCase( Locale.ROOT );
        String cCmp = cfg.caseSensitive() ? cTrim : cTrim.toLowerCase( Locale.ROOT );

        if ( cCmp.equals( qCmp ) ) {
            return 4;
        }
        if ( cCmp.startsWith( qCmp ) ) {
            return 3;
        }
        boolean hasWhitespace = hasAnyWhitespace( qCmp );
        if ( cfg.matchMode() == FilterMatchMode.SMART
             && !hasWhitespace
             && matchesWordOrCamelInitials( qCmp, cTrim, cfg.caseSensitive() ) ) {
            return 2;
        }
        if ( cCmp.contains( qCmp ) ) {
            return 1;
        }
        if ( cfg.matchMode() == FilterMatchMode.MULTI_WORD && hasWhitespace ) {
            String[] tokens = query.trim().split( "\\s+" );
            boolean allMatch = tokens.length > 0;
            for ( String token : tokens ) {
                String tCmp = cfg.caseSensitive() ? token : token.toLowerCase( Locale.ROOT );
                if ( !tCmp.isEmpty() && !cCmp.contains( tCmp ) ) {
                    allMatch = false;
                    break;
                }
            }
            if ( allMatch ) {
                return 1;
            }
        }
        return 0;
    }

    private static boolean hasAnyWhitespace( String s ) {
        for ( int i = 0; i < s.length(); i++ ) {
            if ( Character.isWhitespace( s.charAt( i ) ) ) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesWordOrCamelInitials( String qCmp, String text, boolean caseSensitive ) {
        if ( qCmp.isEmpty() ) {
            return true;
        }
        List<String> words = splitWordsAndCamel( text, caseSensitive );
        int qi = 0;
        for ( String word : words ) {
            if ( word.isEmpty() || qi >= qCmp.length() ) {
                continue;
            }
            if ( qCmp.charAt( qi ) == word.charAt( 0 ) ) {
                qi++;
            }
        }
        return qi == qCmp.length();
    }

    private static List<String> splitWordsAndCamel( String text, boolean caseSensitive ) {
        List<String> words = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for ( int i = 0; i < text.length(); i++ ) {
            char ch = text.charAt( i );
            if ( !Character.isLetterOrDigit( ch ) ) {
                if ( !current.isEmpty() ) {
                    String w = current.toString();
                    words.add( caseSensitive ? w : w.toLowerCase( Locale.ROOT ) );
                    current.setLength( 0 );
                }
                continue;
            }
            if ( !current.isEmpty() && Character.isUpperCase( ch ) ) {
                char prev = text.charAt( i - 1 );
                boolean prevLowerOrDigit = Character.isLowerCase( prev ) || Character.isDigit( prev );
                boolean acronymEnd = Character.isUpperCase( prev )
                                     && i + 1 < text.length()
                                     && Character.isLowerCase( text.charAt( i + 1 ) );
                if ( prevLowerOrDigit || acronymEnd ) {
                    String w = current.toString();
                    words.add( caseSensitive ? w : w.toLowerCase( Locale.ROOT ) );
                    current.setLength( 0 );
                }
            }
            current.append( ch );
        }
        if ( !current.isEmpty() ) {
            String w = current.toString();
            words.add( caseSensitive ? w : w.toLowerCase( Locale.ROOT ) );
        }
        return words;
    }

    public void showEntryDialog( Entry entry ) {
        if ( !LicenseManager.getInstance().isAllowed() ) {
            return;
        }
        if ( entryDialog.entryProperty.getValue() == entry ) {
            entryDialog.show( entry );
        }
        else {
            entryDialog.entryProperty.setValue( entry );
        }
        showDialog( entryDialog );
    }

    public void showDialog( Region pane ) {
        if ( !LicenseManager.getInstance().isAllowed() ) {
            return;
        }
        Utils.showAboveAnchor( pane, kbp, -20 );
    }

    private void updateTrialBadge() {
        Runnable update = () -> {
        LicenseManager lm = LicenseManager.getInstance();
        int days = lm.getTrialDaysRemaining();
        boolean showCountdown = lm.getState() == LicenseState.TRIAL
                                && days > 0
                                && days <= LicenseManager.TRIAL_REMINDER_START_DAYS_LEFT;
        if ( showCountdown ) {
            trialDaysLabel.setText( days + ( days == 1 ? " day left" : " days left" ) );
        }
        trialDaysLabel.setVisible( showCountdown );
        trialDaysLabel.setManaged( showCountdown );
        };
        if ( Platform.isFxApplicationThread() ) {
            update.run();
        }
        else {
            Platform.runLater( update );
        }
    }

    public void updateCrownIcon() {
        App app = getApp();
        if ( app == null ) {
            bridgeIcon.setIconCode( FontAwesomeSolid.UNLINK );
            bridgeIcon.setIconColor( Color.WHITE );
            bridgeStatueButton.setBackgroundColor( Color.web( "#64748b" ), true, 50 );
            bridgeTooltip.setText( "No Active App Detected" );
            bridgeStatueButton.tt( bridgeTooltip.getText() );
            return;
        }
        FontAwesomeSolid icon;
        Color color;
        String tooltipText;
        if ( app.isConnected() ) {
            icon = FontAwesomeSolid.LINK;
            color = Color.web( "#16a34a" );
            tooltipText = "Bridge connected\nClick to manage or uninstall";
        }
        else if ( installer.isDirectZBrushBridge( app ) ) {
            icon = FontAwesomeSolid.LINK;
            color = Color.web( "#16a34a" );
            tooltipText = "Direct ZBrush bridge ready (no Python needed)\nClick to manage or uninstall";
        }
        else if ( installer.isInstalled( app ) ) {
            icon = FontAwesomeSolid.UNLINK;
            color = Color.web( "#2563eb" );
            tooltipText = "Bridge installed — restart app to connect\nClick for bridge settings";
        }
        else if ( installer.isCustomBridgeInstalled( app ) ) {
            icon = FontAwesomeSolid.UNLINK;
            color = Color.web( "#2563eb" );
            tooltipText = "Custom bridge not connected — click to view log or restart bridge";
        }
        else {
            icon = FontAwesomeSolid.UNLINK;
            color = Color.web( "#b91c1c" );
            tooltipText = "No bridge installed\nClick to install or add a custom bridge";
        }
        bridgeIcon.setIconCode( icon );
        bridgeIcon.setIconColor( Color.WHITE );
        bridgeStatueButton.setBackgroundColor( color, true, 50 );
        bridgeTooltip.setText( app.getName() + ": " + tooltipText );
        bridgeStatueButton.tt( bridgeTooltip.getText() );
    }

    public void refreshHostStatus() {
        App app = getApp();
        if ( app == null ) {
            hostConnected.set( false );
            hostStatus.set( "" );
            return;
        }
        hostConnected.set( app.isConnected() || installer.isDirectZBrushBridge( app ) );
        hostStatus.set( app.hostStatus( installer ) );
    }

    public void refreshBridgeStatus() {
        updateCrownIcon();
        refreshHostStatus();
    }
}
