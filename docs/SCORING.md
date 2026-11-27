# Scoring method

## Weights (100 points)
| Category | Points | Rules |
|---|---|---|
| Maintenance activity | 25 | Commits in 90 days: 200+ =15, 80+ =13, 30+ =10, 10+ =6, 1+ =3. Last commit within 7/30/90/180 days = 10/8/5/2 |
| Maintainer distribution | 20 | Top contributor share <=20/35/50/70/85% = 10/8/5/3/1. Bus factor 6+/4+/3/2/1 = 10/8/6/4/1 |
| Release consistency | 20 | Latest release within 90/180/365 days = 8/6/3. Releases in 12 months 6+/4+/2+/1 = 6/5/3/1. Interval variation <=0.5/0.9/1.3/higher = 6/4/2/1 (0 if none in 12 months) |
| Issue health | 15 | Closed/opened >=0.9/0.7/0.5/0.3/lower = 10/8/5/3/1 (0 if none closed). Median days to close <=7/30/90/higher = 5/4/2/1 |
| Community | 10 | Human contributors 200+/100+/40+/15+/5+/2+ = 10/9/7/5/3/1 |
| Popularity | 5 | Stars 10k+/2k+/500+/50+ = 3/2.5/1.5/0.5. Forks 1000+/300+/50+/10+ = 2/1.5/1/0.5 |
| License | 5 | Apache-2.0, MIT, BSD, ISC = 5. Other recognised = 4. GPL/AGPL = 3. Custom = 2. None = 0 |

## Definitions
- **Bus factor:** the fewest people who together made at least 50% of commits/contributions.
- **Concentration basis:** non-merge commits in the last 90 days if there are at least 20 from
  human authors, otherwise all-time contributions.
- **Interval variation:** standard deviation / mean of the days between the latest 20 stable releases.
- **Unavailable issue data:** the category is excluded and the score rescaled. The report says it is partial.

## Risk rules (applied after the weighted score)
| Condition | Maximum score |
|---|---|
| Archived or disabled | 30 |
| No commits for over 365 days | 40 |
| No license detected | 49 |
| Bus factor 1 and top share at least 70% | 74 |

## Classification
75-100 Highly Mature (suitable for production) · 50-74 Moderately Mature (adopt with caution) ·
0-49 Immature (not recommended)

## Popularity comparison
Popularity score = min(100, 20 x log10(stars + 1)). A gap of 20 or more against the maturity
score is flagged. It is a display comparison, not a statistical test.

## Limitations (include these in your report)
- Weights and thresholds are design judgements and have **not been empirically validated**.
  A good next step is to score a set of known healthy and abandoned projects and tune them.
- Contributors: at most 500 are read. Recent commits: at most 1,000. Releases: newest 100,
  so counts for very frequent releasers can be lower bounds.
- Bot detection uses account type and name suffixes; some automation accounts may be missed.
- Only GitHub Releases count. Tag-only or externally published releases are not seen.
- Cadence variation can look irregular for projects maintaining several release branches.
- Median close time uses a sample of up to 100 recently closed issues (search relevance order).
- Projects tracking issues or merging code outside GitHub will be misjudged.
- A high score is not a security audit.
