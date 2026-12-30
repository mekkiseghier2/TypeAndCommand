package com.mekkiseghier.typeandcommand.jetbrains;

import com.intellij.ide.AppLifecycleListener;

import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.event.InputEvent;
import java.io.*;
import java.lang.reflect.Method;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

public class TypeAndCommandJetBrainsBridge implements AppLifecycleListener {
    private static final String APP_NAME = detectAppName();
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);
    private static final Object SEND_LOCK = new Object();

    private static String detectAppName() {
        try (InputStream is = TypeAndCommandJetBrainsBridge.class.getClassLoader()
                .getResourceAsStream("META-INF/typeandcommand_app.txt")) {
            if (is != null) {
                String name = new String(is.readAllBytes(), StandardCharsets.UTF_8).trim();
                if (!name.isEmpty()) {
                    return name;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            String cmd = ProcessHandle.current().info().command().orElse("");
            if (!cmd.isEmpty()) {
                Path p = Paths.get(cmd).getFileName();
                if (p != null) {
                    String fn = p.toString().toLowerCase(java.util.Locale.ROOT);
                    if (fn.endsWith(".exe")) {
                        fn = fn.substring(0, fn.length() - 4);
                    }
                    if (!fn.isEmpty()) {
                        return fn;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return "jetbrains";
    }

    @Override
    public void appFrameCreated(List<String> args) {
        startOnce();
    }

    @Override
    public void appStarted() {
        startOnce();
    }

    private static void startOnce() {
        if (!STARTED.compareAndSet(false, true)) return;
        Thread t = new Thread(TypeAndCommandJetBrainsBridge::loop, "typeandcommand-jetbrains-bridge");
        t.setDaemon(true);
        t.start();
    }

    private static void loop() {
        Path connFile = Paths.get(System.getProperty("user.home"), ".typeandcommand", "connection.txt");
        while (true) {
            try {
                if (!Files.exists(connFile)) {
                    Thread.sleep(2000);
                    continue;
                }
                List<String> lines = Files.readAllLines(connFile, StandardCharsets.UTF_8);
                if (lines.size() < 2) {
                    Thread.sleep(2000);
                    continue;
                }
                int port = Integer.parseInt(lines.get(0).trim());
                String token = lines.get(1).trim();
                try (Socket sock = new Socket()) {
                    sock.connect(new InetSocketAddress("127.0.0.1", port), 5000);
                    sock.setTcpNoDelay(true);
                    DataInputStream in = new DataInputStream(sock.getInputStream());
                    DataOutputStream out = new DataOutputStream(sock.getOutputStream());
                    String hello = "HELLO\t" + token + "\t" + ProcessHandle.current().pid() + "\t" + APP_NAME + "\t" + ideVersion();
                    sendFrame(out, hello);
                    String reply = readFrame(in);
                    if ("SHUTDOWN".equals(reply)) {
                        return;
                    }
                    if (!"OK".equals(reply)) {
                        Thread.sleep(3000);
                        continue;
                    }
                    while (true) {
                        String msg = readFrame(in);
                        if ("SHUTDOWN".equals(msg)) {
                            return;
                        }
                        if (!msg.startsWith("RUN\t")) continue;
                        int t1 = msg.indexOf('\t');
                        int t2 = msg.indexOf('\t', t1 + 1);
                        int t3 = msg.indexOf('\t', t2 + 1);
                        if (t1 < 0 || t2 < 0 || t3 < 0) continue;
                        String id = msg.substring(t1 + 1, t2);
                        String kind = msg.substring(t2 + 1, t3);
                        String cmd = msg.substring(t3 + 1);

                        if ("__list__".equals(kind)) {
                            String catalog = "";
                            try {
                                catalog = listActions();
                            } catch (Throwable ignored) {
                                catalog = "";
                            }
                            safeSend(out, "RESULT\t" + id + "\tOK\t" + catalog);
                            continue;
                        }

                        SwingUtilities.invokeLater(() -> {
                        try {
                            runAction(cmd);
                            safeSend(out, "RESULT\t" + id + "\tOK\tOK");
                        } catch (Throwable ex) {
                            Throwable root = ex.getCause() != null ? ex.getCause() : ex;
                            safeSend(out, "RESULT\t" + id + "\tERROR\t" + root.getClass().getSimpleName() + ": " + root.getMessage());
                        }
                        });
                    }
                }
            } catch (Throwable ignored) {
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }
    }

    private static String listActions() {
        try {
            Class<?> amCls = Class.forName("com.intellij.openapi.actionSystem.ActionManager");
            Object am = amCls.getMethod("getInstance").invoke(null);
            if (am == null) {
                return "";
            }
            Object rawIds = null;
            try {
                rawIds = amCls.getMethod("getActionIdList", String.class).invoke(am, "");
            } catch (Throwable ignored) {
            }
            if (rawIds == null) {
                try {
                    rawIds = amCls.getMethod("getActionIds", String.class).invoke(am, "");
                } catch (Throwable ignored) {
                }
            }
            List<String> ids = new ArrayList<>();
            if (rawIds instanceof String[] arr) {
                for (String s : arr) {
                    if (s != null) ids.add(s);
                }
            } else if (rawIds instanceof Object[] arr) {
                for (Object item : arr) {
                    if (item != null) ids.add(String.valueOf(item));
                }
            } else if (rawIds instanceof Iterable<?> it) {
                for (Object item : it) {
                    if (item != null) ids.add(String.valueOf(item));
                }
            }
            if (ids.isEmpty()) {
                return "";
            }
            Method getActionMethod = amCls.getMethod("getAction", String.class);
            StringBuilder sb = new StringBuilder();
            for (String actionId : ids) {
                if (actionId == null || actionId.trim().isEmpty()) continue;
                String label = actionId;
                try {
                    Object act = getActionMethod.invoke(am, actionId);
                    if (act != null) {
                        Object pres = act.getClass().getMethod("getTemplatePresentation").invoke(act);
                        Object text = pres != null ? pres.getClass().getMethod("getText").invoke(pres) : null;
                        if (text != null && !String.valueOf(text).trim().isEmpty()) {
                            label = String.valueOf(text).replace("&", "").replace("\t", " ").replace("\n", " ").trim();
                        }
                    }
                } catch (Throwable ignored) {
                }
                if (sb.length() > 0) sb.append('\n');
                sb.append(label).append('\t').append(actionId);
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static void runAction(String actionId) throws Exception {
        Class<?> amCls = Class.forName("com.intellij.openapi.actionSystem.ActionManager");
        Object am = amCls.getMethod("getInstance").invoke(null);
        Object act = amCls.getMethod("getAction", String.class).invoke(am, actionId.trim());
        if (act == null) throw new IllegalArgumentException("Unknown action ID: " + actionId.trim());
        Class<?> anActionCls = Class.forName("com.intellij.openapi.actionSystem.AnAction");
        Method exec = amCls.getMethod("tryToExecute", anActionCls, InputEvent.class, Component.class, String.class, boolean.class);
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (owner == null) {
            for (Window w : Window.getWindows()) {
                if (w instanceof Frame && w.isShowing()) {
                    owner = w.getMostRecentFocusOwner();
                    if (owner == null) owner = w;
                    break;
                }
            }
        }
        exec.invoke(am, act, null, owner, "unknown", true);
    }

    private static String ideVersion() {
        try {
            Class<?> cls = Class.forName("com.intellij.openapi.application.ApplicationInfo");
            Object info = cls.getMethod("getInstance").invoke(null);
            Object v = cls.getMethod("getFullVersion").invoke(info);
            return v == null ? "1.0" : String.valueOf(v);
        } catch (Throwable ignored) {
            return "1.0";
        }
    }

    private static void safeSend(DataOutputStream out, String text) {
        try {
            sendFrame(out, text);
        } catch (IOException ignored) {
        }
    }

    private static void sendFrame(DataOutputStream out, String text) throws IOException {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        synchronized (SEND_LOCK) {
            out.writeInt(data.length);
            out.write(data);
            out.flush();
        }
    }

    private static String readFrame(DataInputStream in) throws IOException {
        int len = in.readInt();
        if (len < 0 || len > 1000000) throw new IOException("Bad frame");
        byte[] buf = new byte[len];
        in.readFully(buf);
        return new String(buf, StandardCharsets.UTF_8);
    }
}
