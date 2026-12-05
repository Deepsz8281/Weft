package dev.weft.loader.launch;

import dev.weft.loader.WeftLog;

import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Shows a launch failure in a window before Minecraft opens one, so players who never look at the
 * launcher log still see which mods are missing or broken. The log line is always written first.
 */
final class ErrorDialog {
    /** Set to {@code false} to suppress the window, for example in automated smoke runs. */
    static final String PROPERTY = "weft.errorDialog";

    private ErrorDialog() {}

    static boolean enabled(LaunchSide side) {
        if (side != LaunchSide.CLIENT || GraphicsEnvironment.isHeadless()) {
            return false;
        }
        String setting = System.getProperty(PROPERTY);
        if (setting != null) {
            return Boolean.parseBoolean(setting);
        }
        // Development runs print the error in the IDE or Gradle console, where a modal window only gets in the way.
        return System.getProperty("weft.dev.mods") == null && System.getProperty("weft.dev.jars") == null;
    }

    static void show(LaunchSide side, String version, String message, Path modsDir) {
        if (!enabled(side)) {
            return;
        }
        try {
            SwingUtilities.invokeAndWait(() -> {
                try {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException ignored) {
                    // The default look and feel still shows the message.
                }
                var text = new JTextArea(message);
                text.setEditable(false);
                text.setLineWrap(true);
                text.setWrapStyleWord(true);
                text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
                var scroll = new JScrollPane(text);
                scroll.setPreferredSize(new Dimension(640, Math.min(420, 80 + 18 * (int) message.lines().count())));
                boolean canOpen = modsDir != null && Files.isDirectory(modsDir) && Desktop.isDesktopSupported()
                        && Desktop.getDesktop().isSupported(Desktop.Action.OPEN);
                var t = Texts.forLocale(java.util.Locale.getDefault());
                Object[] options = canOpen ? new Object[]{t.openMods(), t.close()} : new Object[]{t.close()};
                // Copies without closing the window, so players can paste the report when asking for help.
                var copy = new javax.swing.JButton(t.copy());
                copy.addActionListener(event -> {
                    try {
                        java.awt.Toolkit.getDefaultToolkit().getSystemClipboard().setContents(
                                new java.awt.datatransfer.StringSelection("Weft " + version + ": mod loading failed\n" + message), null);
                        copy.setText(t.copied());
                    } catch (RuntimeException e) {
                        copy.setText(t.copyFailed());
                    }
                });
                int choice = JOptionPane.showOptionDialog(null,
                        new Object[]{t.intro(), scroll, copy,
                                t.fix(),
                                WeftLog.filePath() == null ? "" : t.log() + WeftLog.filePath()},
                        "Weft " + version + " – " + t.title(), JOptionPane.DEFAULT_OPTION,
                        JOptionPane.ERROR_MESSAGE, null, options, options[options.length - 1]);
                if (canOpen && choice == 0) {
                    try {
                        Desktop.getDesktop().open(modsDir.toFile());
                    } catch (java.io.IOException | RuntimeException e) {
                        WeftLog.warn("Could not open " + modsDir + ": " + e);
                    }
                }
            });
        } catch (Throwable e) {
            // The window is a convenience: a broken display must not hide the original error.
            WeftLog.warn("Could not show the error window: " + e);
        }
    }

    /** Window texts. The report itself stays in English, so it can be shared and searched. */
    record Texts(String title, String intro, String fix, String log, String copy, String copied, String copyFailed,
                 String openMods, String close) {
        static Texts forLocale(java.util.Locale locale) {
            if (locale.getLanguage().equals("de")) {
                return new Texts("Laden der Mods fehlgeschlagen", "Minecraft konnte wegen eines Mod-Problems nicht starten:",
                        "Behebe die oben genannten Probleme im mods-Ordner und starte das Spiel dann erneut.",
                        "Vollständiges Weft-Log: ", "Bericht kopieren", "Kopiert", "Kopieren fehlgeschlagen",
                        "mods-Ordner öffnen", "Schließen");
            }
            return new Texts("mod loading failed", "Minecraft could not start because of a mod problem:",
                    "Fix the mods listed above in the mods folder, then start the game again.",
                    "Full Weft log: ", "Copy report", "Copied", "Copy failed", "Open mods folder", "Close");
        }
    }
}
