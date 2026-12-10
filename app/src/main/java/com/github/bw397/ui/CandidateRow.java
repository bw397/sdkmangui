package com.github.bw397.ui;

import com.github.bw397.sdk.Candidate;

import java.util.List;

/** One row of the main window: a candidate plus its local state. */
public record CandidateRow(Candidate candidate, String current, List<String> installed, String projectVersion) {

    public boolean isInstalled() {
        return !installed.isEmpty();
    }

    /** The version pinned in the project's .sdkmanrc, flagged when it isn't installed. */
    public String projectDisplay() {
        if (projectVersion == null) {
            return "";
        }
        return installed.contains(projectVersion) ? projectVersion : projectVersion + " (not installed)";
    }

    public String currentDisplay() {
        if (current != null && !current.isBlank()) {
            return current;
        }
        return isInstalled() ? "(no default set)" : "Not installed";
    }
}
