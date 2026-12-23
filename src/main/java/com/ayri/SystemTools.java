package com.ayri;

import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;

public class SystemTools {

    public static String openApp(String appName) {
        String name = appName == null ? "" : appName.toLowerCase().trim();
        String target;

        if (name.contains("brave")) {
            target = "brave";
        } else if (name.contains("chrome")) {
            target = "chrome";
        } else if (name.contains("notepad")) {
            target = "notepad";
        } else if (name.contains("calc")) {
            target = "calc";
        } else if (name.contains("vs code") || name.contains("vscode") || name.contains("code")) {
            target = "code";
        } else if (name.contains("eclipse")) {
            target = "eclipse";
        } else if (name.contains("cmd") || name.contains("terminal")) {
            target = "cmd";
        } else if (name.contains("explorer") || name.contains("files")) {
            target = "explorer";
        } else if (name.contains("whatsapp")) {
            target = "whatsapp:";
        } else {
            target = name;
        }

        try {
            new ProcessBuilder("cmd", "/c", "start", "", target).start();
            return "Opened " + target;
        } catch (Exception e) {
            return "Failed to open " + appName;
        }
    }

    public static String typeText(String text, boolean pressEnter) {
        try {
            Thread.sleep(600);
            Robot robot = new Robot();
            robot.setAutoDelay(40);
            pasteText(robot, text);

            if (pressEnter) {
                robot.delay(100);
                robot.keyPress(KeyEvent.VK_ENTER);
                robot.keyRelease(KeyEvent.VK_ENTER);
            }
            return "Typed text successfully";
        } catch (Exception e) {
            return "Failed to type text: " + e.getMessage();
        }
    }

    public static String pressKeyCombo(String combo) {
        try {
            String lower = combo == null ? "" : combo.toLowerCase().trim();
            Robot robot = new Robot();
            robot.setAutoDelay(50);

            if (lower.equals("save") || lower.equals("ctrl+s")) {
                pressTwo(robot, KeyEvent.VK_CONTROL, KeyEvent.VK_S);
            } else if (lower.equals("copy") || lower.equals("ctrl+c")) {
                pressTwo(robot, KeyEvent.VK_CONTROL, KeyEvent.VK_C);
            } else if (lower.equals("paste") || lower.equals("ctrl+v")) {
                pressTwo(robot, KeyEvent.VK_CONTROL, KeyEvent.VK_V);
            } else if (lower.equals("select all") || lower.equals("ctrl+a")) {
                pressTwo(robot, KeyEvent.VK_CONTROL, KeyEvent.VK_A);
            } else if (lower.equals("close window") || lower.equals("alt+f4")) {
                pressTwo(robot, KeyEvent.VK_ALT, KeyEvent.VK_F4);
            } else if (lower.equals("enter")) {
                robot.keyPress(KeyEvent.VK_ENTER);
                robot.keyRelease(KeyEvent.VK_ENTER);
            } else if (lower.equals("new tab") || lower.equals("ctrl+t")) {
                pressTwo(robot, KeyEvent.VK_CONTROL, KeyEvent.VK_T);
            } else {
                return "Unknown shortcut: " + combo;
            }
            return "Executed shortcut: " + combo;
        } catch (Exception e) {
            return "Failed to press shortcut: " + e.getMessage();
        }
    }

    public static String openWebsite(String url) {
        try {
            String target = url == null ? "" : url.trim();
            if (!target.startsWith("http://") && !target.startsWith("https://")) {
                target = "https://" + target;
            }
            new ProcessBuilder("cmd", "/c", "start", "", target).start();
            return "Opened website: " + target;
        } catch (Exception e) {
            return "Failed to open website: " + url;
        }
    }

    public static String runCommand(String command) {
        try {
            new ProcessBuilder("cmd", "/c", command).start();
            return "Executed command: " + command;
        } catch (Exception e) {
            return "Failed to run command: " + e.getMessage();
        }
    }

    public static String focusWindow(String appName) {
        String name = appName == null ? "" : appName.toLowerCase().trim();
        String titleMatch;

        if (name.contains("eclipse")) {
            titleMatch = "Eclipse";
        } else if (name.contains("vs code") || name.contains("vscode") || name.contains("code")) {
            titleMatch = "Visual Studio Code";
        } else if (name.contains("notepad")) {
            titleMatch = "Notepad";
        } else if (name.contains("whatsapp")) {
            titleMatch = "WhatsApp";
        } else if (name.contains("brave")) {
            titleMatch = "Brave";
        } else if (name.contains("chrome")) {
            titleMatch = "Chrome";
        } else {
            titleMatch = appName;
        }

        try {
            String psScript = "$w = New-Object -ComObject WScript.Shell; $w.AppActivate('" + titleMatch.replace("'", "''") + "')";
            new ProcessBuilder("powershell", "-NoProfile", "-Command", psScript).start().waitFor();
            Thread.sleep(400);
            return "Focused window matching: " + titleMatch;
        } catch (Exception e) {
            return "Failed to focus window: " + e.getMessage();
        }
    }

    public static String sendWhatsAppMessage(String contactName, String message, boolean sendNow) {
        try {
            new ProcessBuilder("cmd", "/c", "start", "", "whatsapp:").start();
            Thread.sleep(2500);
            focusWindow("whatsapp");

            Robot robot = new Robot();
            robot.setAutoDelay(50);

            pressTwo(robot, KeyEvent.VK_CONTROL, KeyEvent.VK_F);
            Thread.sleep(400);

            pasteText(robot, contactName);
            Thread.sleep(900);

            robot.keyPress(KeyEvent.VK_DOWN);
            robot.keyRelease(KeyEvent.VK_DOWN);
            Thread.sleep(150);
            robot.keyPress(KeyEvent.VK_ENTER);
            robot.keyRelease(KeyEvent.VK_ENTER);
            Thread.sleep(600);

            pasteText(robot, message);

            if (sendNow) {
                Thread.sleep(200);
                robot.keyPress(KeyEvent.VK_ENTER);
                robot.keyRelease(KeyEvent.VK_ENTER);
                return "Sent WhatsApp message to " + contactName;
            }
            return "Typed WhatsApp message to " + contactName + " without sending";
        } catch (Exception e) {
            return "Failed to automate WhatsApp: " + e.getMessage();
        }
    }

    private static void pasteText(Robot robot, String text) {
        StringSelection selection = new StringSelection(text);
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        clipboard.setContents(selection, null);
        robot.keyPress(KeyEvent.VK_CONTROL);
        robot.keyPress(KeyEvent.VK_V);
        robot.delay(80);
        robot.keyRelease(KeyEvent.VK_V);
        robot.keyRelease(KeyEvent.VK_CONTROL);
    }

    private static void pressTwo(Robot robot, int modifier, int key) {
        robot.keyPress(modifier);
        robot.keyPress(key);
        robot.delay(80);
        robot.keyRelease(key);
        robot.keyRelease(modifier);
    }
}