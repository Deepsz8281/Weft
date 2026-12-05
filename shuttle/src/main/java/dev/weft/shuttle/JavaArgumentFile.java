package dev.weft.shuttle;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

final class JavaArgumentFile implements AutoCloseable {
    private final Path file;

    private JavaArgumentFile(Path file) {
        this.file = file;
    }

    static JavaArgumentFile write(Path directory, List<String> arguments) throws IOException {
        Files.createDirectories(directory);
        Path file = Files.createTempFile(directory, "shuttle-", ".args");
        try {
            Files.write(file, arguments.stream().map(JavaArgumentFile::quote).toList());
            return new JavaArgumentFile(file);
        } catch (IOException e) {
            Files.deleteIfExists(file);
            throw e;
        }
    }

    String argument() {
        return "@" + file.toAbsolutePath();
    }

    private static String quote(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t").replace("\f", "\\f") + "\"";
    }

    @Override public void close() throws IOException {
        Files.deleteIfExists(file);
    }
}
