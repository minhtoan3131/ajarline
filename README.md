# Ajarline

[![CI](https://github.com/minhtoan7868/ajarline/actions/workflows/ci.yml/badge.svg)](https://github.com/minhtoan7868/ajarline/actions/workflows/ci.yml)

[![Java 25](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)](https://openjdk.org/projects/jdk/25/)
[![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![PostgreSQL 18](https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![pgvector 0.8](https://img.shields.io/badge/pgvector-0.8-336791?logo=postgresql&logoColor=white)](https://github.com/pgvector/pgvector)
[![ONNX Runtime](https://img.shields.io/badge/ONNX%20Runtime-multilingual--e5--small-005CED?logo=onnx&logoColor=white)](https://huggingface.co/intfloat/multilingual-e5-small)
[![React 19](https://img.shields.io/badge/React-19-61DAFB?logo=react&logoColor=black)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-7-3178C6?logo=typescript&logoColor=white)](https://www.typescriptlang.org/)
[![Vite](https://img.shields.io/badge/Vite-8-646CFF?logo=vite&logoColor=white)](https://vite.dev/)
[![Docker Compose](https://img.shields.io/badge/Docker%20Compose-2496ED?logo=docker&logoColor=white)](https://docs.docker.com/compose/)
[![JUnit](https://img.shields.io/badge/JUnit-25A162?logo=junit5&logoColor=white)](https://junit.org/)
[![Vitest](https://img.shields.io/badge/Vitest-5-6E9F18?logo=vitest&logoColor=white)](https://vitest.dev/)

**Trang chia sẻ học liệu và tổng hợp tin tức công nghệ bằng tiếng Việt.**

Nội dung gồm bài viết lẻ, bài viết xếp thành lộ trình Series → Module → Article, và tin công nghệ có ghi nguồn. Người đọc không cần tài khoản; trang chỉ để đọc, không theo dõi tiến độ hay lưu bài.

Phần được đầu tư nhiều nhất là ô tìm kiếm. Người đọc gõ theo cách của mình (tiếng Việt, tiếng Anh, trộn hai thứ tiếng, có dấu hay không dấu, tên hàm chính xác hay một câu hỏi bình thường) và vẫn ra đúng bài. Hệ thống tìm cùng lúc theo từ khóa và theo ý nghĩa của câu, rồi gộp hai kết quả lại. Khi không có bài phù hợp, nó nói thẳng là không có, thay vì trả về một danh sách gần đúng. Chất lượng tìm kiếm được đo trên 54 câu truy vấn đã gán sẵn bài đúng, không dựa vào cảm giác.

> **Tài liệu**
>
> - **[Kiến trúc tìm kiếm](docs/search-architecture.md)**: một câu tìm kiếm đi qua những bước nào, từ phân tích câu, hai cách tìm, gộp và xếp hạng, đến bước lọc bỏ những bài không đủ liên quan. Có sơ đồ cho cả luồng trả lời câu tìm kiếm lẫn luồng cập nhật chỉ mục.
> - **[Các quyết định kiến trúc](docs/decisions.md)**: 17 lựa chọn lớn của dự án. Mỗi lựa chọn ghi các phương án khác đã cân nhắc, lý do không chọn, và số đo khi phương án đã được chạy thử.
> - **[Tài liệu API](https://minhtoan7868.github.io/ajarline/api/)**: 49 endpoint của trang đọc và trang Admin, mở được ngay trên trình duyệt. Bản này chỉ để đọc; bản chạy cùng app trên máy có thêm nút Try it out để gọi thử (xem [Chạy trên máy](#4-khởi-động)).

![Trang chủ Ajarline](docs/images/home.jpg)

## Mục lục

- [Bài toán](#bài-toán)
- [Điểm nổi bật](#điểm-nổi-bật)
- [Tính năng](#tính-năng)
- [Tìm kiếm hoạt động thế nào](#tìm-kiếm-hoạt-động-thế-nào)
- [Đánh giá chất lượng tìm kiếm](#đánh-giá-chất-lượng-tìm-kiếm)
- [Kiến trúc](#kiến-trúc)
- [Bảo mật](#bảo-mật)
- [Công nghệ](#công-nghệ)
- [Chạy trên máy](#chạy-trên-máy)
- [Kiểm thử](#kiểm-thử)
- [Trạng thái và giới hạn](#trạng-thái-và-giới-hạn)

Tài liệu riêng: [Kiến trúc tìm kiếm](docs/search-architecture.md) · [Các quyết định kiến trúc](docs/decisions.md) · [Tài liệu API](https://minhtoan7868.github.io/ajarline/api/)

## Bài toán

Người học công nghệ ở Việt Nam đọc tài liệu bằng tiếng Anh nhưng nghĩ và hỏi bằng tiếng Việt. Cùng một nhu cầu có thể được gõ theo nhiều cách:

| Người gõ | Ví dụ | Cần gì ở kết quả |
| --- | --- | --- |
| Người mới bắt đầu | `Học Spring Boot từ đầu` | Một điểm bắt đầu: Series, Module nhập môn |
| Người tra cứu | `CompletableFuture`, `@Transactional`, `HTTP 409` | Tôn trọng khớp chính xác tên kỹ thuật |
| Người gặp vấn đề | `Java làm nhiều việc cùng lúc như thế nào?` | Tìm đúng khái niệm dù câu hỏi không chứa thuật ngữ |
| Người theo dõi tin | `Spring Boot phiên bản mới nhất có gì mới?` | Ưu tiên tin tức có tính thời điểm |

Tìm theo từ khóa đơn thuần chỉ giải được nhóm thứ hai. Ajarline giải cả bốn, và có một bộ đánh giá độc lập để chứng minh điều đó bằng con số.

## Điểm nổi bật

- **Tìm theo từ khóa và theo ý nghĩa, chạy hoàn toàn trên máy.** Full-text search của PostgreSQL kết hợp với embedding đa ngôn ngữ `multilingual-e5-small` chạy bằng ONNX Runtime ngay trong JVM, lưu vector trong pgvector. Không cần Elasticsearch, vector database riêng, dịch vụ Python hay API AI trả phí ([vì sao](docs/decisions.md#3-postgresql-đảm-nhận-mọi-vai-trò-lưu-trữ)).
- **Kết quả không có thì nói không có.** Mỗi kết quả phải đi qua một *Relevance Gate* với bốn đường được phép (khớp chính xác mạnh, đủ bằng chứng từ khóa, đủ bằng chứng ngữ nghĩa, hoặc cả hai cùng vừa đủ). Câu hỏi lạc đề nhận trạng thái `noRelevantResult` trung thực ([vì sao một ngưỡng duy nhất không đủ](docs/decisions.md#12-relevance-gate-báo-không-có-kết-quả-khi-thiếu-bằng-chứng)).
- **Chất lượng được đo, không được đoán.** 54 truy vấn có gán mức liên quan, chia 13 nhóm nhu cầu, tách tập *holdout* để tránh tinh chỉnh quá khớp, corpus đóng băng bằng checksum SHA-256. Mỗi thay đổi tham số đều có báo cáo trước và sau ([các phương án đã thử và bị loại](docs/decisions.md#10-gộp-hai-nhánh-theo-thứ-hạng-rrf-không-cộng-điểm)).
- **Ranh giới module được kiểm bằng test.** Backend là modular monolith; module chỉ gọi nhau qua gói `contract`, và ArchUnit làm build thất bại nếu có ai vượt rào ([vì sao không chọn microservices](docs/decisions.md#1-modular-monolith-ranh-giới-module-được-kiểm-bằng-test)).
- **Biên tập có kiểm soát.** Lưu khác xuất bản, có xem trước, gỡ bài có hiệu lực ngay ở cả trang đọc lẫn kết quả tìm kiếm, chống ghi đè khi hai phiên cùng sửa.

## Tính năng

### Người đọc

- Đọc bài viết, đi theo lộ trình **Series → Module → Article** (có bài trước, bài sau và lối quay về Module, Series), đọc tin công nghệ luôn kèm nguồn và mốc thời gian, duyệt theo chủ đề.
- Markdown (GFM) đã được làm sạch trước khi hiển thị: bảng, task list, footnote, khối code tô màu, ảnh có chú thích và ghi công tác giả.
- Tìm xuyên mọi loại nội dung hoặc lọc theo một hay nhiều loại (Article, Module, Series, News). Bộ lọc là ràng buộc cứng: loại không chọn không bao giờ xuất hiện.
- Đọc không cần tài khoản. Giao diện được kiểm ở màn hình rộng 320px và dùng được hoàn toàn bằng bàn phím.

### Quản trị (một Admin)

- Soạn, xem trước, xuất bản, sửa và gỡ bài viết, Series, Module, tin tức. Sắp xếp thứ tự Module trong Series và bài trong Module.
- Quản lý chủ đề và **từ vựng Việt–Anh** (concept và alias, ví dụ `đa luồng` ↔ `multithreading`) mà bộ tìm kiếm dùng.
- Thư viện ảnh: tải lên, tạo biến thể bằng libvips, chọn ảnh bìa, chèn ảnh vào Markdown và xem trước; ảnh không còn được dùng tự được dọn theo lịch.
- Mọi thao tác sửa đều gửi kèm revision (`If-Match`); bản đã cũ bị từ chối thay vì âm thầm ghi đè.

| Trang đọc bài viết | Trình soạn bài của Admin |
| --- | --- |
| ![Trang đọc một bài viết trong series, có mục lục và khối code được tô màu](docs/images/article.png) | ![Trình soạn bài: chọn chủ đề, soạn Markdown, chèn ảnh và xem trước](docs/images/admin-editor.png) |
| **Thư viện ảnh của Admin** | **[Tài liệu API (Swagger UI)](https://minhtoan7868.github.io/ajarline/api/)** |
| ![Thư viện ảnh: lọc theo giấy phép, mỗi ảnh có alt, định dạng và kích thước](docs/images/admin-media.png) | ![Swagger UI liệt kê các API của Ajarline](docs/images/swagger.png) |

## Tìm kiếm hoạt động thế nào

![Tìm câu hỏi "đổi cấu hình theo môi trường dev và prod" ra đúng các bài về Spring Boot profiles và Maven profiles](docs/images/search.png)

Câu hỏi trong ảnh không chứa chữ "profile" nào, nhưng kết quả đầu là các bài về Spring Boot profiles và Maven profiles.

Phần dưới là bản tóm tắt.

- Bản đầy đủ, có sơ đồ từng luồng, cách dựng chỉ mục, từng bước xếp hạng, công thức của Relevance Gate và toàn bộ tham số: **[Kiến trúc tìm kiếm](docs/search-architecture.md)**.
- Lý do của từng lựa chọn, như vì sao gộp theo thứ hạng thay vì cộng điểm hay vì sao chưa dùng HNSW: **[Các quyết định kiến trúc](docs/decisions.md)**.

### Đường đi của một truy vấn

```mermaid
flowchart LR
    Q[Truy vấn<br/>+ bộ lọc loại] --> A[Phân tích truy vấn<br/>chuẩn hóa, bỏ dấu,<br/>tên kỹ thuật, alias Việt–Anh]
    A --> L[Nhánh từ khóa<br/>full-text PostgreSQL]
    A --> S[Nhánh ngữ nghĩa<br/>E5 + pgvector<br/>theo từng đoạn]
    L --> F[Hợp nhất<br/>Reciprocal Rank Fusion]
    S --> F
    F --> R[Xếp hạng lại<br/>khớp chính xác,<br/>loại nội dung, thời điểm]
    R --> G{Relevance Gate}
    G -- có kết quả đạt --> O[Kết quả theo trang]
    G -- không có --> N[noRelevantResult]
```

- **Chỉ mục tách khỏi nội dung gốc.** Khi một bài được xuất bản, sửa hay gỡ, một worker chạy nền (hàng đợi lưu trong PostgreSQL, không cần message broker) dựng lại phần chỉ mục của bài đó: văn bản cho tìm từ khóa, tên kỹ thuật trích từ tiêu đề, heading, inline code và code block, và embedding cho từng đoạn văn.
- **Mỗi bài chỉ được tìm thấy bằng chữ của chính nó.** Bài viết không mang theo tiêu đề Series, Module không mang chữ của bài con. Nhờ vậy nội dung đã bị gỡ không thể kéo một bài khác lên kết quả.
- **Tên kỹ thuật được hiểu đúng cú pháp.** `Thread.currentThread().interrupt()` là một tên đầy đủ; comment và chuỗi trong code không tính là bằng chứng; khớp chỉ trong code block không bao giờ được coi là khớp chính xác mạnh.
- **Hỏng một nhánh thì chạy tiếp bằng nhánh còn lại.** Thiếu model embedding thì tìm kiếm chạy bằng từ khóa; lỗi không có đường lùi an toàn thì trả `503 RETRIEVAL_UNAVAILABLE`, không bao giờ giả làm "không có kết quả".

### Sáu chính sách để so sánh

| Chính sách | Cách làm |
| --- | --- |
| S0 | Mốc so sánh: chỉ lấy mục chứa đủ mọi từ của truy vấn |
| S1 | Tìm theo từ: full-text search của PostgreSQL, bỏ dấu, alias Việt–Anh và khớp tên kỹ thuật |
| S2 | Tìm theo ý nghĩa: embedding `multilingual-e5-small` (384 chiều) + pgvector |
| S3 | Hợp nhất S1 và S2 bằng Reciprocal Rank Fusion |
| S4 | S3, rồi xếp hạng lại theo mức khớp chính xác |
| **S5** | S4, cộng thêm tín hiệu từ câu hỏi (cần học từ đầu hay cần tin mới) — **mặc định** |

Chính sách mặc định đặt ở `ajarline.search.default-policy` trong [`application.yaml`](backend/src/main/resources/application.yaml).

## Đánh giá chất lượng tìm kiếm

Bộ đánh giá nằm trong [`evaluation/`](evaluation) và chạy **cùng đường tìm kiếm** với API công khai:

- [`cases.yaml`](evaluation/cases.yaml): 54 truy vấn, mỗi truy vấn có các mức liên quan do người gán trước (rõ ràng phù hợp, chấp nhận được, không phù hợp) và ràng buộc thứ tự khi có căn cứ. Các nhóm gồm: khớp chính xác, chỉ có code, Việt–Anh, có/không dấu, câu hỏi tự nhiên, bắt đầu học, tin thời điểm, có bộ lọc, phủ định khó, không có kết quả…
- 38 truy vấn để tinh chỉnh (*tune*), 16 truy vấn *holdout* chỉ mở một lần khi chốt cấu hình.
- [`corpus/`](evaluation/corpus): ảnh chụp 72 mục nội dung kèm checksum; báo cáo ghi lại checksum, revision model, commit và phiên bản cấu hình nên mọi lần chạy đều so được với nhau.
- [`candidates/`](evaluation/candidates): các cấu hình thử (ngưỡng tương đồng, hằng số RRF, trọng số thời gian…) và [`reports/`](evaluation/reports): báo cáo từng vòng.

Kết quả của cấu hình đang dùng (`m1-2`) trên cả 54 truy vấn ([báo cáo](evaluation/reports/final-m1-2/all)):

| Chính sách | nDCG@10 | Recall@10 | MRR | p50 / p95 (ms) |
| --- | --- | --- | --- | --- |
| S0 (mốc) | 0.560 | 0.593 | 0.669 | 37 / 153 |
| S1 (từ khóa) | 0.843 | 0.922 | 0.899 | 25 / 61 |
| S2 (ý nghĩa) | 0.791 | 0.900 | 0.839 | 37 / 95 |
| S3 (gộp hai cách) | 0.870 | 0.967 | 0.930 | 50 / 91 |
| **S5 (mặc định)** | **0.894** | **0.989** | **0.958** | 51 / 99 |

Con số tổng che mất chỗ khác biệt thật. Theo từng nhóm, S5 vượt S1 rõ nhất ở chính những truy vấn mà tìm từ khóa làm kém:

| Nhóm truy vấn (nDCG@10) | S0 | S1 | S5 |
| --- | --- | --- | --- |
| Bắt đầu học (`learning`) | 0.401 | 0.544 | **0.835** |
| Câu hỏi tự nhiên (`natural`) | 0.245 | 0.588 | **0.744** |
| Có/không dấu (`diacritics`) | 0.000 | 0.846 | **0.889** |
| Việt–Anh (`viet-english`) | 0.479 | 0.935 | **0.949** |
| Khớp chính xác (`exact`) | 0.951 | 0.980 | 0.980 |

Trên tập holdout (16 truy vấn không dùng khi tinh chỉnh), S5 đạt nDCG@10 **0.843**, so với 0.799 của S1 và 0.702 của S0 ([báo cáo](evaluation/reports/final-m1-2/holdout)). Quá trình chọn tham số, kể cả những thay đổi bị loại và lý do, ghi ở [calibration-m1-1.md](evaluation/reports/calibration-m1-1.md) và [calibration-m1-2.md](evaluation/reports/calibration-m1-2.md).

<details>
<summary>Tự chạy lại bộ đánh giá</summary>

Bộ đánh giá dùng một cơ sở dữ liệu riêng `ajarline_eval` để không đụng dữ liệu dev. Cần làm xong mục [Chạy trên máy](#chạy-trên-máy) (bước 1–3) trước.

1. Tạo cơ sở dữ liệu đánh giá trong container PostgreSQL đang chạy:

   ```bash
   docker exec -i "$(docker ps -q --filter label=com.docker.compose.project=ajarline-local --filter label=com.docker.compose.service=postgres)" \
     psql -U postgres -v ON_ERROR_STOP=1 <<'SQL'
   CREATE DATABASE ajarline_eval OWNER ajarline;
   \connect ajarline_eval
   CREATE EXTENSION IF NOT EXISTS vector;
   CREATE EXTENSION IF NOT EXISTS unaccent;
   SQL
   ```

2. Chạy backend trên `ajarline_eval` một lần để Flyway tạo bảng (dừng bằng `Ctrl+C` khi đã khởi động xong), rồi nạp corpus. Script từ chối nạp nếu checksum không khớp:

   ```bash
   cd backend
   SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5433/ajarline_eval \
   SPRING_DATASOURCE_USERNAME=ajarline \
   SPRING_CONFIG_IMPORT="configtree:$HOME/.config/ajarline/secrets/" \
   SPRING_PROFILES_ACTIVE=local \
   ./mvnw spring-boot:run
   ```

   ```bash
   scripts/eval-corpus-load.sh
   ```

3. Chạy bộ đánh giá. Tiến trình tự kết thúc và ghi báo cáo Markdown + JSON vào `evaluation/reports/`:

   ```bash
   cd backend
   SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5433/ajarline_eval \
   SPRING_DATASOURCE_USERNAME=ajarline \
   SPRING_CONFIG_IMPORT="configtree:$HOME/.config/ajarline/secrets/" \
   SPRING_PROFILES_ACTIVE=local,evaluation \
   AJARLINE_EVALUATION_SOURCECOMMIT="$(git -C .. rev-parse HEAD)" \
   ./mvnw spring-boot:run
   ```

   Chọn tập bằng `AJARLINE_EVALUATION_SPLIT` (`ALL`, `TUNE`, `HOLDOUT`); thử một cấu hình bằng `AJARLINE_RETRIEVAL_CANDIDATEFILE=file:<đường dẫn tới evaluation/candidates/...yaml>`.

4. So hai báo cáo JSON:

   ```bash
   node scripts/eval-compare.mjs candidate <baseline.json> <candidate.json>
   ```

</details>

## Kiến trúc

Một backend, một frontend, một cơ sở dữ liệu. Backend là **modular monolith**: mỗi module nghiệp vụ chia lớp `api` → `application` → `infrastructure`, và chỉ được dùng module khác qua gói `contract` của module đó. [`CapabilityBoundaryTest`](backend/src/test/java/vn/io/ajarline/architecture/CapabilityBoundaryTest.java) (ArchUnit) kiểm ranh giới này mỗi lần build.

```
backend/src/main/java/vn/io/ajarline/
├── content          bài viết, tin tức, Markdown
├── learning         Series, Module và thứ tự bài
├── topic            chủ đề
├── publication      xuất bản, gỡ bài, điều kiện hiển thị công khai
├── retrieval        chỉ mục, tìm theo từ / ý nghĩa, RRF, xếp hạng, Relevance Gate, từ vựng Việt–Anh
├── media            thư viện ảnh, xử lý ảnh bằng libvips
├── administration   API cho Admin, đăng nhập
├── evaluation       chạy bộ đánh giá tìm kiếm, ghi báo cáo
└── platform         bảo mật, xử lý lỗi web
```

Những thứ **cố ý không dùng**, vì đo đạc chưa cho thấy cần: Elasticsearch/OpenSearch, vector database riêng, Redis, Kafka/RabbitMQ, dịch vụ model bằng Python, LLM, API AI trả phí. PostgreSQL đảm nhận cả nội dung gốc, full-text, vector, chỉ mục dẫn xuất và hàng đợi công việc. Cách này giữ cho một người vẫn vận hành được toàn bộ hệ thống. Bảng đầy đủ, kèm điều kiện để xem xét lại từng thứ, nằm ở [Các quyết định kiến trúc](docs/decisions.md#những-thứ-cố-ý-chưa-làm).

Lược đồ cơ sở dữ liệu do Flyway quản lý ([`db/migration`](backend/src/main/resources/db/migration)); Hibernate chỉ kiểm tra (`ddl-auto: validate`), không tự sửa bảng.

```
.
├── backend/       Spring Boot (Java 25)
├── frontend/      React (trang đọc + trang Admin)
├── evaluation/    bộ truy vấn, corpus, cấu hình thử, báo cáo đánh giá
├── model/         manifest của model embedding (file model không nằm trong Git)
├── docker/        script khởi tạo PostgreSQL
├── scripts/       bật/tắt môi trường dev, chạy test, nạp dữ liệu, so báo cáo
└── docs/          tài liệu thiết kế, sơ đồ, tài liệu API tĩnh, ảnh chụp màn hình, bộ Postman
```

## Bảo mật

- **Đăng nhập Admin** bằng phiên cookie `HttpOnly`, `SameSite=Lax` (`Secure` ngoài môi trường local), đổi session ID khi đăng nhập, CSRF cho mọi request thay đổi dữ liệu, khóa 15 phút sau 5 lần sai. Mật khẩu băm PBKDF2, tối thiểu 16 ký tự.
- **Nội dung chưa xuất bản không lọt ra ngoài**, kể cả qua tìm kiếm hay qua ngữ cảnh Series/Module cha đang ẩn. Các trường hợp này đều có integration test.
- **Markdown được làm sạch** khi hiển thị; liên kết có scheme không an toàn bị chặn.
- **Ảnh tải lên** được kiểm bằng magic bytes, giới hạn 15 MB và 40 megapixel; SVG đi qua danh sách cho phép (không `script`, không thuộc tính `on*`, không `foreignObject`, không liên kết ra ngoài); biến thể raster bị xóa metadata như EXIF, GPS. File ảnh được phục vụ kèm `Content-Security-Policy: sandbox` và `X-Content-Type-Options: nosniff`.
- **Lỗi trả về dạng Problem Details**, không lộ chi tiết bên trong. Ứng dụng kết nối cơ sở dữ liệu bằng tài khoản không phải superuser; secrets (mật khẩu, khóa) đọc từ file ngoài repo, không nằm trong Git.

## Công nghệ

| Phần | Công nghệ |
| --- | --- |
| Backend | Java 25, Spring Boot 4.1 (Web, Security, Data JPA), Flyway, springdoc-openapi, commonmark-java |
| Cơ sở dữ liệu | PostgreSQL 18 (full-text search), pgvector 0.8, `unaccent` (chạy bằng Docker Compose) |
| Embedding | `intfloat/multilingual-e5-small` (revision cố định, có checksum), ONNX Runtime, DJL tokenizers |
| Ảnh | libvips (`vipsheader`, `vipsthumbnail`) |
| Frontend | React 19, TypeScript, Vite, React Router, react-markdown, remark-gfm, rehype-sanitize |
| Kiểm thử | JUnit, Testcontainers, ArchUnit; Vitest, Testing Library |

## Chạy trên máy

### Cần cài

- Java 25 (Maven có sẵn qua `./mvnw`)
- Node.js 24 và npm 11 (phiên bản chính xác ghi trong [`frontend/package.json`](frontend/package.json))
- Docker
- libvips: `brew install vips`, kiểm tra bằng `vipsthumbnail --version`

### 1. Mật khẩu superuser của PostgreSQL

```bash
cp .env.example .env
```

Sửa `POSTGRES_PASSWORD` trong `.env`. Ứng dụng không dùng tài khoản này; nó chỉ dùng để khởi tạo cơ sở dữ liệu lần đầu.

### 2. Secrets của backend

Backend đọc secrets từ `~/.config/ajarline/secrets/`: mỗi file chứa một giá trị, tên file là tên thuộc tính.

| File | Nội dung |
| --- | --- |
| `spring.datasource.password` | mật khẩu cho tài khoản `ajarline` của cơ sở dữ liệu (tự chọn) |
| `ajarline.security.admin.username` | tên đăng nhập Admin |
| `ajarline.security.admin.password-hash` | hash PBKDF2 của mật khẩu Admin |

Tạo hash mật khẩu Admin (lệnh hỏi mật khẩu hai lần, cần 16–1024 ký tự):

```bash
cd backend
./mvnw -q compile dependency:build-classpath -Dmdep.outputFile=target/cp.txt
java -cp "target/classes:$(cat target/cp.txt)" vn.io.ajarline.platform.security.authentication.AdminPasswordHashCommand
```

### 3. Model embedding (không bắt buộc)

Thiếu model thì ứng dụng vẫn chạy, nhưng chỉ tìm được theo từ khóa. Tải đúng revision ghi trong [`model/multilingual-e5-small.json`](model/multilingual-e5-small.json):

```bash
mkdir -p model/downloads/multilingual-e5-small
cd model/downloads/multilingual-e5-small
REV=614241f622f53c4eeff9890bdc4f31cfecc418b3
curl -fLO "https://huggingface.co/intfloat/multilingual-e5-small/resolve/$REV/onnx/model.onnx"
curl -fLO "https://huggingface.co/intfloat/multilingual-e5-small/resolve/$REV/onnx/tokenizer.json"
shasum -a 256 model.onnx tokenizer.json
```

So hai giá trị SHA-256 in ra với giá trị trong file manifest.

### 4. Khởi động

```bash
scripts/dev-up.sh
```

Lệnh này bật Docker và PostgreSQL, cài gói frontend nếu thiếu, rồi chạy backend (cổng 8080) và frontend (cổng 5173) ở chế độ nền. Log nằm trong `.tmp/dev/`.

| Địa chỉ | Nội dung |
| --- | --- |
| http://localhost:5173 | Trang đọc |
| http://localhost:5173/admin | Trang Admin |
| http://localhost:8080/swagger-ui.html | Tài liệu API, dùng được Try it out để gọi thử (OpenAPI tại `/v3/api-docs`) |
| [docs/postman](docs/postman/README.md) | Bộ Postman với các kịch bản demo |

Tài liệu API có hai bản:

- **Bản chạy cùng app** ở `http://localhost:8080/swagger-ui.html`: luôn khớp với mã đang chạy, gọi thử được bằng Try it out. Các API của Admin cần đăng nhập và token CSRF trước.
- **[Bản tĩnh trên GitHub Pages](https://minhtoan7868.github.io/ajarline/api/)**: dựng từ file [`docs/api/openapi.json`](docs/api/openapi.json), chỉ để đọc vì chưa có server công khai. Khi API thay đổi, chạy app rồi xuất lại file này:

  ```bash
  curl -s http://localhost:8080/v3/api-docs | python3 -m json.tool --indent 2 --no-ensure-ascii > docs/api/openapi.json
  ```

Tắt ứng dụng bằng `scripts/dev-down.sh`; tắt thêm PostgreSQL bằng `scripts/deps-down.sh` (dữ liệu được giữ lại).

### 5. Dữ liệu mẫu

Khi backend đang chạy, nạp bài viết, Series, tin tức và chủ đề mẫu qua Admin API. Chạy lại an toàn: mục đã có slug thì bỏ qua.

```bash
ADMIN_USERNAME=... ADMIN_PASSWORD=... node scripts/seed-demo.mjs
```

## Kiểm thử

```bash
scripts/mvn-test.sh
```

```bash
scripts/mvn-verify.sh
```

```bash
npm --prefix frontend test
```

- `mvn-test.sh`: unit test của backend (89 lớp `*Test`), gồm cả test ranh giới module bằng ArchUnit.
- `mvn-verify.sh`: chạy thêm 147 lớp integration test `*IT` trên PostgreSQL thật qua Testcontainers (cần Docker).
- Lệnh cuối: test frontend bằng Vitest và Testing Library.

Cả hai script Maven nhận tên lớp hoặc phương thức để chạy riêng, ví dụ `scripts/mvn-verify.sh PublicSearchApiIT`.

Mỗi lần push lên `main`, [GitHub Actions](https://github.com/minhtoan7868/ajarline/actions/workflows/ci.yml) chạy lại toàn bộ trên một máy Linux sạch ([`ci.yml`](.github/workflows/ci.yml)), chia thành hai job chạy song song:

- **Backend**: unit test, integration test, rồi tải model embedding theo đúng revision, kiểm checksum và chạy test khói của model thật (`-Pmodel-smoke`).
- **Frontend**: kiểm kiểu TypeScript, build và chạy Vitest.

## Trạng thái và giới hạn

Ajarline đang ở cột mốc đầu tiên (M1) và hiện chạy trên máy local; bản triển khai công khai chưa có.

Những điều bộ đánh giá đã chỉ ra và chưa giải xong:

- Corpus đánh giá còn nhỏ (72 mục). Ngưỡng phát hiện câu lạc đề của nhánh ngữ nghĩa mới được kiểm trên quy mô này và phải đo lại khi nội dung tăng.
- Trên holdout vẫn còn 1/4 truy vấn "không có kết quả" bị trả về kết quả (`no-result-ansible-playbook`).
- Truy vấn rộng ở mức Series vẫn là nhóm yếu nhất (nDCG@10 của S5 là 0.30).
