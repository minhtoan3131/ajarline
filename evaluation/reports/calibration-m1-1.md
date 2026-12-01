# Calibration M1 — bảng quyết định

Source commit của đợt: `b2ef52d` (không commit code trong đợt, A6). Dataset revision 2, 48 case (TUNE 35, HOLDOUT 13). Corpus checksum `abc6cfe2…0fc2`.

**HOLDOUT đã được chạy một lần ở CAL-0** trên config chưa đổi (`m1-uncalibrated-5`), report ở `cal-0-rev2/holdout`. Đó là nền HOLDOUT cho bước chốt (R2). Từ CAL-1 không chạy HOLDOUT nữa cho tới khi chốt (N5, lời hứa #10).

Nền ban đầu: `cal-0-rev2/tune`.

## Quyết định

### D1 — Ngưỡng Gate semantic (CAL-1) — ACCEPTED (2026-12-01, chủ dự án chấp nhận)

- **Tham số:** `semanticSimilarityThreshold` và `combinedSemanticFloor` (đổi cùng nhau vì floor phải thấp hơn threshold).
- **Giả thuyết:** ngưỡng 0.78 quá lỏng; câu hỏi ngoài chủ đề vẫn qua Gate (`nonEmptyOnNoResult` 1.0 ở S2–S5). Nâng ngưỡng sẽ giảm false positive ở family `no-result`.
- **Giá trị khởi tạo:** 0.78 / 0.775.
- **Candidate đã thử (split TUNE):**

| Candidate | threshold / floor | Kết quả ở S3–S5 | Kết luận |
| --- | --- | --- | --- |
| `m1-cand-semantic-gate-1` | 0.80 / 0.78 | không sửa case no-result nào | REJECTED (không đủ) |
| `m1-cand-semantic-gate-2` | 0.82 / 0.80 | `no-result-kubernetes` thành rỗng; `viet-english-keep-alive` nDCG 0.8885 → 0.9129; không case nào tụt | **ACCEPTED** |
| `m1-cand-semantic-gate-3` | 0.84 / 0.82 | cùng lợi ích như 2; `code-dtest` nDCG 1.0 → 0.8262 (`code-only` −0.0434) | REJECTED (làm tụt) |

- **Số đo trước → sau (candidate 2, tất cả case, S3 / S4 / S5):**
  - nDCG@10: 0.8868 → 0.8875, 0.8867 → 0.8874, 0.8925 → 0.8933.
  - `nonEmptyOnNoResult`: 1.0 → 0.5 ở S2–S5.
  - Unjudged@10 giảm 51 ở S3–S5 (ít kết quả không liên quan hơn).
  - S2 (semantic thuần) tụt: nDCG 0.8528 → 0.8046, recall 0.9545 → 0.8939. S2 không qua Gate lai; chi phí được biết và chấp nhận.
- **Case đổi chiều (S3–S5):** tăng: `viet-english-keep-alive`. Tụt: không có. Ở S2 tụt: `viet-english-*`, `diacritics-*` (kết quả đúng nằm dưới ngưỡng mới).
- **Chưa giải quyết:** `no-result-vue-composition` vẫn trả kết quả ở cả ba candidate, kể cả 0.84, nên lỗi không nằm ở ngưỡng semantic. Giả thuyết cho vòng sau: route lexical (`lexicalQualityThreshold`, `combinedThreshold`).
- **Kiểm B3:** không đổi semantics của route; chỉ đổi giá trị ngưỡng.
- **Nền hiện tại sau quyết định:** `cal-1/semantic-gate-2`. File tích lũy: `evaluation/candidates/semantic-gate-2.yaml`.

### D2 — Ngưỡng lexical `lexicalQualityThreshold` (CAL-2) — REJECTED (2026-12-01, chủ dự án chấp nhận đề xuất)

- **Giả thuyết:** `no-result-vue-composition` qua Gate nhờ route lexical; nâng ngưỡng 0.5 sẽ chặn nó.
- **Giá trị khởi tạo:** 0.5. Nền: `cal-1/semantic-gate-2`.
- **Candidate (TUNE):** `m1-cand-lexical-threshold-1` (0.6) và `-2` (0.7), cùng giá trị semantic đã ACCEPTED ở D1.
- **Số đo:** S3–S5 không đổi (nDCG 0.8875 / 0.8874 / 0.8933, `nonEmptyOnNoResult` 0.5). Ở 0.6 chỉ đổi số unjudged. Ở 0.7 chỉ S1 đổi và tụt: `code-only` nDCG 0.9566 → 0.7066, `exact` 1.0 → 0.9566, tổng 0.8599 → 0.8243; 2 case tụt nDCG, 0 case tăng.
- **Kết luận:** không có tác dụng ở policy dùng Gate lai; 0.7 làm hại S1. Giữ 0.5. Case vue không đi qua route lexical.

### D3 — Ngưỡng `combinedThreshold` (CAL-2) — REJECTED (2026-12-01, chủ dự án chấp nhận đề xuất)

- **Giả thuyết:** case vue qua route kết hợp; nâng ngưỡng 0.5 sẽ chặn nó.
- **Giá trị khởi tạo:** 0.5. Nền: `cal-1/semantic-gate-2`.
- **Candidate (TUNE):** `m1-cand-combined-threshold-1` (0.6) và `-2` (0.7).
- **Số đo:** điểm tổng và các case không đổi nDCG (0 tụt, 0 tăng); chỉ đổi số unjudged. `nonEmptyOnNoResult` vẫn 0.5.
- **Kết luận:** không có tác dụng trong khoảng thử; giữ 0.5.

### Nhận xét sau CAL-2

`no-result-vue-composition` vẫn trả kết quả ở mọi candidate Gate đã thử, kể cả semantic 0.84 (D1, candidate 3 làm `code-dtest` tụt). Chưa có giá trị Gate nào tách được case này mà không hại case đúng. Theo B3, nếu các vòng sau (RRF, ranking) cũng không đổi được, kết luận là thay đổi contract của Gate: dừng, mở change request lên `gate.md`, không dán nhãn calibration. Nền hiện tại giữ `cal-1/semantic-gate-2`.

### D4 — RRF `rrfK` (CAL-3) — ACCEPTED (2026-12-02, chủ dự án chấp nhận đề xuất)

- **Giả thuyết:** `rrfK` 60 làm hạng đầu của hai danh sách đóng góp quá đều; `k` nhỏ hơn cho hạng đầu nhiều điểm hơn, có thể cải thiện policy lai.
- **Giá trị khởi tạo:** 60. Nền: `cal-1/semantic-gate-2`.
- **Candidate (TUNE):** `m1-cand-rrf-k-1` (30), `m1-cand-rrf-k-2` (100).
- **Số đo trước → sau (S3 / S4 / S5, nDCG@10):**
  - k=30: 0.8875 → 0.8883, 0.8874 → 0.8883, 0.8933 → 0.9030. Recall giữ 0.9848. MRR S5 0.9503 → 0.9579. S1, S2 không đổi.
  - k=100: 0.8875 → 0.8827, 0.8874 → 0.8824, 0.8933 → 0.8915. Recall 0.9848 → 0.9545.
- **Case đổi chiều (k=30):** tăng: `news-spring-boot` (S5 0.4307 → 0.6309), `news-latest-gradle` (S5 → 1.0), `learning-websocket`, `natural-shared-version`, `natural-why-websocket`. Tụt: `learning-maven-from-start` (S5 0.798 → 0.7945). Không case S3/S4 nào tụt.
- **Kết luận:** ACCEPTED k=30. Mức tăng ở S3/S4 rất nhỏ; phần lớn lợi ích ở S5 nhờ vài case news. k=100 REJECTED (`broad-series-maven` tụt về 0).
- **Nền hiện tại sau quyết định:** `cal-3/rrf-k-1`. File tích lũy: `evaluation/candidates/accumulated.yaml` (semantic 0.82/0.80, `rrfK: 30`).

### D5 — Trọng số RRF (CAL-3) — REJECTED (2026-12-02, chủ dự án chấp nhận đề xuất)

- **Giả thuyết:** tăng trọng số một route làm danh sách hợp nhất thiên về route đó và sửa các case học/tự nhiên.
- **Giá trị khởi tạo:** `lexicalRrfWeight` 1.0, `semanticRrfWeight` 1.0.
- **Candidate (TUNE, so với nền trước D4):** `m1-cand-rrf-weight-1` (lexical 1.5), `m1-cand-rrf-weight-2` (semantic 1.5).
- **Số đo (S3 / S4 / S5 nDCG):**
  - lexical 1.5: 0.8837, 0.8850, 0.8853 (nền 0.8875, 0.8874, 0.8933). Recall 0.9848 → 0.9545. `broad-series-maven` về 0; tụt `news-latest-jdk`, `natural-config-per-environment`.
  - semantic 1.5: 0.8906, 0.8919, 0.8955. Tăng `natural-shared-version` (+0.09), `learning-*`; tụt `viet-english-archetype` (−0.058), `natural-config-per-environment` (−0.049).
- **Kết luận:** lexical 1.5 REJECTED (hại). Semantic 1.5 REJECTED: mức tăng nhỏ, dựa trên vài case đổi chiều ngược nhau (B2); chưa đủ vững. Có thể thử lại cùng `rrfK` 30 nếu vòng sau cần.

### Các tham số chưa thử (2026-12-02, chủ dự án chọn rút ngắn đợt vì hạn chế thời gian)

- **Trọng số exact của S4, trọng số learning và `timeWeight`/`timeHalfLife` của S5, hai tập từ (low-information, generic):** DEFERRED. Lý do: không đủ thời gian trong đợt này; chưa có số đo. Next action: đợt calibrate sau (tăng version).
- **`K_*`:** UNRESOLVED (B5). Corpus nhỏ hơn K nên không đo được.
- **Case `no-result-vue-composition` (TUNE) và `no-result-terraform-eks` (HOLDOUT):** vẫn trả kết quả ở config cuối. Không có giá trị Gate nào đã thử tách được mà không hại case đúng (D1–D3). Theo B3, đây là rủi ro còn lại; hướng xử lý là change request lên `gate.md`, không phải thêm calibration.

### R — Chốt (lần mở HOLDOUT thứ hai và thứ ba)

HOLDOUT đã mở: lần 1 ở CAL-0 (nền, config chưa đổi); lần 2 với file tích lũy `accumulated.yaml`; lần 3 chỉ với `rrfK: 30` (`k-only.yaml`) để tách tác dụng của hai thay đổi. Không chọn thêm giá trị nào từ HOLDOUT; lần 3 chỉ để hiểu nguyên nhân.

Nền HOLDOUT: `cal-0-rev2/holdout`. 13 case, nên số theo family chỉ tham khảo (C4).

| Policy | nDCG nền → cuối | Recall nền → cuối | MRR nền → cuối |
| --- | --- | --- | --- |
| S1 | 0.7990 → 0.7990 | 0.9167 → 0.9167 | 0.8542 → 0.8542 |
| S3 | 0.8225 → 0.8225 | 0.9167 → 0.9167 | 0.9167 → 0.9167 |
| S4 | 0.8422 → 0.8225 | 1.0 → 0.9167 | 0.9167 → 0.9167 |
| S5 | 0.8167 → 0.8225 | 1.0 → 0.9167 | 0.8750 → 0.9167 |
| S2 | 0.8028 → 0.7517 | 1.0 → 0.9167 | 0.8292 → 0.8125 |

- **Case đổi chiều:** tăng: `news-pgvector` (S5 nDCG 0.6934 → 1.0, MRR 0.5 → 1.0), `broad-series-websocket-network` (+0.0024). Tụt: `natural-run-jar-no-maven` (S4/S5 nDCG 0.5142 → 0.2754, recall 1 → 0), ở S2 còn `diacritics-lifecycle` và `exact-three-way-handshake`.
- **Tách nguyên nhân (lần 3):** chạy chỉ `rrfK: 30` cho kết quả HOLDOUT giống hệt file tích lũy ở S1, S3, S4, S5. Vậy ngưỡng semantic 0.82 không đổi điểm nào của S3–S5 trên HOLDOUT; cả lợi (`news-pgvector`) và hại (`natural-run-jar-no-maven`) đến từ `rrfK` 30. Ngưỡng semantic chỉ làm S2 tụt.
- **Case no-result của HOLDOUT** (`no-result-terraform-eks`) vẫn trả kết quả: lợi ích của ngưỡng semantic ở TUNE không lặp lại ở HOLDOUT.

### D4 — rút lại ở bước chốt (2026-12-02)

`rrfK` 30 (D4, ACCEPTED trên TUNE) **không vào config chốt**. Hai lý do: (1) `RankedSearchIT.search_ShouldPutStartingPointsFirst_WhenTheQueryAsksToLearn` (regression bắt buộc của `params.md` §3) thất bại khi `rrfK` = 30 và pass khi `rrfK` = 60; (2) trên HOLDOUT `rrfK` 30 làm `natural-run-jar-no-maven` mất kết quả đúng (recall 1 → 0 ở S4/S5). Lợi ích (`news-pgvector` S5) bị bỏ. Trạng thái `rrfK` 30: DEFERRED; thử lại cùng một thay đổi cho bước ranking (bài mở đầu) ở đợt sau.

### D6 — Chốt config M1 `m1-1` — ACCEPTED (2026-12-02, chủ dự án: "Bỏ rrfK, chốt semantic")

- **Giá trị chốt:** `semanticSimilarityThreshold` 0.82, `combinedSemanticFloor` 0.80. Mọi giá trị khác giữ như `m1-uncalibrated-5` (kể cả `rrfK` 60). Version `m1-1`. File: `evaluation/candidates/semantic-gate-2.yaml`.
- **Căn cứ:** D1 (TUNE); HOLDOUT (lần mở thứ tư, đúng config chốt, `final-m1-1/holdout`): S1, S3, S4, S5 không đổi so với nền, chỉ S2 tụt (nDCG 0.8028 → 0.7517, `diacritics-lifecycle` và `exact-three-way-handshake`). Ngưỡng semantic không hại policy dùng Gate lai trên HOLDOUT.
- **R3:** `RetrievalConfig.current()` đổi sang các giá trị trên, `VERSION = "m1-1"`; `RetrievalConfigTest` và `CandidateConfigLoaderTest` cập nhật. Chưa commit.
- **R4:** `mvnw verify` pass: 1004 unit test và 826 test tổng (gồm integration), 0 lỗi.
- **R5:** chạy không candidate, split ALL (`r5/all`, repeat check bật) và `eval-compare score` với `final-m1-1/all`: "The scores are equal" (mã 0).
- **Rủi ro còn lại:**
  - S2 (semantic thuần) tụt khi nâng ngưỡng.
  - Các case no-result (`no-result-vue-composition`, `no-result-terraform-eks`) vẫn trả kết quả: không có giá trị Gate nào đã thử tách được (D1–D3); theo B3 cần change request lên `gate.md`.
  - Chưa thử: trọng số S4/S5, hai tập từ (DEFERRED); `K_*` UNRESOLVED.

### C7 — Policy mặc định của public Search (R6, quy tắc D1)

Report cuối `r5/all` (48 case):

| Policy | nDCG | Recall | MRR | `nonEmptyOnNoResult` |
| --- | --- | --- | --- | --- |
| S1 | 0.8436 | 0.9222 | 0.8989 | 0.3333 |
| S5 | 0.8728 | 0.9889 | 0.9302 | 0.6667 |

- S5 tốt hơn S1 ở `learning` (0.5443 → 0.8349), `natural`, `code-only`, `broad-series`, `medium-module`, `viet-english`, `diacritics`.
- S5 **không đạt** D1: `no-result` trả khác rỗng 0.6667 so với S1 0.3333 (tệ hơn), và `time-news` tụt nDCG 0.9395 → 0.7226. Hard-negative bằng nhau (1.0).
- **Kết luận theo D1:** giữ `S1` làm policy mặc định của public Search; ghi finding: S5 tốt hơn về xếp hạng nhưng Gate chưa từ chối câu hỏi ngoài chủ đề, và `time-news` cần xem lại FreshnessRule. Không đổi `ajarline.search.default-policy`. Chủ dự án xác nhận giữ `S1` (2026-12-02).
