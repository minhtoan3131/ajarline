# Evaluation report m1-uncalibrated-5

The config is uncalibrated. This report is the starting point.

## Warnings

None.

Repeat check: NOT_RUN

## Input

| Item | Value |
| --- | --- |
| Dataset revision | 2 |
| Corpus checksum | abc6cfe272e9d14830fd36a2d4e001bb0db9a453e84f91f303beda67acfe0fc2 |
| Cases | 13 |
| Public items | 72 |
| Search entities | 72 |
| Entities ready for meaning search | 72 |
| Model revision | 614241f622f53c4eeff9890bdc4f31cfecc418b3 |
| Source commit | b2ef52d58c68068cee69355b04f408043f78a1e6 |
| Config version | m1-uncalibrated-5 |
| Vocabulary version | 13 |
| Policies | [S0, S1, S2, S3, S4, S5] |
| Split | HOLDOUT |

## Config changes

| Value | Built-in set | This run |
| --- | --- | --- |

## Scores by family

| Family | Policy | Cases | Excluded | nDCG@10 | Recall@10 | MRR | Unjudged@10 | Order violations | Non-empty on no-result |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| hard-negative | S0 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| hard-negative | S1 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 5 | 0 | n/a |
| hard-negative | S2 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| hard-negative | S3 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| hard-negative | S4 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| hard-negative | S5 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| exact | S0 | 2 | 0 | 0.9395 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| exact | S1 | 2 | 0 | 0.9395 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| exact | S2 | 2 | 0 | 0.9395 | 1.0000 | 1.0000 | 11 | 0 | n/a |
| exact | S3 | 2 | 0 | 0.9395 | 1.0000 | 1.0000 | 13 | 0 | n/a |
| exact | S4 | 2 | 0 | 0.9395 | 1.0000 | 1.0000 | 13 | 0 | n/a |
| exact | S5 | 2 | 0 | 0.9395 | 1.0000 | 1.0000 | 13 | 0 | n/a |
| code-only | S0 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| code-only | S1 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| code-only | S2 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 9 | 0 | n/a |
| code-only | S3 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 9 | 0 | n/a |
| code-only | S4 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 9 | 0 | n/a |
| code-only | S5 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 9 | 0 | n/a |
| learning | S0 | 1 | 0 | 0.8382 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| learning | S1 | 1 | 0 | 0.7504 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| learning | S2 | 1 | 0 | 0.8382 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| learning | S3 | 1 | 0 | 0.7808 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| learning | S4 | 1 | 0 | 0.7808 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| learning | S5 | 1 | 0 | 0.7808 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| time-news | S0 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 1 | n/a |
| time-news | S1 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 8 | 0 | n/a |
| time-news | S2 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 8 | 1 | n/a |
| time-news | S3 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 8 | 1 | n/a |
| time-news | S4 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 8 | 1 | n/a |
| time-news | S5 | 1 | 0 | 0.6934 | 1.0000 | 0.5000 | 8 | 0 | n/a |
| viet-english | S0 | 1 | 0 | 0.8893 | 1.0000 | 1.0000 | 1 | 0 | n/a |
| viet-english | S1 | 1 | 0 | 0.9608 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| viet-english | S2 | 1 | 0 | 0.9777 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| viet-english | S3 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| viet-english | S4 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| viet-english | S5 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 6 | 0 | n/a |
| diacritics | S0 | 1 | 0 | 0.0000 | 0.0000 | 0.0000 | 0 | 0 | n/a |
| diacritics | S1 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 9 | 0 | n/a |
| diacritics | S2 | 1 | 0 | 0.3869 | 1.0000 | 0.2000 | 9 | 0 | n/a |
| diacritics | S3 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 9 | 0 | n/a |
| diacritics | S4 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 9 | 0 | n/a |
| diacritics | S5 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 9 | 0 | n/a |
| natural | S0 | 1 | 0 | 0.0000 | 0.0000 | 0.0000 | 10 | 0 | n/a |
| natural | S1 | 1 | 0 | 0.1738 | 0.0000 | 0.5000 | 9 | 0 | n/a |
| natural | S2 | 1 | 0 | 0.3574 | 1.0000 | 0.2500 | 8 | 0 | n/a |
| natural | S3 | 1 | 0 | 0.2754 | 0.0000 | 1.0000 | 9 | 0 | n/a |
| natural | S4 | 1 | 0 | 0.5142 | 1.0000 | 1.0000 | 8 | 0 | n/a |
| natural | S5 | 1 | 0 | 0.5142 | 1.0000 | 1.0000 | 8 | 0 | n/a |
| filtered | S0 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| filtered | S1 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| filtered | S2 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| filtered | S3 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| filtered | S4 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| filtered | S5 | 1 | 0 | 1.0000 | 1.0000 | 1.0000 | 0 | 0 | n/a |
| no-result | S0 | 1 | 0 | n/a | n/a | n/a | 0 | 0 | 0.0000 |
| no-result | S1 | 1 | 0 | n/a | n/a | n/a | 0 | 0 | 0.0000 |
| no-result | S2 | 1 | 0 | n/a | n/a | n/a | 10 | 0 | 1.0000 |
| no-result | S3 | 1 | 0 | n/a | n/a | n/a | 10 | 0 | 1.0000 |
| no-result | S4 | 1 | 0 | n/a | n/a | n/a | 10 | 0 | 1.0000 |
| no-result | S5 | 1 | 0 | n/a | n/a | n/a | 10 | 0 | 1.0000 |
| broad-series | S0 | 1 | 0 | 0.3825 | 1.0000 | 0.5000 | 9 | 0 | n/a |
| broad-series | S1 | 1 | 0 | 0.4409 | 1.0000 | 0.5000 | 8 | 0 | n/a |
| broad-series | S2 | 1 | 0 | 0.7391 | 1.0000 | 1.0000 | 7 | 0 | n/a |
| broad-series | S3 | 1 | 0 | 0.4433 | 1.0000 | 0.5000 | 8 | 0 | n/a |
| broad-series | S4 | 1 | 0 | 0.4409 | 1.0000 | 0.5000 | 8 | 0 | n/a |
| broad-series | S5 | 1 | 0 | 0.4409 | 1.0000 | 0.5000 | 8 | 0 | n/a |
| medium-module | S0 | 1 | 0 | 0.4314 | 1.0000 | 1.0000 | 5 | 0 | n/a |
| medium-module | S1 | 1 | 0 | 0.3834 | 1.0000 | 0.2500 | 6 | 0 | n/a |
| medium-module | S2 | 1 | 0 | 0.4549 | 1.0000 | 0.5000 | 7 | 0 | n/a |
| medium-module | S3 | 1 | 0 | 0.4918 | 1.0000 | 0.5000 | 6 | 0 | n/a |
| medium-module | S4 | 1 | 0 | 0.4918 | 1.0000 | 0.5000 | 6 | 0 | n/a |
| medium-module | S5 | 1 | 0 | 0.4918 | 1.0000 | 0.5000 | 6 | 0 | n/a |

## Scores over all cases

Do not decide from this table alone. Read the families first.

| Scope | Policy | Cases | Excluded | nDCG@10 | Recall@10 | MRR | Unjudged@10 | Order violations | Non-empty on no-result |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| all | S0 | 13 | 0 | 0.7017 | 0.8333 | 0.7917 | 25 | 1 | 0.0000 |
| all | S1 | 13 | 0 | 0.7990 | 0.9167 | 0.8542 | 64 | 0 | 0.0000 |
| all | S2 | 13 | 0 | 0.8028 | 1.0000 | 0.8292 | 88 | 1 | 1.0000 |
| all | S3 | 13 | 0 | 0.8225 | 0.9167 | 0.9167 | 91 | 1 | 1.0000 |
| all | S4 | 13 | 0 | 0.8422 | 1.0000 | 0.9167 | 90 | 1 | 1.0000 |
| all | S5 | 13 | 0 | 0.8167 | 1.0000 | 0.8750 | 90 | 0 | 1.0000 |

## Ordering violations

| Case | Policy | Before | After |
| --- | --- | --- | --- |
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
| S0 | 13 | 39.9828 | 146.9101 |
| S1 | 13 | 23.1675 | 88.3304 |
| S2 | 13 | 39.0864 | 55.8557 |
| S3 | 13 | 56.6818 | 132.9188 |
| S4 | 13 | 57.2814 | 121.5033 |
| S5 | 13 | 49.1409 | 76.9011 |

Run at 2026-12-01T16:19:26.993974Z on Mac OS X aarch64, 8 processors, Java 25.0.5.
