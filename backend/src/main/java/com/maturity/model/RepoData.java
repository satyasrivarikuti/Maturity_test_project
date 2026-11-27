package com.maturity.model;

import java.time.Instant;
import java.util.List;

/** Raw facts collected from the GitHub REST API. */
public record RepoData(
        String fullName, String description, String htmlUrl, String language,
        int stars, int forks, int watchers,
        boolean archived, boolean disabled,
        String licenseId,                 // SPDX id, "NOASSERTION" for custom, null if none
        Instant createdAt, Instant lastCommitAt,
        List<Contributor> contributors,   // all-time, bots removed
        boolean contributorsTruncated,
        List<Contributor> recentAuthors,  // non-merge commits in the last 90 days, bots removed
        int commits90d, boolean commitsTruncated,
        List<WeekCount> weeklyCommits,
        List<Release> releases,           // published, stable releases only
        boolean releasesTruncated,
        IssueStats issues,                // null when GitHub search was unavailable
        List<String> warnings) {

    public record Contributor(String login, int contributions) {}
    public record WeekCount(String week, int commits) {}
    public record Release(String tag, Instant publishedAt) {}
    public record MonthCount(String month, int opened, int closed) {}
    public record IssueStats(int openIssues, List<MonthCount> monthly, Double medianDaysToClose) {}
}
