# Calibration `m1-2` (2026-12-02)

Nối tiếp [calibration-m1-1.md](calibration-m1-1.md). Mục đích: sửa hai lỗi mà `m1-1` để lại (câu ngoài chủ đề lọt qua Gate, `time-news` của S5 tụt), để S5 đạt D1 và làm policy mặc định (C7).

Dữ liệu: `evaluation/cases.yaml` revision 3 (thêm 6 case no-result: 3 TUNE, 3 HOLDOUT). Chủ dự án duyệt hướng và luật mới (change request S18) ngày 2026-12-02.

## B1 — Chẩn đoán (trace thật, `m1-1`)

- `no-result-vue-composition`: ở S1, từ "API" khớp TITLE/HEADING và đi đường `STRONG_EXACT` dù chỉ 2/3 đơn vị khớp, vì "api" chưa nằm trong `genericTechnicalExpressions`. Ở nhánh semantic, similarity cao nhất là 0.8200, chỉ vừa chạm ngưỡng 0.82.
- `no-result-terraform-eks`: S1 loại đúng (1/4 đơn vị). Route `SEMANTIC` cho qua với similarity 0.8528, cao hơn nhiều câu đúng (`code-dtest` 0.8487). Không ngưỡng đơn nào tách được.
- `no-result-pandas-csv`: "bằng" và "đọc" được tính là đơn vị có nghĩa, nên lexical quality 3/6 = 0.5 đạt ngưỡng.
- `news-spring-boot`: S4 nDCG 1.0, S5 0.43. Hai policy chỉ khác nhau ở điều chỉnh theo query, nên lỗi nằm ở freshness (`timeWeight` 0.15).

## B2 — Quyết định

| Thay đổi | Loại | Kết quả TUNE | Quyết định |
|---|---|---|---|
| thêm `api` vào `genericTechnicalExpressions` | config | S1 no-result 0.4 → 0.2 | ACCEPTED |
| thêm 11 từ chức năng tiếng Việt vào `lowInformationWords` (bằng, từ, ra, vào, có, được, không, đã, sẽ, đang, cũng) | config | sửa pandas-csv; `natural-why-websocket` tụt nhẹ (0.792 → 0.785) | ACCEPTED |
| `ranking.timeWeight` 0.15 → 0.02 | config | S5 time-news 0.732 → 0.940 (0.05: 0.817; 0.10: 0.755) | ACCEPTED |
| `ranking.timeHalfLife` 90 ngày | config | S5 time-news 0.755 | REJECTED (kém hơn giảm `timeWeight`) |
| `semanticSimilarityThreshold` 0.83 | config | không đổi gì | REJECTED |
| **`semanticMinSpread` 0.016** (luật độ phẳng, `gate.md` §2) | **contract** | cùng ba thay đổi trên: no-result 0.0 ở S1, S3, S5 | ACCEPTED |
| `semanticMinSpread` 0.012 | config | không tác dụng | REJECTED |
| `semanticMinSpread` 0.020 | config | gần như bằng 0.016 | không chọn (0.016 nằm giữa 0.0149 và 0.0184) |

Căn cứ giá trị 0.016: spread (similarity cao nhất trừ similarity thứ 10) của 5 case no-result TUNE là 0.0089–0.0149; của 33 case đúng TUNE nhỏ nhất là 0.0184. Ba case no-result mới (pandas, Flutter, Rust) đều dưới 0.0149 mà không dùng để rút ra luật.

Config chốt: `m1-2`.

## B3 — HOLDOUT và ALL (config `m1-2`, một lần mở)

`evaluation/reports/final-m1-2/{holdout,all}`. Repeat check ở ALL: `SAME`.

| Trên ALL (9 case no-result) | S1 | S5 |
|---|---|---|
| no-result trả kết quả | 0.111 | 0.111 |
| hard-negative nDCG | 1.0 | 1.0 |
| time-news nDCG | 0.939 | 0.955 |
| learning nDCG | 0.544 | 0.835 |
| natural nDCG | 0.588 | 0.744 |

HOLDOUT: no-result 0.25 ở S1 và S5 (1/4: `no-result-ansible-playbook`). `diacritics-lifecycle` (spread 0.0121) không tụt.

Tụt nhẹ so với `m1-1`: `natural-why-websocket` (S5 0.792 → 0.785, S1 0.984 → 0.969), do "từ" thành từ ít thông tin; `learning-maven-from-start` S1 0.4278 → 0.4273.

## C7 — Policy mặc định (quy tắc D1)

S5 **đạt** D1: no-result ngang S1 (0.111), hard-negative ngang (1.0), và hơn S1 ở learning, natural, broad-series, time-news. Chủ dự án quyết định đổi `ajarline.search.default-policy` từ `S1` sang `S5` (2026-12-02).

## Còn mở

- `no-result-ansible-playbook` vẫn trả kết quả ở cả S1 và S5 (nhiều khả năng "server" khớp từ khóa). Chưa chẩn đoán route.
- `K_*` vẫn `UNRESOLVED` (corpus nhỏ hơn K); `rrfK` 30, trọng số S4 (exact), hai tập từ còn lại: `DEFERRED`.
- Corpus thật chưa có (G10 cần xác nhận của chủ dự án).
- Luật độ phẳng chỉ kiểm trên corpus 50 mục; khi corpus lớn hơn, phải đo lại `semanticMinSpread`.
