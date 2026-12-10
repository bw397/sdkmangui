package com.github.bw397.sdk;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses the textual output of the various {@code sdk} sub-commands. */
public final class SdkOutputParser {

    private static final Pattern ANSI = Pattern.compile("\u001B\\[[;\\d]*[A-Za-z]");
    private static final Pattern CANDIDATE_TITLE = Pattern.compile("^(\\S.*?) \\(([^)]*)\\)\\s*(https?://\\S+)$");
    private static final Pattern INSTALL_HINT = Pattern.compile("^\\s*\\$ sdk install (\\S+)\\s*$");
    private static final Pattern CURRENT_LINE = Pattern.compile("^\\s*(\\S+)\\s+(\\S+)\\s*$");

    private SdkOutputParser() {
    }

    public static String stripAnsi(String s) {
        return ANSI.matcher(s).replaceAll("");
    }

    /** Parses the output of {@code sdk list} (the candidate overview). */
    public static List<Candidate> parseCandidates(String output) {
        List<Candidate> result = new ArrayList<>();
        String title = null;
        String latest = "";
        String homepage = "";
        List<String> description = new ArrayList<>();
        for (String raw : lines(output)) {
            String line = raw.stripTrailing();
            Matcher t = CANDIDATE_TITLE.matcher(line);
            Matcher h = INSTALL_HINT.matcher(line);
            if (h.matches()) {
                String id = h.group(1);
                result.add(new Candidate(id, title != null ? title : id, latest, homepage,
                        joinParagraphs(description)));
                title = null;
                latest = "";
                homepage = "";
                description.clear();
            } else if (t.matches() && !line.startsWith(" ")) {
                title = t.group(1).strip();
                latest = t.group(2).strip();
                homepage = t.group(3).strip();
                description.clear();
            } else if (title != null) {
                description.add(line.strip());
            }
        }
        return result;
    }

    /** Joins wrapped lines into paragraphs; blank lines separate paragraphs. */
    private static String joinParagraphs(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        boolean paragraphBreak = false;
        for (String line : lines) {
            if (line.isEmpty()) {
                paragraphBreak = true;
            } else {
                if (!sb.isEmpty()) {
                    sb.append(paragraphBreak ? "\n\n" : " ");
                }
                sb.append(line);
                paragraphBreak = false;
            }
        }
        return sb.toString();
    }

    /** Parses {@code sdk current} into candidate id -> version. */
    public static Map<String, String> parseCurrent(String output) {
        Map<String, String> result = new LinkedHashMap<>();
        boolean started = false;
        for (String line : lines(output)) {
            // Header is "Current default versions:" (older SDKMAN) or "Default versions" (5.24+).
            if (line.toLowerCase(Locale.ROOT).contains("versions")) {
                started = true;
                continue;
            }
            if (!started || line.isBlank()) {
                continue;
            }
            Matcher m = CURRENT_LINE.matcher(line);
            if (m.matches()) {
                result.put(m.group(1), m.group(2));
            }
        }
        return result;
    }

    /** Parses {@code sdk list <candidate>}; handles both the table (Java) and the grid layout. */
    public static List<CandidateVersion> parseVersions(String output) {
        List<String> body = body(output);
        boolean table = body.stream().anyMatch(l -> l.contains("|"));
        return table ? parseTable(body) : parseGrid(body);
    }

    /** Lines between the header banner and the legend banner. */
    private static List<String> body(String output) {
        List<String> all = lines(output);
        int separators = 0;
        List<String> body = new ArrayList<>();
        for (String line : all) {
            if (line.startsWith("====")) {
                separators++;
                if (separators >= 3) {
                    break;
                }
                continue;
            }
            if (separators == 2) {
                body.add(line);
            }
        }
        return body;
    }

    /**
     * The grid is filled column by column (newest first, reading down), so collect the
     * entries per column and then concatenate the columns.
     */
    private static List<CandidateVersion> parseGrid(List<String> body) {
        List<List<CandidateVersion>> columns = new ArrayList<>();
        for (String line : body) {
            int column = 0;
            boolean current = false, installed = false, local = false;
            for (String tok : line.trim().split("\\s+")) {
                switch (tok) {
                    case "" -> { }
                    case ">" -> current = true;
                    case "*" -> installed = true;
                    case "+" -> local = true;
                    default -> {
                        while (columns.size() <= column) {
                            columns.add(new ArrayList<>());
                        }
                        columns.get(column++).add(new CandidateVersion("", tok, tok,
                                installed || local || current, current, local));
                        current = installed = local = false;
                    }
                }
            }
        }
        List<CandidateVersion> result = new ArrayList<>();
        columns.forEach(result::addAll);
        return result;
    }

    private static List<CandidateVersion> parseTable(List<String> body) {
        List<CandidateVersion> result = new ArrayList<>();
        String vendor = "";
        for (String line : body) {
            if (!line.contains("|") || line.startsWith("----")) {
                continue;
            }
            String[] cols = line.split("\\|", -1);
            if (cols.length < 4) {
                continue;
            }
            String first = cols[0].strip();
            if (first.equalsIgnoreCase("Vendor")) {
                continue; // header
            }
            if (!first.isEmpty()) {
                vendor = first;
            }
            String identifier = cols[cols.length - 1].strip();
            String version = cols[2].strip();
            if (identifier.isEmpty()) {
                continue;
            }
            // Middle columns: "Use" (markers > * +) and, in older SDKMAN versions, "Status".
            boolean current = false, installed = false, local = false;
            for (int i = 1; i < cols.length - 1; i++) {
                if (i == 2) {
                    continue;
                }
                String c = cols[i].strip().toLowerCase(Locale.ROOT);
                if (c.contains(">")) current = true;
                if (c.contains("*") || c.equals("installed")) installed = true;
                if (c.contains("+") || c.contains("local only")) local = true;
            }
            result.add(new CandidateVersion(vendor, version, identifier,
                    installed || local || current, current, local));
        }
        return result;
    }

    private static List<String> lines(String output) {
        return stripAnsi(output).lines().toList();
    }
}
