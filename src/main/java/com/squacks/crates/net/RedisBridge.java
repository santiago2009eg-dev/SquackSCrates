package com.squacks.crates.net;

import com.squacks.crates.SquackSCrates;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Cliente Redis minimo (protocolo RESP) para publicar/suscribirse a un canal, sin dependencias externas.
 * Se usa para el KeyAll global entre servidores.
 */
public class RedisBridge {

    private final SquackSCrates plugin;
    private final String host;
    private final int port;
    private final String password;
    private final String channel;
    private final Consumer<String> onMessage;

    private volatile boolean running = false;
    private volatile boolean connected = false;
    private Thread thread;
    private volatile Socket subSocket;

    public RedisBridge(SquackSCrates plugin, String host, int port, String password, String channel, Consumer<String> onMessage) {
        this.plugin = plugin;
        this.host = host;
        this.port = port;
        this.password = password == null ? "" : password;
        this.channel = channel;
        this.onMessage = onMessage;
    }

    public boolean isConnected() {
        return connected;
    }

    public void start() {
        running = true;
        thread = new Thread(this::loop, "SquackSCrates-Redis");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        connected = false;
        Socket s = subSocket;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
                // cerrando
            }
        }
        if (thread != null) {
            thread.interrupt();
        }
    }

    private void loop() {
        long backoff = 2000;
        while (running) {
            try (Socket s = new Socket()) {
                s.connect(new InetSocketAddress(host, port), 5000);
                s.setSoTimeout(0);
                s.setKeepAlive(true);
                subSocket = s;
                OutputStream out = s.getOutputStream();
                InputStream in = new BufferedInputStream(s.getInputStream());
                if (!password.isEmpty()) {
                    send(out, "AUTH", password);
                    readReply(in);
                }
                send(out, "SUBSCRIBE", channel);
                readReply(in); // confirmacion
                connected = true;
                backoff = 2000;
                plugin.getLogger().info("Red (Redis) conectada: " + host + ":" + port + " canal " + channel);
                while (running) {
                    Object reply = readReply(in);
                    if (reply instanceof List) {
                        List<?> l = (List<?>) reply;
                        if (l.size() >= 3 && "message".equals(String.valueOf(l.get(0)))) {
                            onMessage.accept(String.valueOf(l.get(2)));
                        }
                    }
                }
            } catch (Exception ex) {
                if (running) {
                    plugin.getLogger().warning("Red (Redis) desconectada: " + ex.getMessage() + " - reintentando en " + (backoff / 1000) + "s");
                }
            }
            connected = false;
            if (!running) {
                break;
            }
            try {
                Thread.sleep(backoff);
            } catch (InterruptedException e) {
                break;
            }
            backoff = Math.min(30000, backoff * 2);
        }
    }

    /** Publica un mensaje. Bloqueante: llamar fuera del hilo principal. */
    public boolean publish(String message) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 4000);
            s.setSoTimeout(4000);
            OutputStream out = s.getOutputStream();
            InputStream in = new BufferedInputStream(s.getInputStream());
            if (!password.isEmpty()) {
                send(out, "AUTH", password);
                readReply(in);
            }
            send(out, "PUBLISH", channel, message);
            Object r = readReply(in);
            return r instanceof Long;
        } catch (Exception ex) {
            plugin.getLogger().warning("No se pudo publicar en Redis: " + ex.getMessage());
            return false;
        }
    }

    // ---------------- RESP ----------------

    private static void send(OutputStream out, String... args) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        bos.write(("*" + args.length + "\r\n").getBytes(StandardCharsets.UTF_8));
        for (String a : args) {
            byte[] b = a.getBytes(StandardCharsets.UTF_8);
            bos.write(("$" + b.length + "\r\n").getBytes(StandardCharsets.UTF_8));
            bos.write(b);
            bos.write("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        out.write(bos.toByteArray());
        out.flush();
    }

    private static String readLine(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\r') {
                continue;
            }
            if (c == '\n') {
                return sb.toString();
            }
            sb.append((char) c);
        }
        throw new IOException("conexion cerrada");
    }

    private static Object readReply(InputStream in) throws IOException {
        int type = in.read();
        if (type == -1) {
            throw new IOException("conexion cerrada");
        }
        String line = readLine(in);
        switch (type) {
            case '+':
                return line;
            case '-':
                throw new IOException("Redis: " + line);
            case ':':
                return Long.parseLong(line);
            case '$': {
                int len = Integer.parseInt(line);
                if (len < 0) {
                    return null;
                }
                byte[] buf = new byte[len];
                int read = 0;
                while (read < len) {
                    int r = in.read(buf, read, len - read);
                    if (r < 0) {
                        throw new IOException("conexion cerrada");
                    }
                    read += r;
                }
                in.read();
                in.read();
                return new String(buf, StandardCharsets.UTF_8);
            }
            case '*': {
                int n = Integer.parseInt(line);
                List<Object> list = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    list.add(readReply(in));
                }
                return list;
            }
            default:
                throw new IOException("respuesta Redis desconocida");
        }
    }
}
