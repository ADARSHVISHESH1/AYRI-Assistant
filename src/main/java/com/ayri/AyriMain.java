package com.ayri;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

public class AyriMain {

    private static final String MODEL = "models/gemini-live-1";
    private static final String VOICE_NAME = "Kore";
    private static final long ECHO_COOLDOWN_MS = 800;

    private static final ObjectMapper mapper = new ObjectMapper();
    private static final AtomicBoolean running = new AtomicBoolean(true);
    private static final AtomicLong lastAudioTime = new AtomicLong(0);
    private static final AtomicBoolean firstAudioLogged = new AtomicBoolean(false);
    private static final CountDownLatch shutdownLatch = new CountDownLatch(1);
    private static SourceDataLine speaker;
    private static WebSocket ws;

    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("GEMINI_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.out.println("Set GEMINI_API_KEY in Eclipse Run Configurations -> Environment first.");
            return;
        }

        AudioFormat micFormat = new AudioFormat(16000, 16, 1, true, false);
        AudioFormat speakerFormat = new AudioFormat(24000, 16, 1, true, false);

        DataLine.Info speakerInfo = new DataLine.Info(SourceDataLine.class, speakerFormat);
        speaker = (SourceDataLine) AudioSystem.getLine(speakerInfo);
        speaker.open(speakerFormat);
        speaker.start();

        String url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent?key=" + apiKey;

        System.out.println("Connecting to Gemini Live API as AYRI...");

        HttpClient client = HttpClient.newHttpClient();
        ws = client.newWebSocketBuilder()
            .buildAsync(URI.create(url), new AyriSocketListener())
            .join();

        sendSetupMessage();
        System.out.println("[Setup sent] AYRI is online! Start speaking (say 'shut down AYRI' or stop in Eclipse to quit).");

        Thread micThread = new Thread(() -> streamMicrophone(micFormat));
        micThread.setDaemon(true);
        micThread.start();

        shutdownLatch.await();
        running.set(false);
        if (ws != null) {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "AYRI shutting down");
        }
        speaker.drain();
        speaker.close();
        System.out.println("AYRI session closed.");
    }
    private static void setupSystemTray() {
        if (!java.awt.SystemTray.isSupported()) {
            return;
        }
        try {
            java.awt.SystemTray tray = java.awt.SystemTray.getSystemTray();
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = img.createGraphics();
            g.setColor(new java.awt.Color(0, 180, 255));
            g.fillOval(1, 1, 14, 14);
            g.setColor(java.awt.Color.WHITE);
            g.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 10));
            g.drawString("A", 4, 12);
            g.dispose();

            java.awt.PopupMenu menu = new java.awt.PopupMenu();
            java.awt.MenuItem statusItem = new java.awt.MenuItem("AYRI is Listening...");
            statusItem.setEnabled(false);
            java.awt.MenuItem exitItem = new java.awt.MenuItem("Quit AYRI");
            exitItem.addActionListener(e -> shutdownLatch.countDown());

            menu.add(statusItem);
            menu.addSeparator();
            menu.add(exitItem);

            java.awt.TrayIcon trayIcon = new java.awt.TrayIcon(img, "AYRI Assistant", menu);
            trayIcon.setImageAutoSize(true);
            tray.add(trayIcon);
        } catch (Exception e) {
            System.out.println("[Tray error]: " + e.getMessage());
        }
    }
    private static void sendSetupMessage() throws Exception {
        ObjectNode root = mapper.createObjectNode();
        ObjectNode setup = root.putObject("setup");
        setup.put("model", MODEL);

        ObjectNode genConfig = setup.putObject("generationConfig");
        genConfig.putArray("responseModalities").add("AUDIO");
        genConfig.putObject("speechConfig")
            .putObject("voiceConfig")
            .putObject("prebuiltVoiceConfig")
            .put("voiceName", VOICE_NAME);

        setup.putObject("outputAudioTranscription");

        ObjectNode sysInstruction = setup.putObject("systemInstruction");
        sysInstruction.putArray("parts").addObject().put("text",
            "You are AYRI, a sharp, friendly female voice-activated desktop assistant on Windows. "
            + "Always use openApp to launch desktop apps like WhatsApp, Postman, Spotify, Calculator, or Settings. "
            + "Only call shutdownAyri when the user explicitly says exit, goodbye, shut down, or stop AYRI. "
            + "Keep spoken replies to 1-2 short sentences."
        );

        ArrayNode tools = setup.putArray("tools");
        ArrayNode funcDecls = tools.addObject().putArray("functionDeclarations");

        addTool(funcDecls, "openApp", "Opens a Windows desktop application by name.", "appName", "Name of the app");
        addTool(funcDecls, "openWebsite", "Opens a website URL in the default browser.", "url", "Website URL");
        addTool(funcDecls, "controlVolume", "Controls Windows volume: up, down, or mute.", "action", "up, down, or mute");
        addTool(funcDecls, "getCurrentTime", "Returns current local date and time.", null, null);
        addTool(funcDecls, "getSystemStats", "Returns CPU, RAM, and C drive free space.", null, null);
        addTool(funcDecls, "lockPc", "Locks the Windows PC screen.", null, null);
        addTool(funcDecls, "shutdownAyri", "Shuts down AYRI when the user explicitly says exit or shut down.", null, null);

        ws.sendText(mapper.writeValueAsString(root), true).join();
    }

    private static void addTool(ArrayNode decls, String name, String desc, String paramName, String paramDesc) {
        ObjectNode fn = decls.addObject();
        fn.put("name", name);
        fn.put("description", desc);
        if (paramName != null) {
            ObjectNode params = fn.putObject("parameters");
            params.put("type", "OBJECT");
            ObjectNode prop = params.putObject("properties").putObject(paramName);
            prop.put("type", "STRING");
            prop.put("description", paramDesc);
            params.putArray("required").add(paramName);
        }
    }

    private static void streamMicrophone(AudioFormat micFormat) {
        try {
            DataLine.Info micInfo = new DataLine.Info(TargetDataLine.class, micFormat);
            TargetDataLine mic = (TargetDataLine) AudioSystem.getLine(micInfo);
            mic.open(micFormat);
            mic.start();
            System.out.println("[Mic started] Listening on default Windows microphone...");

            byte[] buffer = new byte[2048];
            while (running.get()) {
                int bytesRead = mic.read(buffer, 0, buffer.length);
                if (bytesRead <= 0) {
                    continue;
                }
                if (System.currentTimeMillis() - lastAudioTime.get() < ECHO_COOLDOWN_MS) {
                    continue;
                }

                byte[] chunk = new byte[bytesRead];
                System.arraycopy(buffer, 0, chunk, 0, bytesRead);
                String base64 = Base64.getEncoder().encodeToString(chunk);

                ObjectNode msg = mapper.createObjectNode();
                ObjectNode media = msg.putObject("realtimeInput").putArray("mediaChunks").addObject();
                media.put("mimeType", "audio/pcm;rate=16000");
                media.put("data", base64);

                ws.sendText(mapper.writeValueAsString(msg), true);
            }
            mic.close();
        } catch (Exception e) {
            System.out.println("[Mic error]: " + e.getMessage());
        }
    }

    private static class AyriSocketListener implements WebSocket.Listener {
        private final StringBuilder textBuffer = new StringBuilder();
        private final ByteArrayOutputStream binaryBuffer = new ByteArrayOutputStream();

        @Override
        public void onOpen(WebSocket webSocket) {
            System.out.println("[WebSocket opened]");
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            textBuffer.append(data);
            if (last) {
                String json = textBuffer.toString();
                textBuffer.setLength(0);
                handleServerMessage(json);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
            byte[] bytes = new byte[data.remaining()];
            data.get(bytes);
            binaryBuffer.write(bytes, 0, bytes.length);
            if (last) {
                String json = binaryBuffer.toString(StandardCharsets.UTF_8);
                binaryBuffer.reset();
                handleServerMessage(json);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            System.out.println("[WebSocket closed] Status: " + statusCode + " | Reason: " + reason);
            shutdownLatch.countDown();
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            System.out.println("[WebSocket error]: " + error.getMessage());
            shutdownLatch.countDown();
        }

        private void handleServerMessage(String json) {
            try {
                JsonNode root = mapper.readTree(json);

                if (root.has("setupComplete")) {
                    System.out.println("[Server]: Setup complete! Ready for your voice.");
                }

                if (root.has("toolCall")) {
                    ArrayNode calls = (ArrayNode) root.get("toolCall").get("functionCalls");
                    ObjectNode reply = mapper.createObjectNode();
                    ArrayNode responses = reply.putObject("toolResponse").putArray("functionResponses");

                    for (JsonNode call : calls) {
                        String id = call.path("id").asText();
                        String name = call.path("name").asText();
                        JsonNode args = call.path("args");
                        System.out.println("[Tool call]: " + name + " " + args);

                        String result = executeTool(name, args);
                        System.out.println("[Tool result]: " + result);

                        ObjectNode resp = responses.addObject();
                        resp.put("id", id);
                        resp.put("name", name);
                        resp.putObject("response").put("result", result);
                    }
                    ws.sendText(mapper.writeValueAsString(reply), true);
                }

                JsonNode serverContent = root.path("serverContent");
                if (!serverContent.isMissingNode()) {
                    String transcript = serverContent.path("outputTranscription").path("text").asText("");
                    if (!transcript.isEmpty()) {
                        System.out.print(transcript);
                    }

                    JsonNode parts = serverContent.path("modelTurn").path("parts");
                    if (parts.isArray()) {
                        for (JsonNode part : parts) {
                            String audioB64 = part.path("inlineData").path("data").asText("");
                            if (!audioB64.isEmpty()) {
                                if (firstAudioLogged.compareAndSet(false, true)) {
                                    System.out.println("[Audio streaming from AYRI...]");
                                }
                                byte[] audioBytes = Base64.getDecoder().decode(audioB64);
                                lastAudioTime.set(System.currentTimeMillis());
                                speaker.write(audioBytes, 0, audioBytes.length);
                                lastAudioTime.set(System.currentTimeMillis());
                            }
                        }
                    }

                    if (serverContent.path("turnComplete").asBoolean(false)) {
                        System.out.println();
                    }
                }
            } catch (Exception e) {
                System.out.println("[Parse error]: " + e.getMessage());
            }
        }

        private String executeTool(String name, JsonNode args) {
            if (name.equals("openApp")) {
                return SystemTools.openApp(args.path("appName").asText(""));
            }
            if (name.equals("openWebsite")) {
                return SystemTools.openWebsite(args.path("url").asText(""));
            }
            if (name.equals("controlVolume")) {
                return SystemTools.controlVolume(args.path("action").asText(""));
            }
            if (name.equals("getCurrentTime")) {
                return SystemTools.getCurrentTime();
            }
            if (name.equals("getSystemStats")) {
                return SystemTools.getSystemStats();
            }
            if (name.equals("lockPc")) {
                return SystemTools.lockPc();
            }
            if (name.equals("shutdownAyri")) {
                shutdownLatch.countDown();
                return "Shutting down now. Goodbye.";
            }
            return "Unknown tool: " + name;
        }
    }
}