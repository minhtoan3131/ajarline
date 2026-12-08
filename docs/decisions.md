# Các quyết định kiến trúc

Tài liệu này ghi lại những lựa chọn lớn đã định hình Ajarline: chọn gì, đã cân nhắc những cách nào khác, và chấp nhận đánh đổi nào. Mỗi quyết định có đường dẫn tới chỗ thể hiện nó trong mã, để người đọc có thể tự kiểm chứng.

Mỗi mục gồm các phần sau, tùy mục có thể lược bớt:

- **Bối cảnh**: vấn đề cần giải quyết.
- **Quyết định**: cách đang được dùng trong mã.
- **Phương án khác**: những cách đã được so sánh và lý do không chọn. Phương án nào đã được chạy thử trên bộ đánh giá thì có kèm số đo.
- **Điểm mạnh** (hoặc **Lý do**): ưu điểm riêng của cách được chọn, ngoài những gì phần so sánh đã nói.
- **Đánh đổi**: cái giá phải trả và điều kiện để xem xét lại.

Chi tiết về tìm kiếm (luồng xử lý, tham số, ngưỡng) nằm ở [Kiến trúc tìm kiếm](search-architecture.md). Ở đây chỉ giữ phần "tại sao".

## Mục lục

**Kiến trúc chung**

1. [Modular monolith, ranh giới module được kiểm bằng test](#1-modular-monolith-ranh-giới-module-được-kiểm-bằng-test)
2. [Module khác hỏi qua contract, không join bảng của nhau](#2-module-khác-hỏi-qua-contract-không-join-bảng-của-nhau)
3. [PostgreSQL đảm nhận mọi vai trò lưu trữ](#3-postgresql-đảm-nhận-mọi-vai-trò-lưu-trữ)
4. [Flyway quản lý lược đồ, Hibernate chỉ kiểm tra](#4-flyway-quản-lý-lược-đồ-hibernate-chỉ-kiểm-tra)

**Chỉ mục tìm kiếm**

5. [Nội dung gốc là nguồn sự thật, chỉ mục là dữ liệu dẫn xuất](#5-nội-dung-gốc-là-nguồn-sự-thật-chỉ-mục-là-dữ-liệu-dẫn-xuất)
6. [Hàng đợi cập nhật chỉ mục nằm trong cơ sở dữ liệu](#6-hàng-đợi-cập-nhật-chỉ-mục-nằm-trong-cơ-sở-dữ-liệu)
7. [Full-text không stemming, tên kỹ thuật và từ đồng nghĩa xử lý riêng](#7-full-text-không-stemming-tên-kỹ-thuật-và-từ-đồng-nghĩa-xử-lý-riêng)
8. [Model embedding nhỏ, chạy ngay trong JVM](#8-model-embedding-nhỏ-chạy-ngay-trong-jvm)
9. [Tìm vector bằng quét chính xác, chưa dùng chỉ mục ANN](#9-tìm-vector-bằng-quét-chính-xác-chưa-dùng-chỉ-mục-ann)

**Xếp hạng và kết quả**

10. [Gộp hai nhánh theo thứ hạng (RRF), không cộng điểm](#10-gộp-hai-nhánh-theo-thứ-hạng-rrf-không-cộng-điểm)
11. [Xếp hạng bằng luật có giới hạn, không dùng mô hình học máy](#11-xếp-hạng-bằng-luật-có-giới-hạn-không-dùng-mô-hình-học-máy)
12. [Relevance Gate: báo "không có kết quả" khi thiếu bằng chứng](#12-relevance-gate-báo-không-có-kết-quả-khi-thiếu-bằng-chứng)
13. [Một nhánh lỗi thì chạy nhánh còn lại, không hạ ngưỡng](#13-một-nhánh-lỗi-thì-chạy-nhánh-còn-lại-không-hạ-ngưỡng)
14. [Tham số chọn bằng đo đạc, trên cùng đường tìm kiếm thật](#14-tham-số-chọn-bằng-đo-đạc-trên-cùng-đường-tìm-kiếm-thật)

**Bảo mật và nội dung**

15. [Admin đăng nhập bằng phiên cookie và CSRF](#15-admin-đăng-nhập-bằng-phiên-cookie-và-csrf)
16. [Lưu Markdown thô, làm sạch khi hiển thị](#16-lưu-markdown-thô-làm-sạch-khi-hiển-thị)
17. [Ảnh lưu trên đĩa, xử lý bằng libvips ở tiến trình riêng](#17-ảnh-lưu-trên-đĩa-xử-lý-bằng-libvips-ở-tiến-trình-riêng)

[Những thứ cố ý chưa làm](#những-thứ-cố-ý-chưa-làm)

---

## Kiến trúc chung

### 1. Modular monolith, ranh giới module được kiểm bằng test

**Bối cảnh.** Dự án do một người xây và vận hành, chạy trên một máy. Bài toán có nhiều phần nghiệp vụ khá tách biệt: soạn nội dung, xuất bản, cấu trúc khóa học, chủ đề, tìm kiếm, ảnh, đánh giá.

**Quyết định.** Một backend Spring Boot duy nhất, chia thành các module theo nghiệp vụ: `content`, `learning`, `topic`, `publication`, `retrieval`, `media`, `administration`, `evaluation`, cùng `platform` cho phần kỹ thuật dùng chung. Mỗi module có các lớp `api`, `application`, `infrastructure`, và một gói `contract` là lối vào duy nhất cho module khác.

[`CapabilityBoundaryTest`](../backend/src/test/java/vn/io/ajarline/architecture/CapabilityBoundaryTest.java) (ArchUnit) biến ranh giới thành luật: cấm phụ thuộc vòng giữa các module, cấm module này dùng `api`/`application`/`model`/`infrastructure` của module khác, cấm `platform` phụ thuộc ngược vào nghiệp vụ.

**Phương án khác.**

- *Microservices.* Mỗi module thành một dịch vụ sẽ kéo theo gọi qua mạng, nhiều lần triển khai và dữ liệu phân tán. Việc "lưu bài và ghi yêu cầu cập nhật chỉ mục cùng lúc" (mục 6) khi đó cần cơ chế đồng bộ giữa hai dịch vụ thay vì một giao dịch. Chi phí vận hành này không tương xứng với một hệ thống một người làm, chạy trên một máy.
- *Monolith chia theo lớp kỹ thuật* (một gói `controller`, một gói `service`, một gói `repository` cho cả ứng dụng). Cách này nhanh lúc đầu, nhưng không có chỗ nào thể hiện ranh giới nghiệp vụ, nên mọi lớp đều có thể gọi mọi lớp.
- *Chia module nhưng chỉ giữ ranh giới bằng quy ước.* Quy ước bị phá dần qua từng lần sửa mà không ai nhận ra. Viết ranh giới thành test thì vi phạm làm build đỏ ngay ở lần đầu.

**Đánh đổi.** Phải viết thêm interface và DTO ở `contract`, kể cả khi gọi thẳng sẽ ngắn hơn. Đổi lại, nếu sau này cần tách một module ra dịch vụ riêng, ranh giới đã có sẵn.

### 2. Module khác hỏi qua contract, không join bảng của nhau

**Bối cảnh.** Mọi module dùng chung một cơ sở dữ liệu, nên về kỹ thuật thì câu SQL nào cũng join được bảng của module khác. Ví dụ dễ thấy nhất: tìm kiếm cần biết bài nào đang công khai, mà luật "công khai" thuộc về `content` và `publication`, và luật này phức tạp dần theo thời gian (Module chỉ công khai khi có bài con công khai, ngữ cảnh cha bị ẩn thì không được lộ ra...).

**Quyết định.** Module chỉ đọc bảng của chính mình. Cần dữ liệu của module khác thì gọi qua contract. Tìm kiếm hỏi [`PublicContentQuery`](../backend/src/main/java/vn/io/ajarline/content/contract/PublicContentQuery.java) để lấy danh sách id đang công khai, rồi lọc ứng viên theo danh sách đó.

Khi chiều phụ thuộc bị ngược, contract được đặt ở phía gọi: `content` cần báo "nội dung vừa đổi" cho `retrieval`, nên interface [`ProjectionRequestPort`](../backend/src/main/java/vn/io/ajarline/content/contract/ProjectionRequestPort.java) nằm trong `content/contract` và `retrieval` hiện thực nó.

**Phương án khác.**

- *Join thẳng sang bảng của module khác.* Tiết kiệm một truy vấn, nhưng module hỏi phải tự viết lại điều kiện "công khai" bằng SQL. Luật khi đó tồn tại ở hai nơi. Lần sau luật đổi mà chỉ một nơi được sửa, hậu quả thường là lộ nội dung chưa công khai, và test cũ vẫn xanh vì chúng chỉ kiểm nơi đã được sửa.
- *`content` gọi thẳng một service của `retrieval`.* `retrieval` vốn đã đọc dữ liệu của `content` để dựng chỉ mục, nên hai module sẽ phụ thuộc vòng vào nhau, và `CapabilityBoundaryTest` chặn điều này.

**Đánh đổi.** Thêm một lượt truy vấn cho mỗi lần tìm kiếm, và danh sách id công khai được truyền vào câu tìm kiếm. Ở quy mô hiện tại, chi phí này không đáng kể.

### 3. PostgreSQL đảm nhận mọi vai trò lưu trữ

**Bối cảnh.** Tìm kiếm cần full-text, vector, một hàng đợi công việc nền, cùng với dữ liệu nội dung gốc.

**Quyết định.** Chỉ dùng PostgreSQL 18: nội dung gốc, full-text search (`tsvector`, GIN), vector (pgvector), chỉ mục dẫn xuất và hàng đợi công việc đều nằm trong một cơ sở dữ liệu.

**Phương án khác.**

| Phương án | Mạnh ở đâu | Vì sao chưa chọn |
| --- | --- | --- |
| PostgreSQL + Elasticsearch/OpenSearch | Search chuyên dụng, nhiều tính năng có sẵn (BM25, analyzer) | Thêm một hệ thống phải cài, sao lưu, giám sát, và phải đồng bộ dữ liệu từ PostgreSQL sang. Nhu cầu hiện tại chưa cần đến mức đó |
| PostgreSQL + vector database riêng | Tối ưu cho tìm vector ở quy mô lớn | Thêm một kho lưu trữ và một đường đồng bộ, trong khi kho nội dung còn nhỏ |
| PostgreSQL + Redis làm hàng đợi, cache | Nhanh, phổ biến | Hàng đợi nằm ngoài giao dịch của PostgreSQL thì mất bảo đảm ở mục 6. Cache chưa có điểm nghẽn nào cần đến |

**Điểm mạnh.** Cập nhật nội dung và ghi yêu cầu cập nhật chỉ mục nằm chung một giao dịch. Sao lưu chỉ cần một lệnh `pg_dump`. Một người vẫn vận hành được toàn bộ hệ thống.

**Đánh đổi.** Full-text của PostgreSQL thiếu một số tính năng của search engine chuyên dụng. Phần thiếu được bù bằng cách tự xây (mục 7) và đo lại bằng bộ đánh giá (mục 14).

### 4. Flyway quản lý lược đồ, Hibernate chỉ kiểm tra

**Quyết định.** Mọi thay đổi bảng đi qua migration Flyway trong [`db/migration`](../backend/src/main/resources/db/migration). Hibernate chạy với `ddl-auto: validate`: chỉ kiểm tra entity khớp với bảng, không tự tạo hay sửa. Ràng buộc quan trọng (khóa ngoại, `CHECK`, bài đã xuất bản phải có tóm tắt) được đặt ở cơ sở dữ liệu.

**Phương án khác.** *Để Hibernate tự cập nhật bảng (`ddl-auto: update`).* Tiện khi mới bắt đầu, nhưng thay đổi lược đồ không có lịch sử, không review được, không tạo được ràng buộc `CHECK` hay chỉ mục GIN, và có thể khác nhau giữa các máy. Một số kiểu dữ liệu dùng ở đây (`tsvector`, `vector(384)`) cũng nằm ngoài những gì Hibernate tự sinh được.

**Điểm mạnh.** Lược đồ giống hệt nhau giữa máy dev, Testcontainers và môi trường chạy thật. Dữ liệu vẫn đúng kể cả khi mã ứng dụng có lỗi, vì cơ sở dữ liệu tự từ chối dữ liệu sai.

---

## Chỉ mục tìm kiếm

### 5. Nội dung gốc là nguồn sự thật, chỉ mục là dữ liệu dẫn xuất

**Bối cảnh.** Chỉ mục được cập nhật bất đồng bộ (mục 6), nên luôn có thể chậm hơn nội dung gốc vài giây. Trong vài giây đó, một bài vừa bị gỡ vẫn còn trong chỉ mục.

**Quyết định.** Bảng nội dung là nguồn sự thật duy nhất. Chỉ mục từ khóa, đoạn văn và vector đều dựng lại được hoàn toàn từ nội dung gốc. Chỉ mục không bao giờ quyết định một bài có được hiện ra hay không. Trạng thái công khai được kiểm tra lúc tìm kiếm, hai lần:

- Trước khi chạy hai nhánh tìm kiếm, [`LexicalCandidateService`](../backend/src/main/java/vn/io/ajarline/retrieval/application/LexicalCandidateService.java) và `SemanticCandidateService` lấy danh sách id đang công khai, trong cùng một snapshot (`REPEATABLE READ`) với câu truy vấn chỉ mục.
- Sau Relevance Gate, [`ResultAssemblyService`](../backend/src/main/java/vn/io/ajarline/retrieval/application/ResultAssemblyService.java) mở một snapshot mới, đọc lại nội dung và loại bài vừa bị gỡ trước khi cắt trang.

**Phương án khác.**

- *Xóa bài khỏi chỉ mục khi gỡ, và tin vào chỉ mục.* Việc gỡ bài khi đó phụ thuộc vào worker: worker chậm hay lỗi thì bài đã gỡ vẫn hiện trong kết quả tìm kiếm.
- *Chép trạng thái công khai vào bảng chỉ mục.* Gặp cùng vấn đề độ trễ, và còn chép luật "công khai" sang module tìm kiếm, đúng điều mà mục 2 tránh.

**Điểm mạnh.** Gỡ bài có hiệu lực ngay với tìm kiếm. Chỉ mục hỏng thì xóa đi và dựng lại, không mất dữ liệu nào.

**Đánh đổi.** Mỗi lần tìm kiếm tốn thêm hai truy vấn nhỏ. Trang kết quả có thể ngắn hơn số bài đã qua Gate nếu có bài vừa bị gỡ, và điều đó được chấp nhận.

### 6. Hàng đợi cập nhật chỉ mục nằm trong cơ sở dữ liệu

**Bối cảnh.** Tạo embedding mất thời gian và có thể lỗi. Không thể bắt người biên tập chờ, cũng không thể để lỗi embedding làm hỏng việc lưu bài.

**Quyết định.**

- Mỗi lần lưu, sửa, xuất bản hay gỡ bài, một yêu cầu cập nhật chỉ mục được ghi vào bảng `retrieval_projection_job` **trong cùng giao dịch** với thay đổi nội dung. [`ProjectionRequestService`](../backend/src/main/java/vn/io/ajarline/retrieval/application/ProjectionRequestService.java) khai báo `Propagation.MANDATORY`, nên gọi nó ngoài giao dịch sẽ báo lỗi ngay.
- [`ProjectionWorker`](../backend/src/main/java/vn/io/ajarline/retrieval/application/ProjectionWorker.java) chạy nền trong cùng tiến trình Spring, nhận việc bằng `FOR UPDATE SKIP LOCKED` ([`ProjectionJobStore`](../backend/src/main/java/vn/io/ajarline/retrieval/infrastructure/postgres/ProjectionJobStore.java)).
- Phần từ khóa được dựng và bật trước, phần vector sau. Lỗi thì thử lại tối đa 4 lần, cách nhau 5 giây, 30 giây, 2 phút. Hết lượt mà vector vẫn lỗi thì việc kết thúc ở trạng thái `PARTIAL`: bài vẫn tìm được bằng từ khóa.

**Phương án khác.**

- *Cập nhật chỉ mục ngay trong request lưu bài.* Người biên tập phải chờ tạo embedding, và model lỗi thì lưu bài cũng lỗi theo.
- *Phát sự kiện trong bộ nhớ sau khi commit (Spring event, `@Async`).* Tiến trình dừng giữa lúc commit xong và lúc xử lý sự kiện thì yêu cầu mất hẳn, không còn dấu vết để thử lại.
- *Message broker (Kafka, RabbitMQ).* Thêm một hệ thống phải vận hành. Muốn gửi tin nhắn mà không mất khi giao dịch rollback thì vẫn phải ghi vào bảng trước rồi mới chuyển sang broker, tức là vẫn cần một bảng hàng đợi như hiện tại.

**Điểm mạnh.** Không có trường hợp "bài đã lưu nhưng yêu cầu cập nhật chỉ mục bị mất", hay ngược lại. `SKIP LOCKED` cho phép nhiều worker chạy song song mà không giành nhau một việc. Trạng thái của từng việc (đang chờ, đang chạy, số lần thử, lỗi gần nhất) nằm trong bảng, xem được bằng SQL.

**Đánh đổi.** Bài mới cần vài giây mới tìm được. Worker hỏi cơ sở dữ liệu định kỳ (mỗi 2 giây) thay vì nhận sự kiện tức thì.

### 7. Full-text không stemming, tên kỹ thuật và từ đồng nghĩa xử lý riêng

**Bối cảnh.** Câu tìm kiếm trộn tiếng Việt, tiếng Anh và tên kỹ thuật: `@Transactional`, `HTTP 409`, `CompletableFuture`, "xử lý bất đồng bộ". Người đọc có thể gõ có dấu hoặc không dấu.

**Quyết định.**

- Dùng cấu hình full-text `simple` kèm `unaccent`, không stemming. Văn bản gốc giữ nguyên dấu; bản không dấu chỉ dùng để so khớp.
- Trường được gán trọng số theo vị trí: tiêu đề, heading và chủ đề, tóm tắt, thân bài. Nội dung code block được tách sang một cột tìm kiếm riêng.
- Tên kỹ thuật được trích ra bảng `retrieval_technical_expression` và so khớp chính xác, bên cạnh full-text.
- Từ đồng nghĩa Việt–Anh ("bất đồng bộ" ↔ "async") là dữ liệu do Admin quản lý trong bảng `retrieval_concept`. Mở rộng chỉ đi một bước và chỉ khi khái niệm được đánh dấu `auto_expand`.

**Phương án khác.**

- *`LIKE`/`ILIKE`.* Không có xếp hạng, không phân biệt từ khớp ở tiêu đề hay ở thân bài, và chậm dần khi dữ liệu lớn. Chỉ hợp cho việc phụ, không làm cơ chế tìm chính được.
- *Cấu hình full-text `english` có stemming.* Stemmer tiếng Anh cắt sai từ tiếng Việt và cả tên kỹ thuật. PostgreSQL không có stemmer tiếng Việt.
- *Chỉ dựa vào full-text cho tên kỹ thuật.* Bộ tách từ làm vỡ những chuỗi như `@Transactional` hay `HTTP 409`, trong khi đây là loại truy vấn cần chính xác nhất.
- *File từ điển đồng nghĩa (thesaurus) của PostgreSQL.* File nằm trên máy chủ cơ sở dữ liệu: Admin không sửa được, không có version, khó viết test.

**Đánh đổi.** Không có stemming nên "test" và "testing" là hai từ khác nhau. Phần này do nhánh ngữ nghĩa bù lại.

### 8. Model embedding nhỏ, chạy ngay trong JVM

**Quyết định.** Dùng `intfloat/multilingual-e5-small` (384 chiều, giấy phép MIT) chạy bằng ONNX Runtime ngay trong tiến trình Java, tokenizer bằng DJL. Revision của model được cố định và từng file có SHA-256 trong [`model/multilingual-e5-small.json`](../model/multilingual-e5-small.json). [`OnnxEmbeddingAdapter`](../backend/src/main/java/vn/io/ajarline/retrieval/infrastructure/embedding/OnnxEmbeddingAdapter.java) kiểm checksum trước khi nạp. File model không nằm trong Git.

**Phương án khác.**

- *API embedding trả phí.* Phát sinh chi phí theo lượt dùng, phải gửi nội dung ra ngoài, và tìm kiếm ngừng hoạt động khi mất mạng hay khi nhà cung cấp đổi model.
- *Dịch vụ Python riêng (FastAPI chạy model).* Thêm một runtime, một container, một đường gọi mạng, chỉ để chạy một model mà ONNX Runtime đã chạy được trong JVM.
- *Model lớn hơn như BGE-M3.* Chất lượng có thể tốt hơn, nhưng nặng hơn nhiều so với CPU của một laptop. BGE-M3 được giữ làm phương án dự phòng, chỉ xét đến khi e5-small không đạt chất lượng trên bộ đánh giá.

**Điểm mạnh.** Hỗ trợ tiếng Việt, đủ nhẹ để chạy trên CPU. Cố định revision và checksum giúp kết quả đánh giá tái lập được: vector của câu tìm kiếm và của bài luôn đến từ cùng một model.

**Đánh đổi.** Đổi model đồng nghĩa với tạo lại toàn bộ vector và chạy lại bộ đánh giá.

### 9. Tìm vector bằng quét chính xác, chưa dùng chỉ mục ANN

**Quyết định.** Nhánh ngữ nghĩa so câu tìm kiếm với mọi đoạn văn bằng khoảng cách cosine của pgvector (`<=>`), không có chỉ mục HNSW hay IVFFlat ([`SemanticSearchStore`](../backend/src/main/java/vn/io/ajarline/retrieval/infrastructure/postgres/SemanticSearchStore.java)).

**Phương án khác.** *Chỉ mục HNSW.* Nhanh hơn khi dữ liệu lớn, nhưng là tìm kiếm xấp xỉ: đôi khi bỏ sót kết quả gần nhất, và kết quả phụ thuộc tham số dựng chỉ mục. Khi một số đo trên bộ đánh giá thay đổi, sẽ khó biết nguyên nhân là do mã, do tham số hay do sai số của chỉ mục.

**Điểm mạnh.** Ở quy mô hiện tại, quét toàn bộ vẫn nhanh: p95 của S5 khoảng 99 ms trên bộ đánh giá. Kết quả xác định, nên mọi thay đổi số đo đều truy được về mã hoặc tham số.

**Đánh đổi.** Thời gian tăng tuyến tính theo số đoạn văn. HNSW là bước nâng cấp đầu tiên khi đo latency cho thấy cần.

---

## Xếp hạng và kết quả

### 10. Gộp hai nhánh theo thứ hạng (RRF), không cộng điểm

**Quyết định.** Hai danh sách từ khóa và ngữ nghĩa được gộp bằng Reciprocal Rank Fusion ([`ReciprocalRankFusion`](../backend/src/main/java/vn/io/ajarline/retrieval/fusion/ReciprocalRankFusion.java)), k = 60, trọng số 1:1, không có điểm thưởng riêng cho bài xuất hiện ở cả hai nhánh.

**Phương án khác.** Phương án đầu tiên được loại bằng lập luận; các phương án còn lại đã được chạy thử.

- *Cộng có trọng số điểm full-text và độ tương đồng cosine.* Hai loại điểm có thang đo khác nhau và phân bố khác nhau theo từng câu, nên một bên sẽ lấn át bên kia một cách khó đoán. Muốn cộng được thì phải chuẩn hóa, và cách chuẩn hóa lại thành một tham số mới cần hiệu chỉnh.
- *Chỉ dùng một nhánh.* Trên 54 câu, S1 (chỉ từ khóa) đạt nDCG@10 0.843, S2 (chỉ ngữ nghĩa) 0.791, còn S3 (gộp bằng RRF) đạt 0.870. Mỗi nhánh mạnh ở nhóm câu khác nhau, nên gộp lại tốt hơn từng nhánh.
- *Hằng số k khác.* k = 30 nhỉnh hơn một chút trên tập TUNE, nhưng làm hỏng test hồi quy "câu muốn học từ đầu thì bài mở đầu đứng trước", và làm mất kết quả đúng của một câu trong tập HOLDOUT. k = 100 làm một câu tìm Series tụt nDCG về 0. Giữ k = 60.
- *Trọng số lệch về một nhánh.* Trọng số từ khóa 1.5 làm kết quả xấu đi. Trọng số ngữ nghĩa 1.5 tăng rất ít, và mức tăng đến từ vài câu đổi chiều ngược nhau, nên chưa đủ chắc để nhận. Giữ 1:1.

Chi tiết từng lần thử ở [`calibration-m1-1.md`](../evaluation/reports/calibration-m1-1.md).

**Điểm mạnh.** RRF chỉ dùng thứ hạng nên không cần chuẩn hóa điểm. Bài xuất hiện ở cả hai danh sách đã tự được cộng hai lần, không cần thêm điểm thưởng.

### 11. Xếp hạng bằng luật có giới hạn, không dùng mô hình học máy

**Quyết định.** Sau RRF, [`BoundedReranker`](../backend/src/main/java/vn/io/ajarline/retrieval/ranking/BoundedReranker.java) điều chỉnh thứ tự bằng vài luật rõ ràng: khớp chính xác tên kỹ thuật, ý định "học từ đầu", ý định "mới nhất". Hệ số điều chỉnh bị kẹp trong khoảng 0.75–1.25. Luật về thứ tự bài trong khóa học chỉ áp dụng khi câu có ý định học; độ mới chỉ áp dụng khi câu hỏi về thời gian.

**Phương án khác.**

- *Mô hình xếp hạng học máy (learning to rank).* Cần dữ liệu hành vi người đọc (bấm vào bài nào, đọc bao lâu) để huấn luyện, mà một trang mới chưa có. Huấn luyện trên 54 câu đánh giá chỉ khớp quá mức với chính bộ đánh giá.
- *Dùng LLM hoặc bộ phân loại AI để nhận ra ý định của câu.* Tốn chi phí hoặc tài nguyên cho mỗi lần tìm, kết quả không xác định nên khó tái lập số đo, và không giải thích được vì sao một câu được hiểu là "muốn học".
- *Ưu tiên cố định theo loại nội dung hay độ mới* (luôn đẩy Series lên trên, luôn đẩy bài mới lên trên). Cách này để metadata quyết định thứ hạng thay cho độ liên quan, và làm hỏng những câu không hỏi về khóa học hay về thời gian.

**Điểm mạnh.** Mỗi thay đổi thứ hạng được ghi vào trace kèm luật đã gây ra nó. Giới hạn biên độ bảo đảm luật chỉ sắp lại những bài vốn đã liên quan, không đẩy được một bài không liên quan lên đầu. Hiệu quả đo được: nDCG@10 tăng từ 0.870 (S3) lên 0.894 (S5); riêng nhóm câu "bắt đầu học", S5 đạt 0.835 so với 0.544 của S1.

**Đánh đổi.** Mỗi luật mới phải viết tay và đo lại. Ý định của câu được nhận ra bằng danh sách cụm từ, nên những cách diễn đạt nằm ngoài danh sách sẽ không được hiểu.

### 12. Relevance Gate: báo "không có kết quả" khi thiếu bằng chứng

**Bối cảnh.** Tìm kiếm ngữ nghĩa luôn trả về bài "gần nhất", kể cả khi câu hỏi không liên quan gì đến kho nội dung. Hỏi về Terraform trên một trang không có bài Terraform vẫn ra mười kết quả, chỉ là kết quả sai.

**Quyết định.** Mọi ứng viên phải qua [`RelevanceGate`](../backend/src/main/java/vn/io/ajarline/retrieval/gate/RelevanceGate.java) trước khi được trả về. Gate chỉ cho qua khi có đủ bằng chứng theo một trong bốn đường: khớp chính xác mạnh, đủ tỉ lệ từ khóa, đủ độ tương đồng ngữ nghĩa, hoặc kết hợp cả hai. Thứ hạng cao, loại nội dung hay độ mới không tự tạo ra quyền qua Gate. Không bài nào qua thì API trả `noRelevantResult`.

"Không có kết quả" và "hệ thống lỗi" là hai trạng thái khác nhau: không có kết quả là `200` với danh sách rỗng, còn lỗi là `503 RETRIEVAL_UNAVAILABLE`.

**Phương án khác.**

- *Luôn trả N kết quả đầu, không có cổng lọc.* Đây là cách làm phổ biến, nhưng với một trang tự học, một danh sách sai trông có vẻ đúng còn tệ hơn một câu trả lời thẳng là chưa có bài phù hợp.
- *Chỉ dùng một ngưỡng độ tương đồng.* Đã thử và không đủ. Câu ngoài chủ đề về Terraform có độ tương đồng cao nhất 0.8528, cao hơn cả một câu đúng (0.8487), nên không có ngưỡng nào tách được hai câu này. Nâng ngưỡng lên 0.84 thì một câu tìm theo code tụt nDCG từ 1.0 xuống 0.83. Cách giải quyết là thêm luật độ phẳng: câu ngoài chủ đề cho ra mười bài có độ tương đồng gần bằng nhau, còn câu đúng có bài nổi hẳn lên. Xem [`calibration-m1-2.md`](../evaluation/reports/calibration-m1-2.md).

**Đánh đổi.** Ngưỡng chặt thì một số câu đúng nhưng diễn đạt lạ sẽ bị chặn. Vẫn còn trường hợp lọt, được ghi ở [Giới hạn đã biết](search-architecture.md#9-giới-hạn-đã-biết).

### 13. Một nhánh lỗi thì chạy nhánh còn lại, không hạ ngưỡng

**Quyết định.** Nếu nhánh ngữ nghĩa lỗi (model chưa nạp, embedding hỏng), [`SearchService`](../backend/src/main/java/vn/io/ajarline/retrieval/application/SearchService.java) vẫn trả kết quả bằng nhánh từ khóa, và ngược lại. Nếu không đọc được dữ liệu cho các luật của S5, hệ thống lùi về S4. Response có cờ `degraded`, và trace ghi lý do.

**Phương án khác.**

- *Báo lỗi cho cả trang khi một nhánh hỏng.* Đúng nhưng quá khắt khe: nhánh từ khóa một mình vẫn đạt nDCG@10 0.843, đủ dùng trong lúc chờ sửa.
- *Chạy tiếp và bỏ qua Gate hoặc hạ ngưỡng để bù cho nhánh thiếu.* Sẽ trả về kết quả không đủ bằng chứng, đúng điều mà mục 12 tránh. Nhánh thiếu do lỗi không được coi là bằng chứng "không liên quan", cũng không được coi là lý do để nới tay.
- *Che lỗi thành "không có kết quả".* Người đọc sẽ hiểu là trang không có bài, trong khi thật ra hệ thống đang hỏng. Lỗi phải được báo là lỗi.

### 14. Tham số chọn bằng đo đạc, trên cùng đường tìm kiếm thật

**Quyết định.**

- Bộ đánh giá ([`evaluation/`](../evaluation)) gồm 54 câu truy vấn có nhãn mức liên quan, một corpus cố định có checksum, và runner tính nDCG@10, Recall@10, MRR.
- Runner đi qua cổng [`EvaluationSearch`](../backend/src/main/java/vn/io/ajarline/retrieval/contract/EvaluationSearch.java), tức chính đường tìm kiếm production.
- Câu truy vấn chia thành tập TUNE (38 câu) để chọn tham số và tập HOLDOUT (16 câu) chỉ mở khi đã chốt cấu hình.
- Mỗi lần thử tham số là một file cấu hình trong [`evaluation/candidates/`](../evaluation/candidates). Kết quả và quyết định nhận hay bỏ được ghi trong báo cáo hiệu chỉnh.
- S5 chỉ trở thành chính sách mặc định khi không kém S1 ở các nhóm quan trọng (câu không có kết quả, câu dễ nhầm) và hơn S1 ở các nhóm còn lại.

**Phương án khác.**

- *Chỉnh bằng cách thử tay vài câu.* Rất dễ sửa được câu này lại làm hỏng câu khác mà không biết. Không để lại bằng chứng cho lần chỉnh sau.
- *Runner có đường tìm kiếm riêng, gọi thẳng SQL.* Khi đó số đo phản ánh một hệ thống khác với hệ thống người đọc dùng. Mọi bước (phân tích câu, Gate, kiểm tra công khai) phải được đo đúng như khi chạy thật.
- *Chọn tham số trên toàn bộ 54 câu.* Không còn cách nào biết tham số có khớp quá mức hay không. Trường hợp k = 30 của RRF ở mục 10 cho thấy điều này: tốt trên TUNE, xấu trên HOLDOUT.

**Đánh đổi.** Corpus còn nhỏ (72 mục), nên một số tham số như số ứng viên tối đa mỗi nhánh chưa đo được ảnh hưởng. Khi corpus lớn hơn, các ngưỡng phải được đo lại.

---

## Bảo mật và nội dung

### 15. Admin đăng nhập bằng phiên cookie và CSRF

**Quyết định.** Trang Admin dùng phiên phía máy chủ với cookie `HttpOnly`, `SameSite=Lax` (`Secure` ngoài môi trường local), đổi session ID khi đăng nhập, và token CSRF gửi qua header cho mọi request thay đổi dữ liệu ([`SecurityConfiguration`](../backend/src/main/java/vn/io/ajarline/platform/security/SecurityConfiguration.java)). Mật khẩu băm PBKDF2, khóa 15 phút sau 5 lần sai.

**Phương án khác.**

- *JWT lưu ở `localStorage`.* JavaScript đọc được token, nên một lỗi XSS là đủ để lấy cắp phiên. Token không thu hồi được trước khi hết hạn nếu không dựng thêm danh sách chặn, tức là quay lại lưu trạng thái ở máy chủ.
- *Form login và HTTP Basic mặc định của Spring.* Form login trả về trang HTML và chuyển hướng, không hợp với một API JSON phục vụ SPA. HTTP Basic gửi mật khẩu theo mỗi request và không có đăng xuất thật. Cả hai đều bị tắt.

**Lý do.** Frontend và API cùng origin, chỉ có một vai trò Admin. Phiên phía máy chủ thu hồi được ngay khi đăng xuất, cookie `HttpOnly` không đọc được từ JavaScript, và CSRF chặn các request giả mạo mà cookie tự gửi kèm.

**Đánh đổi.** Phiên nằm trong bộ nhớ của một tiến trình, phù hợp với một máy chủ. Chạy nhiều instance thì phải chuyển phiên sang kho dùng chung.

### 16. Lưu Markdown thô, làm sạch khi hiển thị

**Quyết định.** Thân bài được lưu dưới dạng Markdown gốc (`body_markdown`). Frontend render bằng `react-markdown`, `remark-gfm` và `rehype-sanitize` với schema riêng ([`contentSanitizeSchema.ts`](../frontend/src/features/content-rendering/contentSanitizeSchema.ts)); liên kết có scheme không an toàn bị chặn. Backend chỉ phân tích cấu trúc Markdown (commonmark-java) để dựng chỉ mục: heading, đoạn văn, code block.

**Phương án khác.**

- *Lưu HTML đã render.* Muốn sửa bài thì phải chuyển ngược HTML về Markdown. Dựng chỉ mục theo heading khó hơn. Và khi bộ lọc HTML được siết lại, nội dung đã lưu không được lọc lại.
- *Render HTML ở backend rồi chèn vào trang bằng `dangerouslySetInnerHTML`.* Mọi lỗ hổng của bước làm sạch ở backend sẽ thành XSS ở trình duyệt. Trang xem trước của Admin cũng phải gọi backend mỗi lần gõ.

**Điểm mạnh.** Một nguồn dữ liệu dùng cho cả hiển thị và dựng chỉ mục. Mọi nội dung đều đi qua cùng một bộ lọc lúc hiển thị, kể cả nội dung được nhập trước khi bộ lọc được siết lại.

### 17. Ảnh lưu trên đĩa, xử lý bằng libvips ở tiến trình riêng

**Quyết định.**

- File ảnh nằm trên ổ đĩa local ([`FileSystemMediaStorage`](../backend/src/main/java/vn/io/ajarline/media/infrastructure/FileSystemMediaStorage.java)), tên file theo SHA-256 nên không bao giờ đổi nội dung. Thông tin ảnh, bản quyền và nơi đang dùng ảnh nằm trong cơ sở dữ liệu.
- Biến thể WebP được sinh một lần lúc tải lên, bằng cách gọi `vipsthumbnail` như một tiến trình riêng có giới hạn thời gian ([`VipsImageProcessor`](../backend/src/main/java/vn/io/ajarline/media/infrastructure/VipsImageProcessor.java)).
- Ảnh tải lên được kiểm bằng magic bytes và đọc kích thước từ header trước khi giải mã. SVG phải qua danh sách cho phép. Biến thể raster bị xóa metadata như EXIF, GPS. File được phục vụ kèm `Content-Security-Policy: sandbox`.
- Bài viết chỉ được dùng ảnh trong thư viện (`media:<id>`), không nhận URL ảnh bên ngoài.

**Phương án khác.**

- *Object storage (S3, R2).* Thêm một dịch vụ và một bộ thông tin xác thực, trong khi một máy chủ với ổ đĩa local là đủ. Việc chuyển sang sau này chỉ cần một hiện thực khác của interface `MediaStorage`.
- *Đổi kích thước ảnh lúc phục vụ.* Tốn CPU ở mỗi request và mở đường cho việc gửi hàng loạt yêu cầu kích thước lạ. Sinh sẵn ba cỡ lúc tải lên thì file phục vụ là file tĩnh, cache được lâu.
- *Xử lý ảnh bằng thư viện Java.* `ImageIO` của JDK không ghi được WebP. Thư viện Java có encoder WebP thì cũng kéo theo native code. libvips được chọn sau khi chạy thử, xét các tiêu chí: tự xoay theo EXIF, xóa metadata, chất lượng ảnh, dung lượng image Docker, và còn được bảo trì.
- *Cho phép chèn ảnh từ URL bên ngoài.* Dẫn đến link chết, lộ IP người đọc cho máy chủ khác, và ảnh không rõ giấy phép.

**Đánh đổi.** Máy chạy cần cài libvips. libvips không tự chặn ảnh "bom giải nén", nên ứng dụng phải tự đọc header và từ chối ảnh quá 40 megapixel trước khi giao cho libvips.

---

## Những thứ cố ý chưa làm

Các thành phần dưới đây không bị loại bỏ vĩnh viễn. Chúng chưa được thêm vì đo đạc chưa cho thấy cần, và mỗi thứ đều có điều kiện để xem xét lại.

| Chưa dùng | Thay bằng | Xem xét lại khi |
| --- | --- | --- |
| Elasticsearch, OpenSearch | Full-text của PostgreSQL | Chất lượng hoặc tốc độ đo được không còn đạt |
| Vector database riêng | pgvector | Số đoạn văn vượt khả năng của PostgreSQL trên một máy |
| Chỉ mục ANN (HNSW) | Quét chính xác | Latency p95 vượt ngưỡng chấp nhận |
| Message broker | Hàng đợi trong bảng PostgreSQL | Cần nhiều tiến trình hoặc nhiều dịch vụ tiêu thụ sự kiện |
| Redis, cache | Truy vấn trực tiếp | Đo được điểm nghẽn lặp lại |
| Dịch vụ model Python, API AI trả phí | ONNX Runtime trong JVM | Cần model lớn hơn mức CPU chạy được |
| LLM sinh câu trả lời | Danh sách bài viết có sẵn | Không nằm trong phạm vi: tìm kiếm chỉ trỏ tới nội dung đã được biên tập |
| Ranker học máy | Luật có giới hạn | Có đủ dữ liệu hành vi người đọc để huấn luyện và đánh giá |
