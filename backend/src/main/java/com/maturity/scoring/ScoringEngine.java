package com.maturity.scoring;

import com.maturity.model.RepoData;
import com.maturity.model.Report;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * Deterministic, rule-based scoring (0-100). Has no framework dependencies.
 *
 * Weights: Activity 25, Maintainer distribution 20, Releases 20,
 * Issue health 15, Community 10, Popularity 5, License 5.
 * The weights and thresholds are design choices; see docs/SCORING.md.
 */
public class ScoringEngine {

    public static final int HIGH = 75;
    public static final int MODERATE = 50;
    private static final int MIN_RECENT_COMMITS = 20;

    public Report evaluate(RepoData d, Instant now) {
        List<String> risks = new ArrayList<>();
        List<String> strengths = new ArrayList<>();

        // ----- Maintainer concentration -----
        int recentTotal = total(d.recentAuthors());
        boolean useRecent = recentTotal >= MIN_RECENT_COMMITS;
        List<RepoData.Contributor> basis = useRecent ? d.recentAuthors() : d.contributors();
        double topShare = topShare(basis);
        int busFactor = busFactor(basis);
        String basisText = useRecent ? "commits in the last 90 days" : "all-time contributions";
        boolean haveAuthors = total(basis) > 0;

        // ----- Activity -----
        Long sinceCommit = daysBetween(d.lastCommitAt(), now);
        double commitPts = tier(d.commits90d(), new int[]{200, 80, 30, 10, 1}, new double[]{15, 13, 10, 6, 3});
        double freshPts = sinceCommit == null ? 0
                : sinceCommit <= 7 ? 10 : sinceCommit <= 30 ? 8 : sinceCommit <= 90 ? 5 : sinceCommit <= 180 ? 2 : 0;
        Report.Category activity = category("activity", "Maintenance activity", commitPts + freshPts, 25,
                d.commits90d() + (d.commitsTruncated() ? "+" : "") + " commits in the last 90 days: " + fmt(commitPts) + "/15",
                (sinceCommit == null ? "No commit found" : "Last commit " + sinceCommit + " day(s) ago") + ": " + fmt(freshPts) + "/10");

        // ----- Maintainer distribution -----
        double sharePts = !haveAuthors ? 0
                : topShare <= 0.20 ? 10 : topShare <= 0.35 ? 8 : topShare <= 0.50 ? 5 : topShare <= 0.70 ? 3 : topShare <= 0.85 ? 1 : 0;
        double busPts = !haveAuthors ? 0 : tier(busFactor, new int[]{6, 4, 3, 2, 1}, new double[]{10, 8, 6, 4, 1});
        Report.Category maintainers = category("maintainers", "Maintainer distribution", sharePts + busPts, 20,
                haveAuthors ? "Top contributor wrote " + pct(topShare) + " of " + basisText + ": " + fmt(sharePts) + "/10"
                            : "No human contributor data: 0/10",
                "Bus factor " + busFactor + " (people covering 50% of the work): " + fmt(busPts) + "/10");

        // ----- Releases -----
        List<Instant> dates = d.releases().stream().map(RepoData.Release::publishedAt)
                .filter(Objects::nonNull).sorted().toList();
        Long sinceRelease = dates.isEmpty() ? null : daysBetween(dates.get(dates.size() - 1), now);
        int lastYear = (int) dates.stream().filter(t -> t.isAfter(now.minus(Duration.ofDays(365)))).count();
        // Cadence uses the 20 most recent releases so old history does not dominate.
        List<Instant> window = dates.subList(Math.max(0, dates.size() - 20), dates.size());
        List<Double> gaps = new ArrayList<>();
        for (int i = 1; i < window.size(); i++) {
            gaps.add(Duration.between(window.get(i - 1), window.get(i)).toSeconds() / 86400.0);
        }
        Double medianGap = gaps.isEmpty() ? null : median(gaps);
        Double variation = gaps.size() < 3 ? null : variation(gaps);
        double recencyPts = sinceRelease == null ? 0
                : sinceRelease <= 90 ? 8 : sinceRelease <= 180 ? 6 : sinceRelease <= 365 ? 3 : 0;
        double freqPts = tier(lastYear, new int[]{6, 4, 2, 1}, new double[]{6, 5, 3, 1});
        // Regularity only counts while the project is still releasing.
        double regularPts = variation == null || lastYear == 0 ? 0
                : variation <= 0.5 ? 6 : variation <= 0.9 ? 4 : variation <= 1.3 ? 2 : 1;
        Report.Category releases = category("releases", "Release consistency", recencyPts + freqPts + regularPts, 20,
                (sinceRelease == null ? "No stable GitHub release" : "Latest release " + sinceRelease + " day(s) ago") + ": " + fmt(recencyPts) + "/8",
                lastYear + (d.releasesTruncated() && lastYear == dates.size() ? "+" : "") + " release(s) in the last 12 months: " + fmt(freqPts) + "/6",
                (variation == null ? "Not enough releases to judge regularity"
                        : "Interval variation " + String.format(Locale.ROOT, "%.2f", variation) + " (lower is steadier)") + ": " + fmt(regularPts) + "/6");

        // ----- Issue health -----
        Double closeRatio = null;
        Report.Category issues;
        if (d.issues() == null) {
            issues = new Report.Category("issues", "Issue health", 0, 15, false,
                    List.of("Issue data unavailable; the score is rescaled over the other categories"));
        } else {
            int opened = d.issues().monthly().stream().mapToInt(RepoData.MonthCount::opened).sum();
            int closed = d.issues().monthly().stream().mapToInt(RepoData.MonthCount::closed).sum();
            if (opened > 0) closeRatio = (double) closed / opened;
            Double med = d.issues().medianDaysToClose();
            if (opened == 0 && closed == 0) {
                issues = new Report.Category("issues", "Issue health", 0, 15, false,
                        List.of("No recent issue activity (issues may be disabled or tracked elsewhere); not scored"));
            } else {
                double ratio = closeRatio == null ? 1.0 : closeRatio;
                double ratioPts = ratio >= 0.9 ? 10 : ratio >= 0.7 ? 8 : ratio >= 0.5 ? 5 : ratio >= 0.3 ? 3 : 1;
                if (closed == 0) ratioPts = 0;
                double speedPts = med == null ? 0 : med <= 7 ? 5 : med <= 30 ? 4 : med <= 90 ? 2 : 1;
                issues = category("issues", "Issue health", ratioPts + speedPts, 15,
                        closed + " closed vs " + opened + " opened in the period: " + fmt(ratioPts) + "/10",
                        (med == null ? "No closed issues to time" : "Median time to close " + String.format(Locale.ROOT, "%.1f", med) + " days (sample)") + ": " + fmt(speedPts) + "/5");
            }
        }

        // ----- Community, popularity, license -----
        int people = d.contributors().size();
        double communityPts = tier(people, new int[]{200, 100, 40, 15, 5, 2}, new double[]{10, 9, 7, 5, 3, 1});
        Report.Category community = category("community", "Community size", communityPts, 10,
                people + (d.contributorsTruncated() ? "+" : "") + " human contributors: " + fmt(communityPts) + "/10");

        double starPts = tier(d.stars(), new int[]{10000, 2000, 500, 50}, new double[]{3, 2.5, 1.5, 0.5});
        double forkPts = tier(d.forks(), new int[]{1000, 300, 50, 10}, new double[]{2, 1.5, 1, 0.5});
        Report.Category popularityCat = category("popularity", "Popularity (stars and forks)", starPts + forkPts, 5,
                d.stars() + " stars: " + fmt(starPts) + "/3",
                d.forks() + " forks: " + fmt(forkPts) + "/2");

        String lic = d.licenseId();
        double licPts;
        String licText;
        if (lic == null || lic.isBlank()) {
            licPts = 0; licText = "No license detected";
        } else if (lic.equals("NOASSERTION")) {
            licPts = 2; licText = "Custom or unrecognised license; legal review needed";
        } else if (Set.of("Apache-2.0", "MIT", "BSD-2-Clause", "BSD-3-Clause", "ISC").contains(lic)) {
            licPts = 5; licText = "Permissive license " + lic;
        } else if (lic.startsWith("GPL") || lic.startsWith("AGPL")) {
            licPts = 3; licText = "Strong copyleft license " + lic + "; check obligations";
        } else {
            licPts = 4; licText = "License " + lic;
        }
        Report.Category license = category("license", "License", licPts, 5, licText + ": " + fmt(licPts) + "/5");

        List<Report.Category> categories = List.of(activity, maintainers, releases, issues, community, popularityCat, license);

        double earned = categories.stream().filter(Report.Category::available).mapToDouble(Report.Category::earned).sum();
        int possible = categories.stream().filter(Report.Category::available).mapToInt(Report.Category::max).sum();
        int raw = (int) Math.round(earned * 100.0 / possible);

        // ----- Risk rules: critical problems cap the score, however popular the project is -----
        int cap = 100;
        if (d.archived() || d.disabled()) {
            cap = Math.min(cap, 30);
            risks.add("Repository is archived or disabled: no further maintenance should be expected (score capped at 30).");
        }
        if (sinceCommit == null || sinceCommit > 365) {
            cap = Math.min(cap, 40);
            risks.add("No commits for more than a year (score capped at 40).");
        }
        if (lic == null || lic.isBlank()) {
            cap = Math.min(cap, 49);
            risks.add("No license detected: right to use is unclear (score capped at 49).");
        } else if (lic.equals("NOASSERTION")) {
            risks.add("License is not a recognised SPDX license. Have it reviewed before adopting.");
        }
        if (haveAuthors && busFactor <= 1 && topShare >= 0.70) {
            cap = Math.min(cap, HIGH - 1);
            risks.add("Single-maintainer dependency: one person accounts for " + pct(topShare) + " of " + basisText
                    + " (cannot be rated Highly Mature).");
        } else if (haveAuthors && busFactor <= 2) {
            risks.add("Low bus factor (" + busFactor + "): knowledge is concentrated in very few people.");
        }
        if (sinceRelease == null) {
            risks.add("No stable GitHub release found. The project may publish only tags or release elsewhere; verify manually.");
        } else if (sinceRelease > 365) {
            risks.add("No stable release in over a year.");
        }
        if (closeRatio != null && closeRatio < 0.5) risks.add("Issue backlog is growing: fewer than half as many issues are closed as opened.");

        if (activity.earned() >= 20) strengths.add("Actively maintained with frequent, recent commits.");
        if (maintainers.earned() >= 14) strengths.add("Development is spread across several maintainers.");
        if (releases.earned() >= 15) strengths.add("Releases are recent, frequent and reasonably regular.");
        if (issues.available() && issues.earned() >= 11) strengths.add("Issues are being resolved at a healthy rate.");
        if (community.earned() >= 9) strengths.add("Large contributor community.");

        int score = Math.min(raw, cap);
        String classification, recommendation, summary;
        if (score >= HIGH) {
            classification = "Highly Mature";
            recommendation = "Suitable for production adoption";
            summary = "Health signals are strong. Still run your own security and compatibility checks.";
        } else if (score >= MODERATE) {
            classification = "Moderately Mature";
            recommendation = "Adopt with caution";
            summary = "Usable, but review the listed risks and plan a fallback before relying on it.";
        } else {
            classification = "Immature";
            recommendation = "Not recommended";
            summary = "Sustainability signals are too weak for production use at this time.";
        }
        if (!issues.available()) summary += " Issue health was not scored, so treat this result as partial.";

        return new Report(d, score, raw, classification, recommendation, summary, categories,
                new Report.Metrics(topShare, busFactor, basisText, sinceCommit, sinceRelease, lastYear, medianGap, variation, closeRatio),
                risks, strengths, popularity(d, score), now);
    }

    /** What you would conclude from stars alone: log scale, 100 at 100,000 stars. */
    private Report.Popularity popularity(RepoData d, int health) {
        int p = (int) Math.round(Math.min(100, Math.log10(d.stars() + 1) * 20));
        String level = p >= 75 ? "Very popular" : p >= 55 ? "Popular" : p >= 35 ? "Emerging" : "Niche";
        String verdict;
        if (p - health >= 20) verdict = "Popularity overstates health: stars suggest more confidence than the maintenance data supports.";
        else if (health - p >= 20) verdict = "Hidden strength: the project is healthier than its star count suggests.";
        else verdict = "Popularity and health broadly agree.";
        return new Report.Popularity(p, level, verdict);
    }

    static int total(List<RepoData.Contributor> list) {
        return list.stream().mapToInt(RepoData.Contributor::contributions).sum();
    }

    static double topShare(List<RepoData.Contributor> list) {
        int t = total(list);
        return t == 0 ? 0 : (double) list.stream().mapToInt(RepoData.Contributor::contributions).max().orElse(0) / t;
    }

    /** Smallest number of people who together made at least 50% of contributions. */
    static int busFactor(List<RepoData.Contributor> list) {
        int t = total(list);
        if (t == 0) return 0;
        int[] sorted = list.stream().mapToInt(RepoData.Contributor::contributions).sorted().toArray();
        int sum = 0, n = 0;
        for (int i = sorted.length - 1; i >= 0; i--) {
            sum += sorted[i];
            n++;
            if (sum * 2L >= t) break;
        }
        return n;
    }

    private static double median(List<Double> values) {
        List<Double> s = values.stream().sorted().toList();
        int n = s.size();
        return n % 2 == 1 ? s.get(n / 2) : (s.get(n / 2 - 1) + s.get(n / 2)) / 2;
    }

    /** Coefficient of variation = standard deviation / mean. */
    private static double variation(List<Double> values) {
        double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        if (mean == 0) return 0;
        double var = values.stream().mapToDouble(v -> (v - mean) * (v - mean)).average().orElse(0);
        return Math.sqrt(var) / mean;
    }

    private static double tier(int value, int[] minimums, double[] points) {
        for (int i = 0; i < minimums.length; i++) if (value >= minimums[i]) return points[i];
        return 0;
    }

    private static Long daysBetween(Instant from, Instant to) {
        return from == null ? null : Math.max(0, Duration.between(from, to).toDays());
    }

    private static Report.Category category(String key, String name, double earned, int max, String... details) {
        return new Report.Category(key, name, earned, max, true, List.of(details));
    }

    private static String fmt(double v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.valueOf(v);
    }

    private static String pct(double v) {
        return Math.round(v * 100) + "%";
    }
}
