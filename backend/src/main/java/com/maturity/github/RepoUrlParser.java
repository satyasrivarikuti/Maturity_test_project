package com.maturity.github;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Accepts a GitHub URL, an SSH address or "owner/repo". */
public final class RepoUrlParser {

    private static final Pattern PATTERN = Pattern.compile(
            "^(?:(?:https?://)?(?:www\\.)?github\\.com/|git@github\\.com:)?"
            + "([A-Za-z0-9](?:[A-Za-z0-9-]{0,38}))/([A-Za-z0-9._-]{1,100}?)(?:\\.git)?(?:[/?#].*)?$");

    private RepoUrlParser() {}

    public record RepoId(String owner, String name) {}

    public static RepoId parse(String input) {
        if (input != null) {
            Matcher m = PATTERN.matcher(input.trim());
            if (m.matches() && !m.group(2).equals(".") && !m.group(2).equals("..")) {
                return new RepoId(m.group(1), m.group(2));
            }
        }
        throw new IllegalArgumentException("Enter a GitHub repository such as https://github.com/helm/helm or helm/helm");
    }
}
