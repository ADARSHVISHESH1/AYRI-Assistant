package com.ayri;

import org.json.JSONArray;
import org.json.JSONObject;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.TargetDataLine;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;

public class AyriMain {

    private static final String WS_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=";
    private static final String MODEL = "models/gemini-live-1";

    private static AyriWindow window;
    private static SourceDataLine speaker;
    private static volatile boolean running = true;

    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("GEMINI_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.out.println("ERROR: GEMINI_API_KEY environment variable is missing or empty.");
            System.exit(1);
        }

        window = AyriWindow.launch();

        AudioFormat speakerFormat = new AudioFormat(24000, 16, 1, true, false);
        DataLine.Info speakerInfo = new DataLine.Info(SourceDataLine.class, speakerFormat);
        speaker = (SourceDataLine) AudioSystem.getLine(speakerInfo);
        speaker.open(speakerFormat);
        speaker.start();

        CountDownLatch latch = new CountDownLatch(1);
        HttpClient client = HttpClient.newHttpClient();

        WebSocket ws = client.newWebSocketBuilder()
                .buildAsync(URI.create(WS_URL + apiKey), new AyriSocketListener(latch))
                .join();

        sendSetupMessage(ws);
        startMicrophoneStream(ws);

        latch.await();
    }

    private static void sendSetupMessage(WebSocket ws) {
        JSONObject voiceConfig = new JSONObject()
                .put("prebuiltVoiceConfig", new JSONObject().put("voiceName", "Kore"));

        JSONObject generationConfig = new JSONObject()
                .put("responseModalities", new JSONArray().put("AUDIO"))
                .put("speechConfig", new JSONObject().put("voiceConfig", voiceConfig));

        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy, hh:mm a"));
        JSONObject systemInstruction = new JSONObject()
                .put("parts", new JSONArray().put(
                        new JSONObject().put("text",
                                "You are AYRI, a concise and helpful Windows desktop voice assistant. "
                                + "Current local date and time in India: " + now + ".")));

        JSONObject openAppParams = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("appName", new JSONObject().put("type", "STRING").put("description", "Name of the Windows app to open")))
                .put("required", new JSONArray().put("appName"));

        JSONObject typeTextParams = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("text", new JSONObject().put("type", "STRING").put("description", "The exact text to type or paste into the active window"))
                        .put("pressEnter", new JSONObject().put("type", "BOOLEAN").put("description", "Whether to press Enter after typing")))
                .put("required", new JSONArray().put("text"));

        JSONObject shortcutParams = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("combo", new JSONObject().put("type", "STRING").put("description", "Shortcut such as ctrl+s, ctrl+c, ctrl+v, ctrl+a, alt+f4, ctrl+t, or enter")))
                .put("required", new JSONArray().put("combo"));

        JSONObject websiteParams = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("url", new JSONObject().put("type", "STRING").put("description", "Website URL to open")))
                .put("required", new JSONArray().put("url"));

        JSONObject commandParams = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("command", new JSONObject().put("type", "STRING").put("description", "Safe Windows cmd command to run")))
                .put("required", new JSONArray().put("command"));

        JSONObject focusWindowParams = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("appName", new JSONObject().put("type", "STRING").put("description", "Name of an already-open app window to bring to the front, such as Eclipse, VS Code, Notepad, or WhatsApp")))
                .put("required", new JSONArray().put("appName"));

        JSONObject whatsappParams = new JSONObject()
                .put("type", "OBJECT")
                .put("properties", new JSONObject()
                        .put("contactName", new JSONObject().put("type", "STRING").put("description", "Name of the contact to search in WhatsApp Desktop"))
                        .put("message", new JSONObject().put("type", "STRING").put("description", "Message text to type"))
                        .put("sendNow", new JSONObject().put("type", "BOOLEAN").put("description", "True only if the user explicitly asks to send the message immediately, false to just type it")))
                .put("required", new JSONArray().put("contactName").put("message"));

        JSONArray declarations = new JSONArray()
                .put(new JSONObject()
                        .put("name", "openApp")
                        .put("description", "Opens a local Windows application")
                        .put("parameters", openAppParams))
                .put(new JSONObject()
                        .put("name", "typeText")
                        .put("description", "Types or pastes text into whichever Windows window is currently focused (like Notepad, Eclipse, VS Code, or browser)")
                        .put("parameters", typeTextParams))
                .put(new JSONObject()
                        .put("name", "pressKeyCombo")
                        .put("description", "Presses a Windows keyboard shortcut in the active window")
                        .put("parameters", shortcutParams))
                .put(new JSONObject()
                        .put("name", "openWebsite")
                        .put("description", "Opens a website URL in the default browser")
                        .put("parameters", websiteParams))
                .put(new JSONObject()
                        .put("name", "runCommand")
                        .put("description", "Runs a Windows cmd command")
                        .put("parameters", commandParams))
                .put(new JSONObject()
                        .put("name", "focusWindow")
                        .put("description", "Brings an already-open Windows application like Eclipse or VS Code to the front so typeText can write code into it")
                        .put("parameters", focusWindowParams))
                .put(new JSONObject()
                        .put("name", "sendWhatsAppMessage")
                        .put("description", "Opens WhatsApp Desktop, searches for a contact name, and types or sends a message")
                        .put("parameters", whatsappParams))
                .put(new JSONObject()
                        .put("name", "shutdownAyri")
                        .put("description", "Closes and exits the AYRI assistant"));

        JSONObject functionDeclarations = new JSONObject()
                .put("functionDeclarations", declarations);

        JSONObject setup = new JSONObject()
                .put("model", MODEL)
                .put("generationConfig", generationConfig)
                .put("systemInstruction", systemInstruction)
                .put("tools", new JSONArray().put(functionDeclarations));

        String payload = new JSONObject().put("setup", setup).toString();
        System.out.println("Sending setup message...");
        ws.sendText(payload, true);
    }

    private static void startMicrophoneStream(WebSocket ws) {
        Thread micThread = new Thread(() -> {
            try {
                AudioFormat micFormat = new AudioFormat(16000, 16, 1, true, false);
                DataLine.Info micInfo = new DataLine.Info(TargetDataLine.class, micFormat);
                TargetDataLine mic = (TargetDataLine) AudioSystem.getLine(micInfo);
                mic.open(micFormat);
                mic.start();
                System.out.println("Microphone started.");

                byte[] buffer = new byte[1024];
                while (running) {
                    int read = mic.read(buffer, 0, buffer.length);
                    if (read > 0) {
                        byte[] chunk = new byte[read];
                        System.arraycopy(buffer, 0, chunk, 0, read);
                        String base64Audio = Base64.getEncoder().encodeToString(chunk);

                        JSONObject mediaChunk = new JSONObject()
                                .put("mimeType", "audio/pcm;rate=16000")
                                .put("data", base64Audio);

                        JSONObject realtimeInput = new JSONObject()
                                .put("mediaChunks", new JSONArray().put(mediaChunk));

                        ws.sendText(new JSONObject().put("realtimeInput", realtimeInput).toString(), true);
                    }
                }
                mic.stop();
                mic.close();
            } catch (Exception e) {
                System.out.println("MIC ERROR:");
                e.printStackTrace();
                running = false;
            }
        });
        micThread.setDaemon(true);
        micThread.start();
    }

    private static void playAudioChunk(String base64Data) {
        byte[] pcmBytes = Base64.getDecoder().decode(base64Data);
        float sum = 0;
        for (int i = 0; i < pcmBytes.length - 1; i += 2) {
            short sample = (short) ((pcmBytes[i + 1] << 8) | (pcmBytes[i] & 0xFF));
            sum += Math.abs(sample) / 32768.0f;
        }
        float level = pcmBytes.length > 1 ? sum / (pcmBytes.length / 2.0f) : 0.0f;

        if (window != null) {
            window.setSpeaking(level > 0.01f);
            window.setAudioLevel(level * 4.0f);
        }

        speaker.write(pcmBytes, 0, pcmBytes.length);
    }

    private static void handleToolCalls(WebSocket ws, JSONObject toolCall) {
        JSONArray functionCalls = toolCall.optJSONArray("functionCalls");
        if (functionCalls == null) {
            return;
        }

        JSONArray responses = new JSONArray();
        for (int i = 0; i < functionCalls.length(); i++) {
            JSONObject call = functionCalls.getJSONObject(i);
            String id = call.optString("id");
            String name = call.optString("name");
            JSONObject args = call.optJSONObject("args");
            String result = "Done";

            System.out.println("Tool call received: " + name);

            if ("openApp".equals(name) && args != null) {
                String appName = args.optString("appName", "");
                result = SystemTools.openApp(appName);
            } else if ("typeText".equals(name) && args != null) {
                String text = args.optString("text", "");
                boolean pressEnter = args.optBoolean("pressEnter", false);
                result = SystemTools.typeText(text, pressEnter);
            } else if ("pressKeyCombo".equals(name) && args != null) {
                String combo = args.optString("combo", "");
                result = SystemTools.pressKeyCombo(combo);
            } else if ("openWebsite".equals(name) && args != null) {
                String url = args.optString("url", "");
                result = SystemTools.openWebsite(url);
            } else if ("runCommand".equals(name) && args != null) {
                String command = args.optString("command", "");
                result = SystemTools.runCommand(command);
            } else if ("focusWindow".equals(name) && args != null) {
                String appName = args.optString("appName", "");
                result = SystemTools.focusWindow(appName);
            } else if ("sendWhatsAppMessage".equals(name) && args != null) {
                String contactName = args.optString("contactName", "");
                String message = args.optString("message", "");
                boolean sendNow = args.optBoolean("sendNow", false);
                result = SystemTools.sendWhatsAppMessage(contactName, message, sendNow);
            } else if ("shutdownAyri".equals(name)) {
                running = false;
                if (window != null) {
                    window.dispose();
                }
                System.exit(0);
            }

            JSONObject functionResponse = new JSONObject()
                    .put("id", id)
                    .put("name", name)
                    .put("response", new JSONObject().put("result", result));
            responses.put(functionResponse);
        }

        JSONObject reply = new JSONObject()
                .put("toolResponse", new JSONObject().put("functionResponses", responses));
        ws.sendText(reply.toString(), true);
    }

    private static class AyriSocketListener implements WebSocket.Listener {

        private final CountDownLatch latch;
        private final StringBuilder textBuffer = new StringBuilder();

        public AyriSocketListener(CountDownLatch latch) {
            this.latch = latch;
        }

        @Override
        public void onOpen(WebSocket webSocket) {
            System.out.println("WebSocket connected.");
            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            textBuffer.append(data);
            if (last) {
                processMessage(webSocket, textBuffer.toString());
                textBuffer.setLength(0);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
            byte[] bytes = new byte[data.remaining()];
            data.get(bytes);
            textBuffer.append(new String(bytes, StandardCharsets.UTF_8));
            if (last) {
                processMessage(webSocket, textBuffer.toString());
                textBuffer.setLength(0);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            System.out.println("CLOSED: " + statusCode + " - " + reason);
            running = false;
            latch.countDown();
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            System.out.println("WEBSOCKET ERROR:");
            error.printStackTrace();
            running = false;
            latch.countDown();
        }

        private void processMessage(WebSocket webSocket, String jsonText) {
            try {
                JSONObject root = new JSONObject(jsonText);

                if (root.has("setupComplete")) {
                    System.out.println("Setup complete. Ready for voice.");
                }

                if (root.has("toolCall")) {
                    handleToolCalls(webSocket, root.getJSONObject("toolCall"));
                }

                JSONObject serverContent = root.optJSONObject("serverContent");
                if (serverContent != null) {
                    JSONObject modelTurn = serverContent.optJSONObject("modelTurn");
                    if (modelTurn != null) {
                        JSONArray parts = modelTurn.optJSONArray("parts");
                        if (parts != null) {
                            for (int i = 0; i < parts.length(); i++) {
                                JSONObject part = parts.getJSONObject(i);
                                JSONObject inlineData = part.optJSONObject("inlineData");
                                if (inlineData != null && inlineData.has("data")) {
                                    playAudioChunk(inlineData.getString("data"));
                                }
                            }
                        }
                    }

                    if (serverContent.optBoolean("turnComplete", false)) {
                        if (window != null) {
                            window.setSpeaking(false);
                            window.setAudioLevel(0.0f);
                        }
                    }
                }
            } catch (Exception e) {
                System.out.println("MESSAGE ERROR:");
                e.printStackTrace();
                if (window != null) {
                    window.setSpeaking(false);
                    window.setAudioLevel(0.0f);
                }
            }
        }
    }
}