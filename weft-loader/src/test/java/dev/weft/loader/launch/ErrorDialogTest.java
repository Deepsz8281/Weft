package dev.weft.loader.launch;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class ErrorDialogTest {
    @Test
    void picksGermanForGermanLocalesAndEnglishOtherwise() {
        assertEquals("Schließen", ErrorDialog.Texts.forLocale(Locale.GERMANY).close());
        assertEquals("mods-Ordner öffnen", ErrorDialog.Texts.forLocale(Locale.forLanguageTag("de-AT")).openMods());
        assertEquals("Close", ErrorDialog.Texts.forLocale(Locale.US).close());
        assertEquals("Open mods folder", ErrorDialog.Texts.forLocale(Locale.FRANCE).openMods());
    }

    @Test
    void isOffWhenDisabledOrOnTheServer() {
        String previous = System.getProperty(ErrorDialog.PROPERTY);
        System.setProperty(ErrorDialog.PROPERTY, "false");
        try {
            assertFalse(ErrorDialog.enabled(LaunchSide.CLIENT));
            System.setProperty(ErrorDialog.PROPERTY, "true");
            assertFalse(ErrorDialog.enabled(LaunchSide.SERVER));
        } finally {
            if (previous == null) System.clearProperty(ErrorDialog.PROPERTY);
            else System.setProperty(ErrorDialog.PROPERTY, previous);
        }
    }
}
