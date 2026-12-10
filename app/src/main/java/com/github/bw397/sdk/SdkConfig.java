package com.github.bw397.sdk;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * SDKMAN's {@code etc/config} file (what {@code sdk config} opens in an editor).
 * Comments, blank lines and the order of entries are preserved when saving.
 */
public final class SdkConfig {

    public enum Type { BOOLEAN, INTEGER, TEXT }

    /** Description of a setting, either a known SDKMAN setting or one inferred from the file. */
    public record Setting(String key, String label, String description, Type type, String defaultValue) {
    }

    /** Settings SDKMAN understands, in display order. */
    public static final List<Setting> KNOWN = List.of(
            new Setting("sdkman_auto_answer", "Auto answer",
                    "Answer 'yes' to all prompts (e.g. make newly installed versions the default)", Type.BOOLEAN, "false"),
            new Setting("sdkman_auto_complete", "Shell completion",
                    "Enable bash/zsh completion for the sdk command", Type.BOOLEAN, "true"),
            new Setting("sdkman_auto_env", "Auto env",
                    "Switch versions automatically when entering a directory with a .sdkmanrc file", Type.BOOLEAN, "false"),
            new Setting("sdkman_auto_update", "Auto update",
                    "Update SDKMAN automatically (otherwise run self-update)", Type.BOOLEAN, "true"),
            new Setting("sdkman_selfupdate_feature", "Self-update",
                    "Allow SDKMAN to update itself", Type.BOOLEAN, "true"),
            new Setting("sdkman_beta_channel", "Beta channel",
                    "Use the beta channel for SDKMAN updates", Type.BOOLEAN, "false"),
            new Setting("sdkman_colour_enable", "Coloured output",
                    "Use colours in terminal output", Type.BOOLEAN, "true"),
            new Setting("sdkman_checksum_enable", "Verify checksums",
                    "Check the checksum of downloaded archives", Type.BOOLEAN, "true"),
            new Setting("sdkman_healthcheck_enable", "Health check",
                    "Check that the SDKMAN installation is healthy", Type.BOOLEAN, "true"),
            new Setting("sdkman_native_enable", "Native extensions",
                    "Use the native (Rust) implementation of commands where available", Type.BOOLEAN, "true"),
            new Setting("sdkman_insecure_ssl", "Insecure SSL",
                    "Skip SSL certificate verification (not recommended)", Type.BOOLEAN, "false"),
            new Setting("sdkman_debug_mode", "Debug mode",
                    "Print debug output", Type.BOOLEAN, "false"),
            new Setting("sdkman_curl_connect_timeout", "Connect timeout (s)",
                    "Seconds to wait for a connection to the SDKMAN servers", Type.INTEGER, "7"),
            new Setting("sdkman_curl_max_time", "Max request time (s)",
                    "Maximum seconds for an API request", Type.INTEGER, "10"),
            new Setting("sdkman_curl_retry", "Download retries",
                    "Number of times curl retries a failed download", Type.INTEGER, "0"),
            new Setting("sdkman_curl_retry_max_time", "Retry max time (s)",
                    "Maximum seconds spent retrying a download", Type.INTEGER, "60"),
            new Setting("sdkman_curl_continue", "Resume downloads",
                    "Resume interrupted downloads instead of starting over", Type.BOOLEAN, "true"));

    private static final Pattern ENTRY = Pattern.compile("^\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*=(.*)$");

    private final Path file;
    private final List<String> lines;
    /** Key -> current value, in file order. */
    private final Map<String, String> values = new LinkedHashMap<>();

    private SdkConfig(Path file, List<String> lines) {
        this.file = file;
        this.lines = new ArrayList<>(lines);
        for (String line : lines) {
            Matcher m = ENTRY.matcher(line);
            if (m.matches()) {
                values.put(m.group(1), m.group(2).strip());
            }
        }
    }

    public static SdkConfig load(Path file) throws IOException {
        List<String> lines = Files.isRegularFile(file)
                ? Files.readAllLines(file, StandardCharsets.UTF_8)
                : List.of();
        return new SdkConfig(file, lines);
    }

    public Path file() {
        return file;
    }

    /** Known settings first, then any other keys found in the file. */
    public List<Setting> settings() {
        List<Setting> result = new ArrayList<>(KNOWN);
        for (Map.Entry<String, String> e : values.entrySet()) {
            if (KNOWN.stream().noneMatch(s -> s.key().equals(e.getKey()))) {
                result.add(new Setting(e.getKey(), e.getKey(), "Custom setting", infer(e.getValue()), e.getValue()));
            }
        }
        return result;
    }

    /** The value in the file, or the setting's default when the file doesn't set it. */
    public String get(Setting setting) {
        return values.getOrDefault(setting.key(), setting.defaultValue());
    }

    public boolean isSetInFile(String key) {
        return values.containsKey(key);
    }

    /** Sets a value; a key that isn't in the file is only added when it differs from the default. */
    public void set(Setting setting, String value) {
        String key = setting.key();
        if (!values.containsKey(key) && value.equals(setting.defaultValue())) {
            return;
        }
        values.put(key, value);
        for (int i = 0; i < lines.size(); i++) {
            Matcher m = ENTRY.matcher(lines.get(i));
            if (m.matches() && m.group(1).equals(key)) {
                lines.set(i, key + "=" + value);
                return;
            }
        }
        lines.add(key + "=" + value);
    }

    public String render() {
        return lines.isEmpty() ? "" : String.join("\n", lines) + "\n";
    }

    /** Writes the file atomically (temp file + move). */
    public void save() throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = Files.createTempFile(file.getParent(), "config", ".tmp");
        try {
            Files.writeString(tmp, render(), StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    static Type infer(String value) {
        if (value.equals("true") || value.equals("false")) {
            return Type.BOOLEAN;
        }
        if (value.matches("\\d+")) {
            return Type.INTEGER;
        }
        return Type.TEXT;
    }
}
