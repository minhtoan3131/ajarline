# Evaluation report m1-cand-accepted-3

## Warnings

None.

Repeat check: NOT_RUN

## Input

| Item | Value |
| --- | --- |
| Dataset revision | 2 |
| Corpus checksum | abc6cfe272e9d14830fd36a2d4e001bb0db9a453e84f91f303beda67acfe0fc2 |
| Cases | 48 |
| Public items | 72 |
| Search entities | 72 |
| Entities ready for meaning search | 72 |
| Model revision | 614241f622f53c4eeff9890bdc4f31cfecc418b3 |
| Source commit | b2ef52d58c68068cee69355b04f408043f78a1e6 |
| Config version | m1-cand-accepted-3 |
| Vocabulary version | 13 |
| Policies | [S0, S1, S2, S3, S4, S5] |
| Split | ALL |

## Config changes

| Value | Built-in set | This run |
| --- | --- | --- |
| combinedSemanticFloor | 0.775 | 0.8 |
| rrfK | 60 | 30 |
| semanticSimilarityThreshold | 0.78 | 0.82 |

## Scores by family

| Family | Policy | Cases | Excluded | nDCG@10 | Recall@10 | MRR | Unjudged@10 | Order violations | Non-empty on no-result |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| hard-negative | S0 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 1 | 0 | n/a |
| hard-negative | S1 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 16 | 0 | n/a |
| hard-negative | S2 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 20 | 0 | n/a |
| hard-negative | S3 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 22 | 0 | n/a |
| hard-negative | S4 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 22 | 0 | n/a |
| hard-negative | S5 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 22 | 0 | n/a |
| exact | S0 | 6 | 0 | 0.9509 | 1.0000 | 1.0000 | 1 | 0 | n/a |
| exact | S1 | 6 | 0 | 0.9798 | 1.0000 | 1.0000 | 35 | 0 | n/a |
| exact | S2 | 6 | 0 | 0.9509 | 1.0000 | 1.0000 | 17 | 0 | n/a |
| exact | S3 | 6 | 0 | 0.9798 | 1.0000 | 1.0000 | 39 | 0 | n/a |
| exact | S4 | 6 | 0 | 0.9798 | 1.0000 | 1.0000 | 39 | 0 | n/a |
| exact | S5 | 6 | 0 | 0.9798 | 1.0000 | 1.0000 | 39 | 0 | n/a |
| code-only | S0 | 5 | 0 | 0.5826 | 0.6000 | 0.6250 | 9 | 0 | n/a |
| code-only | S1 | 5 | 0 | 0.9652 | 1.0000 | 1.0000 | 15 | 0 | n/a |
| code-only | S2 | 5 | 0 | 0.9652 | 1.0000 | 1.0000 | 22 | 0 | n/a |
| code-only | S3 | 5 | 0 | 0.9836 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| code-only | S4 | 5 | 0 | 0.9836 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| code-only | S5 | 5 | 0 | 0.9836 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| learning | S0 | 3 | 0 | 0.4009 | 0.5000 | 0.5000 | 5 | 0 | n/a |
| learning | S1 | 3 | 0 | 0.5443 | 0.8333 | 0.7333 | 18 | 0 | n/a |
| learning | S2 | 3 | 0 | 0.8020 | 1.0000 | 0.8333 | 17 | 0 | n/a |
| learning | S3 | 3 | 0 | 0.6301 | 1.0000 | 0.5833 | 17 | 0 | n/a |
| learning | S4 | 3 | 0 | 0.6301 | 1.0000 | 0.5833 | 17 | 0 | n/a |
| learning | S5 | 3 | 0 | 0.8464 | 1.0000 | 1.0000 | 17 | 0 | n/a |
| time-news | S0 | 4 | 0 | 0.5000 | 0.5000 | 0.5000 | 0 | 1 | n/a |
| time-news | S1 | 4 | 0 | 0.9395 | 1.0000 | 1.0000 | 25 | 0 | n/a |
| time-news | S2 | 4 | 0 | 0.9045 | 1.0000 | 1.0000 | 32 | 2 | n/a |
| time-news | S3 | 4 | 0 | 0.9045 | 1.0000 | 1.0000 | 32 | 2 | n/a |
| time-news | S4 | 4 | 0 | 0.9045 | 1.0000 | 1.0000 | 32 | 2 | n/a |
| time-news | S5 | 4 | 0 | 0.8631 | 1.0000 | 0.8750 | 32 | 0 | n/a |
| viet-english | S0 | 6 | 0 | 0.4786 | 0.4444 | 0.7500 | 10 | 0 | n/a |
| viet-english | S1 | 6 | 0 | 0.9347 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| viet-english | S2 | 6 | 0 | 0.5193 | 0.5833 | 0.5833 | 13 | 0 | n/a |
| viet-english | S3 | 6 | 0 | 0.9489 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| viet-english | S4 | 6 | 0 | 0.9489 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| viet-english | S5 | 6 | 0 | 0.9489 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| diacritics | S0 | 4 | 0 | 0.0000 | 0.0000 | 0.0000 | 0 | 0 | n/a |
| diacritics | S1 | 4 | 0 | 0.8463 | 1.0000 | 0.8750 | 35 | 0 | n/a |
| diacritics | S2 | 4 | 0 | 0.5000 | 0.5000 | 0.5000 | 12 | 0 | n/a |
| diacritics | S3 | 4 | 0 | 0.8891 | 0.8750 | 1.0000 | 36 | 0 | n/a |
| diacritics | S4 | 4 | 0 | 0.8891 | 0.8750 | 1.0000 | 36 | 0 | n/a |
| diacritics | S5 | 4 | 0 | 0.8891 | 0.8750 | 1.0000 | 36 | 0 | n/a |
| natural | S0 | 4 | 0 | 0.2452 | 0.1250 | 0.5000 | 10 | 0 | n/a |
| natural | S1 | 4 | 0 | 0.5920 | 0.5000 | 0.7500 | 29 | 0 | n/a |
| natural | S2 | 4 | 0 | 0.7515 | 1.0000 | 0.8125 | 25 | 0 | n/a |
| natural | S3 | 4 | 0 | 0.6913 | 0.7500 | 1.0000 | 27 | 0 | n/a |
| natural | S4 | 4 | 0 | 0.6913 | 0.7500 | 1.0000 | 27 | 0 | n/a |
| natural | S5 | 4 | 0 | 0.6913 | 0.7500 | 1.0000 | 27 | 0 | n/a |
| filtered | S0 | 4 | 0 | 0.9234 | 1.0000 | 0.8750 | 2 | 0 | n/a |
| filtered | S1 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| filtered | S2 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 4 | 0 | n/a |
| filtered | S3 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| filtered | S4 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| filtered | S5 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| no-result | S0 | 3 | 0 | n/a | n/a | n/a | 0 | 0 | 0.0000 |
| no-result | S1 | 3 | 0 | n/a | n/a | n/a | 3 | 0 | 0.3333 |
| no-result | S2 | 3 | 0 | n/a | n/a | n/a | 11 | 0 | 0.6667 |
| no-result | S3 | 3 | 0 | n/a | n/a | n/a | 14 | 0 | 0.6667 |
| no-result | S4 | 3 | 0 | n/a | n/a | n/a | 14 | 0 | 0.6667 |
| no-result | S5 | 3 | 0 | n/a | n/a | n/a | 14 | 0 | 0.6667 |
| broad-series | S0 | 2 | 0 | 0.1913 | 0.5000 | 0.2500 | 12 | 0 | n/a |
| broad-series | S1 | 2 | 0 | 0.2205 | 0.5000 | 0.2500 | 18 | 0 | n/a |
| broad-series | S2 | 2 | 0 | 0.5374 | 1.0000 | 0.7500 | 16 | 0 | n/a |
| broad-series | S3 | 2 | 0 | 0.3018 | 1.0000 | 0.3056 | 17 | 0 | n/a |
| broad-series | S4 | 2 | 0 | 0.3018 | 1.0000 | 0.3056 | 17 | 0 | n/a |
| broad-series | S5 | 2 | 0 | 0.3018 | 1.0000 | 0.3056 | 17 | 0 | n/a |
| medium-module | S0 | 2 | 0 | 0.3168 | 0.5000 | 1.0000 | 5 | 0 | n/a |
| medium-module | S1 | 2 | 0 | 0.5329 | 1.0000 | 0.6250 | 11 | 0 | n/a |
| medium-module | S2 | 2 | 0 | 0.6124 | 1.0000 | 0.7500 | 12 | 0 | n/a |
| medium-module | S3 | 2 | 0 | 0.6309 | 1.0000 | 0.7500 | 11 | 0 | n/a |
| medium-module | S4 | 2 | 0 | 0.6309 | 1.0000 | 0.7500 | 11 | 0 | n/a |
| medium-module | S5 | 2 | 0 | 0.6309 | 1.0000 | 0.7500 | 11 | 0 | n/a |
| specific-article | S0 | 2 | 0 | 0.9131 | 1.0000 | 1.0000 | 1 | 0 | n/a |
| specific-article | S1 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 14 | 0 | n/a |
| specific-article | S2 | 2 | 0 | 0.7974 | 1.0000 | 0.7500 | 17 | 0 | n/a |
| specific-article | S3 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 17 | 0 | n/a |
| specific-article | S4 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 17 | 0 | n/a |
| specific-article | S5 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 17 | 0 | n/a |

## Scores over all cases

Do not decide from this table alone. Read the families first.

| Scope | Policy | Cases | Excluded | nDCG@10 | Recall@10 | MRR | Unjudged@10 | Order violations | Non-empty on no-result |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| all | S0 | 48 | 0 | 0.5602 | 0.5926 | 0.6694 | 56 | 1 | 0.0000 |
| all | S1 | 48 | 0 | 0.8436 | 0.9222 | 0.8989 | 247 | 0 | 0.3333 |
| all | S2 | 48 | 0 | 0.7905 | 0.9000 | 0.8389 | 218 | 2 | 0.6667 |
| all | S3 | 48 | 0 | 0.8708 | 0.9667 | 0.9302 | 281 | 2 | 0.6667 |
| all | S4 | 48 | 0 | 0.8708 | 0.9667 | 0.9302 | 281 | 2 | 0.6667 |
| all | S5 | 48 | 0 | 0.8815 | 0.9667 | 0.9469 | 281 | 0 | 0.6667 |

## Ordering violations

| Case | Policy | Before | After |
| --- | --- | --- | --- |
| news-latest-gradle | S2 | 40416876-5a9c-4af2-a06c-8e06dab69dee | fa0291a6-6b58-4a3a-ad4e-6625ffdef2d8 |
| news-latest-gradle | S3 | 40416876-5a9c-4af2-a06c-8e06dab69dee | fa0291a6-6b58-4a3a-ad4e-6625ffdef2d8 |
| news-latest-gradle | S4 | 40416876-5a9c-4af2-a06c-8e06dab69dee | fa0291a6-6b58-4a3a-ad4e-6625ffdef2d8 |
| news-pgvector | S0 | 47446637-feb7-4e1a-85fc-33eb06fda343 | 2fb2ea5e-cf8c-43e1-ab5b-518aa92eec2c |
| news-pgvector | S2 | 47446637-feb7-4e1a-85fc-33eb06fda343 | 2fb2ea5e-cf8c-43e1-ab5b-518aa92eec2c |
| news-pgvector | S3 | 47446637-feb7-4e1a-85fc-33eb06fda343 | 2fb2ea5e-cf8c-43e1-ab5b-518aa92eec2c |
| news-pgvector | S4 | 47446637-feb7-4e1a-85fc-33eb06fda343 | 2fb2ea5e-cf8c-43e1-ab5b-518aa92eec2c |

## Degraded cases

| Case | Policy | Reason |
| --- | --- | --- |

## Latency

| Policy | Runs | p50 ms | p95 ms |
| --- | --- | --- | --- |
| S0 | 48 | 34.5801 | 100.7273 |
| S1 | 48 | 23.2748 | 51.6769 |
| S2 | 48 | 34.5010 | 51.5355 |
| S3 | 48 | 48.0452 | 66.3198 |
| S4 | 48 | 48.1014 | 65.2340 |
| S5 | 48 | 47.4961 | 70.5423 |

Run at 2026-12-01T17:20:16.777514Z on Mac OS X aarch64, 8 processors, Java 25.0.5.
