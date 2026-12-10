package com.github.bw397.sdk;

/**
 * A piece of software that SDKMAN can manage (e.g. {@code java}, {@code gradle}).
 *
 * @param id     the identifier used on the command line, e.g. {@code java}
 * @param name   human-readable name, e.g. {@code Java}
 * @param latest      latest/default version advertised by {@code sdk list}, may be empty
 * @param homepage    project website, may be empty
 * @param description description from {@code sdk list}, may be empty
 */
public record Candidate(String id, String name, String latest, String homepage, String description) {

    public Candidate(String id, String name, String latest) {
        this(id, name, latest, "", "");
    }
}
