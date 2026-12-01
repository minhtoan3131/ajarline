# Evaluation report m1-cand-rrf-weight-2

## Warnings

None.

Repeat check: NOT_RUN

## Input

| Item | Value |
| --- | --- |
| Dataset revision | 2 |
| Corpus checksum | abc6cfe272e9d14830fd36a2d4e001bb0db9a453e84f91f303beda67acfe0fc2 |
| Cases | 35 |
| Public items | 72 |
| Search entities | 72 |
| Entities ready for meaning search | 72 |
| Model revision | 614241f622f53c4eeff9890bdc4f31cfecc418b3 |
| Source commit | b2ef52d58c68068cee69355b04f408043f78a1e6 |
| Config version | m1-cand-rrf-weight-2 |
| Vocabulary version | 13 |
| Policies | [S0, S1, S2, S3, S4, S5] |
| Split | TUNE |

## Config changes

| Value | Built-in set | This run |
| --- | --- | --- |
| combinedSemanticFloor | 0.775 | 0.8 |
| semanticRrfWeight | 1.0 | 1.5 |
| semanticSimilarityThreshold | 0.78 | 0.82 |

## Scores by family

| Family | Policy | Cases | Excluded | nDCG@10 | Recall@10 | MRR | Unjudged@10 | Order violations | Non-empty on no-result |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| hard-negative | S0 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 1 | 0 | n/a |
| hard-negative | S1 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 11 | 0 | n/a |
| hard-negative | S2 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 16 | 0 | n/a |
| hard-negative | S3 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 16 | 0 | n/a |
| hard-negative | S4 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 16 | 0 | n/a |
| hard-negative | S5 | 2 | 0 | 1.0000 | 1.0000 | 1.0000 | 16 | 0 | n/a |
| exact | S0 | 4 | 0 | 0.9566 | 1.0000 | 1.0000 | 1 | 0 | n/a |
| exact | S1 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 28 | 0 | n/a |
| exact | S2 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 17 | 0 | n/a |
| exact | S3 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 32 | 0 | n/a |
| exact | S4 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 32 | 0 | n/a |
| exact | S5 | 4 | 0 | 1.0000 | 1.0000 | 1.0000 | 32 | 0 | n/a |
| code-only | S0 | 4 | 0 | 0.4783 | 0.5000 | 0.5313 | 9 | 0 | n/a |
| code-only | S1 | 4 | 0 | 0.9566 | 1.0000 | 1.0000 | 15 | 0 | n/a |
| code-only | S2 | 4 | 0 | 0.9566 | 1.0000 | 1.0000 | 22 | 0 | n/a |
| code-only | S3 | 4 | 0 | 0.9783 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| code-only | S4 | 4 | 0 | 0.9783 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| code-only | S5 | 4 | 0 | 0.9783 | 1.0000 | 1.0000 | 21 | 0 | n/a |
| learning | S0 | 2 | 0 | 0.1822 | 0.2500 | 0.2500 | 5 | 0 | n/a |
| learning | S1 | 2 | 0 | 0.4412 | 0.7500 | 0.6000 | 12 | 0 | n/a |
| learning | S2 | 2 | 0 | 0.7838 | 1.0000 | 0.7500 | 11 | 0 | n/a |
| learning | S3 | 2 | 0 | 0.6137 | 1.0000 | 0.4167 | 11 | 0 | n/a |
| learning | S4 | 2 | 0 | 0.6137 | 1.0000 | 0.4167 | 11 | 0 | n/a |
| learning | S5 | 2 | 0 | 0.8845 | 1.0000 | 1.0000 | 12 | 0 | n/a |
| time-news | S0 | 3 | 0 | 0.3333 | 0.3333 | 0.3333 | 0 | 0 | n/a |
| time-news | S1 | 3 | 0 | 0.9193 | 1.0000 | 1.0000 | 17 | 0 | n/a |
| time-news | S2 | 3 | 0 | 0.8727 | 1.0000 | 1.0000 | 24 | 1 | n/a |
| time-news | S3 | 3 | 0 | 0.8727 | 1.0000 | 1.0000 | 24 | 1 | n/a |
| time-news | S4 | 3 | 0 | 0.8727 | 1.0000 | 1.0000 | 24 | 1 | n/a |
| time-news | S5 | 3 | 0 | 0.7323 | 1.0000 | 0.7500 | 24 | 0 | n/a |
| viet-english | S0 | 5 | 0 | 0.3965 | 0.3333 | 0.7000 | 9 | 0 | n/a |
| viet-english | S1 | 5 | 0 | 0.9294 | 1.0000 | 1.0000 | 15 | 0 | n/a |
| viet-english | S2 | 5 | 0 | 0.4380 | 0.5000 | 0.5000 | 13 | 0 | n/a |
| viet-english | S3 | 5 | 0 | 0.9272 | 1.0000 | 1.0000 | 15 | 0 | n/a |
| viet-english | S4 | 5 | 0 | 0.9272 | 1.0000 | 1.0000 | 15 | 0 | n/a |
| viet-english | S5 | 5 | 0 | 0.9272 | 1.0000 | 1.0000 | 15 | 0 | n/a |
| diacritics | S0 | 3 | 0 | 0.0000 | 0.0000 | 0.0000 | 0 | 0 | n/a |
| diacritics | S1 | 3 | 0 | 0.7951 | 1.0000 | 0.8333 | 26 | 0 | n/a |
| diacritics | S2 | 3 | 0 | 0.6667 | 0.6667 | 0.6667 | 10 | 0 | n/a |
| diacritics | S3 | 3 | 0 | 0.8521 | 0.8333 | 1.0000 | 27 | 0 | n/a |
| diacritics | S4 | 3 | 0 | 0.8521 | 0.8333 | 1.0000 | 27 | 0 | n/a |
| diacritics | S5 | 3 | 0 | 0.8521 | 0.8333 | 1.0000 | 27 | 0 | n/a |
| natural | S0 | 3 | 0 | 0.3269 | 0.1667 | 0.6667 | 0 | 0 | n/a |
| natural | S1 | 3 | 0 | 0.7314 | 0.6667 | 0.8333 | 20 | 0 | n/a |
| natural | S2 | 3 | 0 | 0.8828 | 1.0000 | 1.0000 | 17 | 0 | n/a |
| natural | S3 | 3 | 0 | 0.8358 | 1.0000 | 1.0000 | 18 | 0 | n/a |
| natural | S4 | 3 | 0 | 0.8503 | 1.0000 | 1.0000 | 18 | 0 | n/a |
| natural | S5 | 3 | 0 | 0.8503 | 1.0000 | 1.0000 | 18 | 0 | n/a |
| filtered | S0 | 3 | 0 | 0.8978 | 1.0000 | 0.8333 | 2 | 0 | n/a |
| filtered | S1 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| filtered | S2 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 4 | 0 | n/a |
| filtered | S3 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| filtered | S4 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| filtered | S5 | 3 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| no-result | S0 | 2 | 0 | n/a | n/a | n/a | 0 | 0 | 0.0000 |
| no-result | S1 | 2 | 0 | n/a | n/a | n/a | 3 | 0 | 0.5000 |
| no-result | S2 | 2 | 0 | n/a | n/a | n/a | 1 | 0 | 0.5000 |
| no-result | S3 | 2 | 0 | n/a | n/a | n/a | 4 | 0 | 0.5000 |
| no-result | S4 | 2 | 0 | n/a | n/a | n/a | 4 | 0 | 0.5000 |
| no-result | S5 | 2 | 0 | n/a | n/a | n/a | 4 | 0 | 0.5000 |
| broad-series | S0 | 1 | 0 | 0.0000 | 0.0000 | 0.0000 | 3 | 0 | n/a |
| broad-series | S1 | 1 | 0 | 0.0000 | 0.0000 | 0.0000 | 10 | 0 | n/a |
| broad-series | S2 | 1 | 0 | 0.3357 | 1.0000 | 0.5000 | 9 | 0 | n/a |
| broad-series | S3 | 1 | 0 | 0.1602 | 1.0000 | 0.1111 | 9 | 0 | n/a |
| broad-series | S4 | 1 | 0 | 0.1602 | 1.0000 | 0.1111 | 9 | 0 | n/a |
| broad-series | S5 | 1 | 0 | 0.1602 | 1.0000 | 0.1111 | 9 | 0 | n/a |
| medium-module | S0 | 1 | 0 | 0.2021 | 0.0000 | 1.0000 | 0 | 0 | n/a |
| medium-module | S1 | 1 | 0 | 0.6824 | 1.0000 | 1.0000 | 5 | 0 | n/a |
| medium-module | S2 | 1 | 0 | 0.7699 | 1.0000 | 1.0000 | 5 | 0 | n/a |
| medium-module | S3 | 1 | 0 | 0.7699 | 1.0000 | 1.0000 | 5 | 0 | n/a |
| medium-module | S4 | 1 | 0 | 0.7699 | 1.0000 | 1.0000 | 5 | 0 | n/a |
| medium-module | S5 | 1 | 0 | 0.7699 | 1.0000 | 1.0000 | 5 | 0 | n/a |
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
| all | S0 | 35 | 0 | 0.5087 | 0.5051 | 0.6250 | 31 | 0 | 0.0000 |
| all | S1 | 35 | 0 | 0.8599 | 0.9242 | 0.9152 | 183 | 0 | 0.5000 |
| all | S2 | 35 | 0 | 0.8046 | 0.8939 | 0.8485 | 166 | 1 | 0.5000 |
| all | S3 | 35 | 0 | 0.8906 | 0.9848 | 0.9377 | 206 | 1 | 0.5000 |
| all | S4 | 35 | 0 | 0.8919 | 0.9848 | 0.9377 | 206 | 1 | 0.5000 |
| all | S5 | 35 | 0 | 0.8955 | 0.9848 | 0.9503 | 207 | 0 | 0.5000 |

## Ordering violations

| Case | Policy | Before | After |
| --- | --- | --- | --- |
| news-latest-gradle | S2 | 40416876-5a9c-4af2-a06c-8e06dab69dee | fa0291a6-6b58-4a3a-ad4e-6625ffdef2d8 |
| news-latest-gradle | S3 | 40416876-5a9c-4af2-a06c-8e06dab69dee | fa0291a6-6b58-4a3a-ad4e-6625ffdef2d8 |
| news-latest-gradle | S4 | 40416876-5a9c-4af2-a06c-8e06dab69dee | fa0291a6-6b58-4a3a-ad4e-6625ffdef2d8 |

## Degraded cases

| Case | Policy | Reason |
| --- | --- | --- |

## Latency

| Policy | Runs | p50 ms | p95 ms |
| --- | --- | --- | --- |
| S0 | 35 | 36.9123 | 112.6100 |
| S1 | 35 | 29.1274 | 108.8830 |
| S2 | 35 | 34.3858 | 67.5109 |
| S3 | 35 | 53.4732 | 94.8782 |
| S4 | 35 | 49.6370 | 92.9501 |
| S5 | 35 | 50.7662 | 83.2483 |

Run at 2026-12-01T17:07:24.668956Z on Mac OS X aarch64, 8 processors, Java 25.0.5.
