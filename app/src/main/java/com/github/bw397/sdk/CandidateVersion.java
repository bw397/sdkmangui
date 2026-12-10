package com.github.bw397.sdk;

/**
 * One version of a candidate as reported by {@code sdk list <candidate>}.
 *
 * @param vendor     vendor/distribution (only for Java, otherwise empty)
 * @param version    display version
 * @param identifier the identifier to pass to {@code sdk install}
 * @param installed  installed locally
 * @param current    currently in use (the default)
 * @param localOnly  a local version registered with {@code sdk install x y /path}
 */
public record CandidateVersion(String vendor, String version, String identifier,
                               boolean installed, boolean current, boolean localOnly) {
}
