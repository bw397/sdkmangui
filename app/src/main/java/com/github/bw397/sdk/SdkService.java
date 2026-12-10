package com.github.bw397.sdk;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Talks to SDKMAN by running the {@code sdk} shell function in a bash subprocess.
 * All methods block; call them off the JavaFX application thread.
 */
public class SdkService {

    private final Path sdkmanDir;

    public SdkService() {
        String env = System.getenv("SDKMAN_DIR");
        this.sdkmanDir = env != null && !env.isBlank()
                ? Path.of(env)
                : Path.of(System.getProperty("user.home"), ".sdkman");
    }

    public Path sdkmanDir() {
        return sdkmanDir;
    }

    public boolean isAvailable() {
        return Files.isRegularFile(sdkmanDir.resolve("bin/sdkman-init.sh"));
    }

    public List<Candidate> listCandidates() throws IOException, InterruptedException {
        List<Candidate> list = SdkOutputParser.parseCandidates(run(List.of("list")).output());
        if (list.isEmpty()) {
            // Fall back to SDKMAN's cached candidate list (e.g. when offline).
            Path cache = sdkmanDir.resolve("var/candidates");
            if (Files.isRegularFile(cache)) {
                for (String id : Files.readString(cache).strip().split(",")) {
                    if (!id.isBlank()) {
                        list.add(new Candidate(id.strip(), id.strip(), ""));
                    }
                }
            }
        }
        return list;
    }

    public Map<String, String> currentVersions() throws IOException, InterruptedException {
        return SdkOutputParser.parseCurrent(run(List.of("current")).output());
    }

    public List<CandidateVersion> listVersions(String candidate) throws IOException, InterruptedException {
        Result r = run(List.of("list", candidate));
        List<CandidateVersion> versions = SdkOutputParser.parseVersions(r.output());
        if (versions.isEmpty() && r.exitCode() != 0) {
            throw new IOException("sdk list " + candidate + " failed:\n" + r.output());
        }
        return versions;
    }

    /** Installed versions of a candidate, read from SDKMAN's candidates directory. */
    public List<String> installedVersions(String candidate) {
        Path dir = sdkmanDir.resolve("candidates").resolve(candidate);
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(Files::isDirectory)
                    .map(p -> p.getFileName().toString())
                    .filter(n -> !n.equals("current"))
                    .sorted()
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /**
     * Runs {@code sdk install <candidate> <identifier>}, streaming output line by line.
     *
     * @param makeDefault answer to the "set as default?" prompt
     * @return the process exit code
     */
    public int install(String candidate, String identifier, boolean makeDefault, Consumer<String> output)
            throws IOException, InterruptedException {
        return runStreaming(List.of("install", candidate, identifier), makeDefault ? "y\n" : "n\n", output);
    }

    /** Runs {@code sdk selfupdate}, streaming output line by line; returns the exit code. */
    public int selfUpdate(Consumer<String> output) throws IOException, InterruptedException {
        return runStreaming(List.of("selfupdate"), "", output);
    }

    /** Runs {@code sdk env install} in a project directory (installs what its .sdkmanrc lists). */
    public int envInstall(Path projectDir, Consumer<String> output) throws IOException, InterruptedException {
        return runStreaming(List.of("env", "install"), "", output, projectDir);
    }

    public record Result(int exitCode, String output) {
    }

    public Result run(List<String> args) throws IOException, InterruptedException {
        StringBuilder sb = new StringBuilder();
        int code = runStreaming(args, "", line -> sb.append(line).append('\n'));
        return new Result(code, sb.toString());
    }

    private int runStreaming(List<String> args, String stdin, Consumer<String> output)
            throws IOException, InterruptedException {
        return runStreaming(args, stdin, output, null);
    }

    private int runStreaming(List<String> args, String stdin, Consumer<String> output, Path workDir)
            throws IOException, InterruptedException {
        if (!isAvailable()) {
            throw new IOException("SDKMAN not found in " + sdkmanDir);
        }
        List<String> cmd = new ArrayList<>(List.of(
                "bash", "-c",
                "source \"$SDKMAN_DIR/bin/sdkman-init.sh\" && sdkman_colour_enable=false && sdk \"$@\"",
                "sdk"));
        cmd.addAll(args);
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        if (workDir != null) {
            pb.directory(workDir.toFile());
        }
        pb.environment().put("SDKMAN_DIR", sdkmanDir.toString());
        pb.environment().put("PAGER", "cat");
        Process p = pb.start();
        try (OutputStream in = p.getOutputStream()) {
            in.write(stdin.getBytes(StandardCharsets.UTF_8));
        }
        try (Reader r = new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8)) {
            // Split on \r as well as \n so curl's progress bar becomes separate lines.
            StringBuilder line = new StringBuilder();
            int c;
            int prev = -1;
            while ((c = r.read()) != -1) {
                if (c == '\n' || c == '\r') {
                    if (!line.isEmpty()) {
                        output.accept(SdkOutputParser.stripAnsi(line.toString()));
                        line.setLength(0);
                    } else if (c == '\n' && prev != '\r') {
                        output.accept("");
                    }
                    prev = c;
                } else {
                    prev = c;
                    line.append((char) c);
                }
            }
            if (!line.isEmpty()) {
                output.accept(SdkOutputParser.stripAnsi(line.toString()));
            }
        }
        return p.waitFor();
    }
}
