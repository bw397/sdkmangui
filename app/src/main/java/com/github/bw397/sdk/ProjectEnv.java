package com.github.bw397.sdk;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A project directory's {@code .sdkmanrc}: the per-directory equivalent of {@code sdk use},
 * applied by {@code sdk env} (or automatically with {@code sdkman_auto_env=true}).
 */
public final class ProjectEnv {

    public static final String FILE_NAME = ".sdkmanrc";
    private static final Pattern ENTRY = Pattern.compile("^\\s*([A-Za-z0-9_.-]+)\\s*=\\s*(\\S+)\\s*$");

    private final Path dir;
    private final List<String> lines;
    private final Map<String, String> versions = new LinkedHashMap<>();

    private ProjectEnv(Path dir, List<String> lines) {
        this.dir = dir;
        this.lines = new ArrayList<>(lines);
        for (String line : lines) {
            Matcher m = ENTRY.matcher(line);
            if (m.matches() && !line.strip().startsWith("#")) {
                versions.put(m.group(1), m.group(2));
            }
        }
    }

    public static ProjectEnv load(Path dir) throws IOException {
        Path file = dir.resolve(FILE_NAME);
        return new ProjectEnv(dir, Files.isRegularFile(file)
                ? Files.readAllLines(file, StandardCharsets.UTF_8) : List.of());
    }

    public Path dir() {
        return dir;
    }

    public Path file() {
        return dir.resolve(FILE_NAME);
    }

    public boolean exists() {
        return Files.isRegularFile(file());
    }

    /** Candidate id -> version, in file order. */
    public Map<String, String> versions() {
        return Map.copyOf(versions);
    }

    public String get(String candidate) {
        return versions.get(candidate);
    }

    /** Sets the version for a candidate, or removes it when {@code version} is null. */
    public void set(String candidate, String version) {
        int index = -1;
        for (int i = 0; i < lines.size(); i++) {
            Matcher m = ENTRY.matcher(lines.get(i));
            if (m.matches() && !lines.get(i).strip().startsWith("#") && m.group(1).equals(candidate)) {
                index = i;
                break;
            }
        }
        if (version == null) {
            versions.remove(candidate);
            if (index >= 0) {
                lines.remove(index);
            }
            return;
        }
        versions.put(candidate, version);
        if (index >= 0) {
            lines.set(index, candidate + "=" + version);
        } else {
            if (lines.isEmpty()) {
                // same header as `sdk env init`
                lines.add("# Enable auto-env through the sdkman_auto_env config");
                lines.add("# Add key=value pairs of SDKs to use below");
            }
            lines.add(candidate + "=" + version);
        }
    }

    public String render() {
        return lines.isEmpty() ? "" : String.join("\n", lines) + "\n";
    }

    public void save() throws IOException {
        Files.writeString(file(), render(), StandardCharsets.UTF_8);
    }
}
