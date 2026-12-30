package github.com.mekkiseghier.TypeAndCommand;
import javafx.application.Application;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.CheckBoxListCell;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.util.StringConverter;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

public class ProjectShare extends Application {

    private static final Set<String> SKIP_DIRS = Set.of(
            "target", "build", "out", "bin", ".git", ".idea", ".gradle", ".mvn", ".vscode", "node_modules");

    private static final class Item {
        final Path path;
        final String relative;
        final long size;
        final boolean text;
        final BooleanProperty selected = new SimpleBooleanProperty(true);

        Item(Path path, String relative, long size, boolean text) {
            this.path = path;
            this.relative = relative;
            this.size = size;
            this.text = text;
        }
    }

    private final ObservableList<Item> items = FXCollections.observableArrayList();
    private final FilteredList<Item> visible = new FilteredList<>(items);
    private final Label rootLabel = new Label("Choose a project folder to start");
    private final Label status = new Label();
    private final CheckBox skipDirs = new CheckBox("Skip build and IDE folders");
    private final CheckBox flatNames = new CheckBox("Upload as flat .txt copies");
    private final TextArea preview = new TextArea();
    private Path root;

    @Override
    public void start(Stage stage) {
        Button choose = new Button("Choose folder");
        choose.setOnAction(e -> chooseFolder(stage));
        Button rescan = new Button("Rescan");
        rescan.setOnAction(e -> scan());

        skipDirs.setSelected(true);
        skipDirs.setOnAction(e -> scan());
        flatNames.setSelected(true);
        flatNames.setOnAction(e -> refresh());

        TextField filter = new TextField();
        filter.setPromptText("Filter by path, for example .java");
        filter.textProperty().addListener((o, a, b) ->
                visible.setPredicate(i -> i.relative.toLowerCase().contains(b.toLowerCase())));

        Button all = new Button("Check shown");
        all.setOnAction(e -> visible.forEach(i -> i.selected.set(true)));
        Button none = new Button("Uncheck shown");
        none.setOnAction(e -> visible.forEach(i -> i.selected.set(false)));

        ListView<Item> list = new ListView<>(visible);
        list.setCellFactory(CheckBoxListCell.forListView(i -> i.selected, new StringConverter<Item>() {
            @Override
            public String toString(Item i) {
                return i == null ? "" : i.relative + "   (" + readable(i.size) + (i.text ? "" : ", binary") + ")";
            }

            @Override
            public Item fromString(String s) {
                return null;
            }
        }));

        preview.setEditable(false);
        preview.setStyle("-fx-font-family: 'Consolas';");

        Button copyFiles = new Button("1. Copy files");
        copyFiles.setOnAction(e -> copyFiles());
        Button copyPrompt = new Button("2. Copy prompt");
        copyPrompt.setOnAction(e -> copyText(buildPrompt(false), "Prompt copied"));
        Button copyAll = new Button("Copy prompt + all code");
        copyAll.setOnAction(e -> copyText(buildPrompt(true), "Prompt and code copied"));

        HBox top = row(choose, rescan, skipDirs, flatNames);
        HBox tools = row(filter, all, none);
        HBox.setHgrow(filter, Priority.ALWAYS);
        HBox actions = row(copyFiles, copyPrompt, copyAll);

        SplitPane split = new SplitPane(list, preview);
        split.setDividerPositions(0.55);
        VBox.setVgrow(split, Priority.ALWAYS);

        VBox pane = new VBox(8, top, rootLabel, tools, split, actions, status);
        pane.setPadding(new Insets(12));

        Scene scene = new Scene(pane, 1000, 650);
        scene.getStylesheets().add(darkCss());
        stage.setTitle("Project Share");
        stage.setScene(scene);
        stage.show();
    }

    private static HBox row(javafx.scene.Node... nodes) {
        HBox box = new HBox(8, nodes);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private void chooseFolder(Stage stage) {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose project root");
        if (root != null && Files.isDirectory(root)) chooser.setInitialDirectory(root.toFile());
        File dir = chooser.showDialog(stage);
        if (dir != null) {
            root = dir.toPath().toAbsolutePath();
            scan();
        }
    }

    private void scan() {
        if (root == null) return;
        // Keep unchecked files unchecked after a rescan
        Set<String> unchecked = new HashSet<>();
        items.stream().filter(i -> !i.selected.get()).forEach(i -> unchecked.add(i.relative));

        List<Item> found = new ArrayList<>();
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    boolean skip = skipDirs.isSelected() && !dir.equals(root)
                                   && SKIP_DIRS.contains(dir.getFileName().toString());
                    return skip ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    String rel = root.relativize(file).toString().replace('\\', '/');
                    Item item = new Item(file, rel, attrs.size(), isText(file));
                    item.selected.set(!unchecked.contains(rel));
                    item.selected.addListener((o, a, b) -> refresh());
                    found.add(item);
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException e) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            status.setText("Could not scan the folder: " + e.getMessage());
            return;
        }
        found.sort(Comparator.comparing(i -> i.relative));
        items.setAll(found);
        rootLabel.setText(root.toString());
        refresh();
    }

    private static boolean isText(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            for (byte b : in.readNBytes(8192)) {
                if (b == 0) return false;
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private List<Item> selected() {
        return items.stream().filter(i -> i.selected.get()).toList();
    }

    private void refresh() {
        List<Item> chosen = selected();
        long bytes = chosen.stream().mapToLong(i -> i.size).sum();
        long textBytes = chosen.stream().filter(i -> i.text).mapToLong(i -> i.size).sum();
        status.setText(chosen.size() + " of " + items.size() + " files checked, " + readable(bytes)
                       + ", about " + (textBytes / 4) + " tokens of text");
        preview.setText(chosen.isEmpty() ? "" : buildPrompt(false));
    }

    /** Upload name for each checked file, unique even when two files share a name. */
    private Map<Item, String> uploadNames() {
        Map<Item, String> names = new LinkedHashMap<>();
        Set<String> used = new HashSet<>();
        for (Item i : selected()) {
            String base = i.relative.replace("/", "__");
            String suffix = i.text ? ".txt" : "";
            String name = base + suffix;
            for (int n = 2; !used.add(name.toLowerCase()); n++) {
                name = n + "_" + base + suffix;
            }
            names.put(i, name);
        }
        return names;
    }

    private void copyFiles() {
        List<Item> chosen = selected();
        if (chosen.isEmpty()) {
            status.setText("Check at least one file first");
            return;
        }
        try {
            List<File> files = new ArrayList<>();
            if (flatNames.isSelected()) {
                Path staging = Files.createTempDirectory("project-share-");
                for (var entry : uploadNames().entrySet()) {
                    Path copy = staging.resolve(entry.getValue());
                    Files.copy(entry.getKey().path, copy);
                    files.add(copy.toFile());
                }
            } else {
                chosen.forEach(i -> files.add(i.path.toFile()));
            }
            ClipboardContent content = new ClipboardContent();
            content.putFiles(files);
            boolean ok = Clipboard.getSystemClipboard().setContent(content);
            status.setText(ok ? files.size() + " files copied. Press Ctrl+V in AI Studio."
                              : "The clipboard is busy. Try again.");
        } catch (IOException e) {
            status.setText("Could not copy files: " + e.getMessage());
        }
    }

    private void copyText(String text, String message) {
        if (selected().isEmpty()) {
            status.setText("Check at least one file first");
            return;
        }
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        boolean ok = Clipboard.getSystemClipboard().setContent(content);
        status.setText(ok ? message + " (" + text.length() + " characters)" : "The clipboard is busy. Try again.");
    }

    private String buildPrompt(boolean withCode) {
        if (root == null) return "";
        List<Item> chosen = selected();
        StringBuilder sb = new StringBuilder();
        String project = root.getFileName() == null ? "project" : root.getFileName().toString();

        sb.append("I am sharing my JavaFX project \"").append(project).append("\".\n")
                .append("Rebuild its structure from the hierarchy below. Keep every path, file name and ")
                .append("package exactly as listed.\n\n## Hierarchy\n```\n").append(project).append("/\n");
        appendTree(sb, chosen);
        sb.append("```\n\n");

        if (!withCode && flatNames.isSelected()) {
            sb.append("## Uploaded file name -> real path\n")
                    .append("The .txt ending and the __ separators exist only for upload.\n```\n");
            uploadNames().forEach((i, name) -> sb.append(name).append(" -> ").append(i.relative).append('\n'));
            sb.append("```\n\n");
        }

        if (withCode) {
            sb.append("## File contents\n");
            for (Item i : chosen) {
                sb.append("\n### ").append(i.relative).append('\n');
                if (!i.text) {
                    sb.append("(binary file, content not included)\n");
                    continue;
                }
                try {
                    String code = new String(Files.readAllBytes(i.path), StandardCharsets.UTF_8);
                    sb.append("~~~~\n").append(code);
                    if (!code.endsWith("\n")) sb.append('\n');
                    sb.append("~~~~\n");
                } catch (IOException e) {
                    sb.append("(could not read this file)\n");
                }
            }
            sb.append('\n');
        }

        sb.append("## Instructions\n")
                .append("- Read all files before answering, then confirm the structure you understood.\n")
                .append("- If a listed file is missing or unreadable, say so instead of inventing it.\n")
                .append("- When you change code, give the full path and the complete updated file.\n")
                .append("- Then wait for my request.\n");
        return sb.toString();
    }

    private static void appendTree(StringBuilder sb, List<Item> chosen) {
        TreeMap<String, Object> tree = new TreeMap<>();
        for (Item i : chosen) {
            String[] parts = i.relative.split("/");
            TreeMap<String, Object> node = tree;
            for (int p = 0; p < parts.length - 1; p++) {
                @SuppressWarnings("unchecked")
                TreeMap<String, Object> child = (TreeMap<String, Object>)
                        node.computeIfAbsent(parts[p] + "/", k -> new TreeMap<String, Object>());
                node = child;
            }
            node.put(parts[parts.length - 1], null);
        }
        printTree(sb, tree, "");
    }

    @SuppressWarnings("unchecked")
    private static void printTree(StringBuilder sb, Map<String, Object> node, String indent) {
        var iterator = node.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            boolean last = !iterator.hasNext();
            sb.append(indent).append(last ? "└── " : "├── ").append(entry.getKey()).append('\n');
            if (entry.getValue() != null) {
                printTree(sb, (Map<String, Object>) entry.getValue(), indent + (last ? "    " : "│   "));
            }
        }
    }

    private static String readable(long bytes) {
        return bytes < 1024 ? bytes + " B" : String.format("%.1f KB", bytes / 1024.0);
    }

    private static String darkCss() {
        String css = """
                .root { -fx-base: #2b2b2b; -fx-background: #1e1e1e; -fx-control-inner-background: #232323; }
                .button { -fx-background-color: #222, linear-gradient(to bottom, #444, #1a1c1e);
                          -fx-background-insets: 0, 1; -fx-background-radius: 5, 4; -fx-text-fill: #eee; }
                .button:hover { -fx-background-color: #222, linear-gradient(to bottom, #555, #26292c); }
                .button:pressed { -fx-background-color: #222, #1a1c1e; }
                """;
        return "data:text/css;base64," + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) {
        launch(args);
    }
}