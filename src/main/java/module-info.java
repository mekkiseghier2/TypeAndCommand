module github.com.mekkiseghier.TypeAndCommand {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.web;
    requires javafx.swing;
    requires com.sun.jna.platform;
    requires com.sun.jna;
    requires java.desktop;
    requires com.github.mekkiseghier.zipper;
    requires javafx.media;
    requires org.kordamp.ikonli.javafx;
    requires org.kordamp.ikonli.fontawesome6;
    requires org.fxmisc.richtext;
    requires org.fxmisc.flowless;
    requires org.fxmisc.undo;
    requires reactfx;
    requires org.java_websocket;
    requires java.net.http;
    requires java.compiler;

    exports github.com.mekkiseghier.TypeAndCommand;
    exports github.com.mekkiseghier.TypeAndCommand.bridge;
    exports github.com.mekkiseghier.TypeAndCommand.core;
    exports github.com.mekkiseghier.TypeAndCommand.input;
    exports github.com.mekkiseghier.TypeAndCommand.tools;
    exports github.com.mekkiseghier.TypeAndCommand.tools.notepad;
    exports github.com.mekkiseghier.TypeAndCommand.tools.ssv;
    exports github.com.mekkiseghier.TypeAndCommand.tools.timing;
    exports github.com.mekkiseghier.TypeAndCommand.ui;
    exports github.com.mekkiseghier.TypeAndCommand.ui.dialogs;
    exports github.com.mekkiseghier.TypeAndCommand.util;
    exports github.com.mekkiseghier.TypeAndCommand.win32;

    opens github.com.mekkiseghier.TypeAndCommand to javafx.fxml, javafx.graphics;
    opens github.com.mekkiseghier.TypeAndCommand.input to com.sun.jna, com.sun.jna.platform, javafx.fxml;
    opens github.com.mekkiseghier.TypeAndCommand.win32 to com.sun.jna, com.sun.jna.platform;
    opens github.com.mekkiseghier.TypeAndCommand.core to javafx.fxml, javafx.base;
    opens github.com.mekkiseghier.TypeAndCommand.ui to javafx.fxml;
    opens github.com.mekkiseghier.TypeAndCommand.ui.dialogs to javafx.fxml;
}
