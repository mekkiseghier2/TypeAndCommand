using System;
using System.Collections.Concurrent;
using System.Diagnostics;
using System.IO;
using System.Net.Sockets;
using System.Reflection;
using System.Text;
using System.Threading;
using UnityEditor;
using UnityEngine;

[InitializeOnLoad]
public static class TypeAndCommandBridge {
    private static readonly ConcurrentQueue<Action> Queue = new ConcurrentQueue<Action>();
    private static readonly object SendLock = new object();

    static TypeAndCommandBridge() {
        EditorApplication.update += Drain;
        var t = new Thread(Loop) { IsBackground = true, Name = "typeandcommand-unity" };
        t.Start();
    }

    private static void Drain() {
        while (Queue.TryDequeue(out var act)) act();
    }

    private static string ListMenuItems() {
        var sb = new StringBuilder();
        foreach (var asm in AppDomain.CurrentDomain.GetAssemblies()) {
            Type[] types;
            try { types = asm.GetTypes(); } catch { continue; }
            foreach (var t in types) {
                MethodInfo[] methods;
                try { methods = t.GetMethods(BindingFlags.Static | BindingFlags.Public | BindingFlags.NonPublic); } catch { continue; }
                foreach (var m in methods) {
                    foreach (var attr in m.GetCustomAttributes(typeof(MenuItem), false)) {
                        var mi = attr as MenuItem;
                        if (mi == null || mi.validate || string.IsNullOrEmpty(mi.menuItem)) continue;
                        string path = mi.menuItem.Trim();
                        string label = path.Contains("/") ? path.Substring(path.LastIndexOf('/') + 1) : path;
                        if (sb.Length > 0) sb.Append('\n');
                        sb.Append(label.Replace('\t', ' ')).Append('\t').Append(path);
                    }
                }
            }
        }
        return sb.ToString();
    }

    private static void Loop() {
        var connFile = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), ".typeandcommand", "connection.txt");
        while (true) {
            try {
                if (!File.Exists(connFile)) { Thread.Sleep(2000); continue; }
                var lines = File.ReadAllLines(connFile, Encoding.UTF8);
                if (lines.Length < 2 || !int.TryParse(lines[0].Trim(), out int port)) { Thread.Sleep(2000); continue; }
                string token = lines[1].Trim();
                using (var client = new TcpClient("127.0.0.1", port)) {
                    client.NoDelay = true;
                    var stream = client.GetStream();
                    string hello = $"HELLO\t{token}\t{Process.GetCurrentProcess().Id}\tunity\t{Application.unityVersion}";
                    SendFrame(stream, hello);
                    if (ReadFrame(stream) != "OK") { Thread.Sleep(3000); continue; }
                    while (true) {
                        string msg = ReadFrame(stream);
                        var parts = msg.Split(new[] { '\t' }, 4);
                        if (parts.Length == 4 && parts[0] == "RUN") {
                            string id = parts[1], kind = parts[2], cmd = parts[3];
                            Queue.Enqueue(() => {
                                try {
                                    if (kind == "__list__") {
                                        SendFrame(stream, $"RESULT\t{id}\tOK\t{ListMenuItems()}");
                                        return;
                                    }
                                    if (kind == "menu") {
                                        if (!EditorApplication.ExecuteMenuItem(cmd.Trim()))
                                            throw new Exception("Menu item not found: " + cmd);
                                    } else {
                                        throw new Exception("Unsupported kind: " + kind);
                                    }
                                    SendFrame(stream, $"RESULT\t{id}\tOK\tOK");
                                } catch (Exception ex) {
                                    SendFrame(stream, $"RESULT\t{id}\tERROR\t{ex.Message}");
                                }
                            });
                        }
                    }
                }
            } catch { Thread.Sleep(2000); }
        }
    }

    private static void SendFrame(NetworkStream s, string text) {
        byte[] data = Encoding.UTF8.GetBytes(text);
        byte[] hdr = new[] { (byte)(data.Length >> 24), (byte)(data.Length >> 16), (byte)(data.Length >> 8), (byte)data.Length };
        lock (SendLock) { s.Write(hdr, 0, 4); s.Write(data, 0, data.Length); s.Flush(); }
    }

    private static string ReadFrame(NetworkStream s) {
        byte[] hdr = ReadExact(s, 4);
        int len = (hdr[0] << 24) | (hdr[1] << 16) | (hdr[2] << 8) | hdr[3];
        return Encoding.UTF8.GetString(ReadExact(s, len));
    }

    private static byte[] ReadExact(NetworkStream s, int n) {
        byte[] buf = new byte[n]; int off = 0;
        while (off < n) { int r = s.Read(buf, off, n - off); if (r <= 0) throw new EndOfStreamException(); off += r; }
        return buf;
    }
}
