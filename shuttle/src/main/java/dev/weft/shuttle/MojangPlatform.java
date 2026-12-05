package dev.weft.shuttle;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.gradle.api.GradleException;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

record MojangPlatform(String os, String arch, String version) {
    static MojangPlatform from(Map<String, String> properties) {
        String name = properties.get("os.name").toLowerCase(Locale.ROOT);
        String os;
        if (name.startsWith("windows")) {
            os = "windows";
        } else if (name.startsWith("mac") || name.startsWith("darwin")) {
            os = "osx";
        } else if (name.startsWith("linux")) {
            os = "linux";
        } else {
            throw new GradleException("Unsupported Minecraft client operating system: " + name);
        }
        return new MojangPlatform(os, properties.get("os.arch"), properties.get("os.version"));
    }

    boolean allows(JsonArray rules) {
        if (rules == null) {
            return true;
        }
        boolean allowed = false;
        for (var item : rules) {
            var rule = item.getAsJsonObject();
            if (rule.has("os") && !matches(rule.getAsJsonObject("os"))) {
                continue;
            }
            // Local runs enable none of the launcher features (Quick Play, demo, custom resolution, etc.).
            if (rule.has("features") && rule.getAsJsonObject("features").entrySet().stream()
                    .anyMatch(feature -> feature.getValue().getAsBoolean())) {
                continue;
            }
            allowed = switch (rule.get("action").getAsString()) {
                case "allow" -> true;
                case "disallow" -> false;
                default -> throw new GradleException("Unknown Mojang rule action: " + rule.get("action"));
            };
        }
        return allowed;
    }

    private boolean matches(JsonObject filter) {
        return (!filter.has("name") || os.equals(filter.get("name").getAsString()))
                && (!filter.has("arch") || arch.equals(filter.get("arch").getAsString()))
                && (!filter.has("version") || Pattern.compile(filter.get("version").getAsString()).matcher(version).find());
    }

    String nativeClassifier(String template) {
        return template.replace("${arch}", arch.contains("64") ? "64" : "32");
    }
}
