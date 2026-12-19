package com.ayri;

import java.awt.Desktop;
import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.net.URI;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

public class SystemTools {

    public static String openApp(String appName) {
        if (appName == null || appName.isBlank()) {
            return "Please specify an app name.";
        }
        String name = appName.toLowerCase().trim();

        Map<String, String> uriApps = Map.ofEntries(
            Map.entry("whatsapp", "whatsapp:"),
            Map.entry("settings", "ms-settings:"),
            Map.entry("calculator", "calc"),
            Map.entry("calc", "calc"),
            Map.entry("notepad", "notepad"),
            Map.entry("paint", "mspaint"),
            Map.entry("cmd", "cmd"),
            Map.entry("powershell", "powershell"),
            Map.entry("explorer", "explorer"),
            Map.entry("file explorer", "explorer"),
            Map.entry("task manager", "taskmgr"),
            Map.entry("spotify", "spotify:"),
            Map.entry("store", "ms-windows-store:")
        );

        try {
            if (uriApps.containsKey(name)) {
                String target = uriApps.get(name);
                new ProcessBuilder("cmd.exe", "/c", "start", "", target).start();
                return "Opening " + appName + ".";
            }

            if (name.equals("eclipse")) {
                new ProcessBuilder("C:\\eclipse\\eclipse.exe").start();
                return "Opening Eclipse IDE.";
            }
            if (name.equals("pgadmin")) {
                new ProcessBuilder("C:\\Program Files\\pgAdmin 4\\runtime\\pgAdmin4.exe").start();
                return "Opening pgAdmin 4.";
            }
            if (name.equals("git bash")) {
                new ProcessBuilder("C:\\Program Files\\Git\\git-bash.exe").start();
                return "Opening Git Bash.";
            }
            if (name.equals("postman")) {
                String path = System.getenv("LOCALAPPDATA") + "\\Postman\\Postman.exe";
                new ProcessBuilder(path).start();
                return "Opening Postman.";
            }
            if (name.equals("brave")) {
                String path = "C:\\Program Files\\BraveSoftware\\Brave-Browser\\Application\\brave.exe";
                new ProcessBuilder(path).start();
                return "Opening Brave browser.";
            }
            if (name.equals("vscode") || name.equals("vs code")) {
                String path = System.getenv("LOCALAPPDATA") + "\\Programs\\Microsoft VS Code\\Code.exe";
                new ProcessBuilder(path).start();
                return "Opening VS Code.";
            }

            new ProcessBuilder("cmd.exe", "/c", "start", "", name).start();
            return "Launching " + appName + ".";
        } catch (Exception e) {
            return "Could not open " + appName + ": " + e.getMessage();
        }
    }

    public static String openWebsite(String url) {
        try {
            if (!url.startsWith("http")) {
                url = "https://" + url;
            }
            Desktop.getDesktop().browse(new URI(url));
            return "Opening " + url;
        } catch (Exception e) {
            return "Could not open website: " + e.getMessage();
        }
    }

    public static String getCurrentTime() {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("EEEE, MMMM dd, yyyy 'at' hh:mm a");
        return LocalDateTime.now().format(fmt);
    }

    public static String getSystemStats() {
        OperatingSystemMXBean os = ManagementFactory.getOperatingSystemMXBean();
        double load = os.getSystemLoadAverage();
        int processors = os.getAvailableProcessors();
        long freeJvmRam = Runtime.getRuntime().freeMemory() / (1024 * 1024);
        long totalJvmRam = Runtime.getRuntime().totalMemory() / (1024 * 1024);
        File cDrive = new File("C:\\");
        long freeDisk = cDrive.getFreeSpace() / (1024 * 1024 * 1024);

        return String.format(
            "CPU cores available: %d. Load average: %.2f. JVM memory free: %d MB out of %d MB. C drive has %d GB free.",
            processors, load < 0 ? 0.0 : load, freeJvmRam, totalJvmRam, freeDisk
        );
    }

    public static String controlVolume(String action) {
        String cmd = action.toLowerCase().trim();
        try {
            String psKey;
            if (cmd.equals("mute")) {
                psKey = "(New-Object -ComObject WScript.Shell).SendKeys([char]173)";
            } else if (cmd.equals("up")) {
                psKey = "1..5 | ForEach-Object { (New-Object -ComObject WScript.Shell).SendKeys([char]175) }";
            } else if (cmd.equals("down")) {
                psKey = "1..5 | ForEach-Object { (New-Object -ComObject WScript.Shell).SendKeys([char]174) }";
            } else {
                return "Specify up, down, or mute.";
            }
            new ProcessBuilder("powershell.exe", "-Command", psKey).start();
            return "Volume " + cmd + " done.";
        } catch (Exception e) {
            return "Could not change volume: " + e.getMessage();
        }
    }

    public static String lockPc() {
        try {
            new ProcessBuilder("rundll32.exe", "user32.dll,LockWorkStation").start();
            return "Locking your PC.";
        } catch (Exception e) {
            return "Could not lock PC: " + e.getMessage();
        }
    }
}