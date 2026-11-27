package com.maturity.model;

import java.time.Instant;
import java.util.List;

/** Full assessment returned to the dashboard and stored in history. */
public record Report(
        RepoData data,
        int score,
        int rawScore,
        String classification,
        String recommendation,
        String summary,
        List<Category> categories,
        Metrics metrics,
        List<String> risks,
        List<String> strengths,
        Popularity popularity,
        Instant analyzedAt) {

    /** earned/max are points; available=false means the data could not be fetched. */
    public record Category(String key, String name, double earned, int max, boolean available, List<String> details) {}

    public record Metrics(
            double topContributorShare, int busFactor, String concentrationBasis,
            Long daysSinceLastCommit, Long daysSinceLastRelease,
            int releasesLastYear, Double medianReleaseIntervalDays, Double releaseIntervalVariation,
            Double issueCloseRatio) {}

    /** Stars-only view, shown next to the health score to expose popularity bias. */
    public record Popularity(int score, String level, String verdict) {}
}
