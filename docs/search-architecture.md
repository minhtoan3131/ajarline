# Kiến trúc tìm kiếm

Tài liệu này mô tả cách chức năng tìm kiếm của Ajarline hoạt động: chỉ mục được xây dựng ra sao, một truy vấn đi qua những bước nào, điều kiện để một kết quả được trả về, và hệ thống phản ứng thế nào khi có lỗi. Nội dung áp dụng cho cấu hình retrieval phiên bản `m1-2`.

- Mã nguồn: [`backend/src/main/java/vn/io/ajarline/retrieval`](../backend/src/main/java/vn/io/ajarline/retrieval)
- Kết quả đánh giá: [README](../README.md#đánh-giá-chất-lượng-tìm-kiếm), [`evaluation/`](../evaluation)

## Mục lục

1. [Mục tiêu thiết kế](#1-mục-tiêu-thiết-kế)
2. [Tổng quan](#2-tổng-quan)
3. [Xây dựng chỉ mục](#3-xây-dựng-chỉ-mục)
4. [Luồng xử lý truy vấn](#4-luồng-xử-lý-truy-vấn)
5. [Chính sách S0–S5](#5-chính-sách-s0s5)
6. [Xử lý lỗi và chế độ suy giảm](#6-xử-lý-lỗi-và-chế-độ-suy-giảm)
7. [Tham số](#7-tham-số)
8. [Trace và kiểm thử](#8-trace-và-kiểm-thử)
9. [Giới hạn đã biết](#9-giới-hạn-đã-biết)
10. [Bản đồ mã nguồn](#10-bản-đồ-mã-nguồn)

## 1. Mục tiêu thiết kế

Người đọc có thể diễn đạt cùng một nhu cầu theo nhiều cách: gõ đúng tên API, dùng tiếng Việt hoặc tiếng Anh, gõ không dấu, hoặc đặt một câu hỏi không chứa thuật ngữ nào. Bộ tìm kiếm được thiết kế để xử lý được tất cả các trường hợp đó:

| Yêu cầu | Giải pháp |
| --- | --- |
| Khớp chính xác tên kỹ thuật (`@Transactional`, `HTTP 409`) | Bảng tên kỹ thuật riêng, phân biệt hoa thường và vị trí xuất hiện |
| Trả lời câu hỏi không chứa thuật ngữ | Nhánh ngữ nghĩa dùng embedding đa ngôn ngữ |
| Nối cách gọi tiếng Việt và tiếng Anh (`đa luồng` ↔ `multithreading`) | Từ vựng Concept/alias do biên tập viên quản lý |
| Tìm được khi gõ không dấu | `unaccent` khi lập chỉ mục và khi truy vấn |
| Thứ tự phù hợp với nhu cầu ("học từ đầu", "mới nhất") | Tín hiệu trong câu hỏi điều chỉnh thứ tự, không thay đổi tập kết quả |
| Không trả nội dung chưa công khai | Lọc trạng thái công khai trước khi tìm và kiểm tra lại trước khi trả kết quả |
| Trả "không có kết quả phù hợp" khi không đủ bằng chứng | Relevance Gate |
| Kết quả tái lập và giải thích được | Mọi bước đều tất định; trace ghi lại bằng chứng của từng ứng viên |
| Một người vận hành được, không phụ thuộc dịch vụ trả phí | PostgreSQL (full-text, pgvector, hàng đợi) và ONNX Runtime chạy trong JVM |

Một số hướng được loại khỏi phạm vi ngay từ đầu: dùng LLM để hiểu câu hỏi hoặc sinh câu trả lời, mô hình học xếp hạng (learning to rank), Elasticsearch/OpenSearch và vector database riêng.

## 2. Tổng quan

Chức năng tìm kiếm gồm hai luồng chạy độc lập. Luồng thứ nhất cập nhật chỉ mục mỗi khi nội dung thay đổi; luồng thứ hai dùng chỉ mục đó để trả lời câu tìm kiếm của người đọc.

### Luồng 1: Cập nhật chỉ mục khi nội dung thay đổi

![Sơ đồ hoạt động: cập nhật chỉ mục khi nội dung thay đổi](diagrams/search-indexing-activity.svg)

Phần từ khóa luôn được hoàn tất trước phần ý nghĩa. Vì vậy một bài vừa xuất bản tìm được bằng từ khóa ngay, kể cả khi model embedding gặp sự cố. Chi tiết ở [mục 3](#3-xây-dựng-chỉ-mục).

### Luồng 2: Trả lời một câu tìm kiếm

![Sơ đồ hoạt động: trả lời một câu tìm kiếm](diagrams/search-query-activity.svg)

Từng bước được mô tả ở [mục 4](#4-luồng-xử-lý-truy-vấn), theo đúng thứ tự trong sơ đồ.

Hai sơ đồ trên là sơ đồ hoạt động UML, mã nguồn PlantUML nằm trong [`docs/diagrams/`](diagrams). Sau khi sửa file `.puml`, dựng lại ảnh bằng lệnh `plantuml -charset UTF-8 -tsvg docs/diagrams/*.puml`.

Hai nguyên tắc chi phối cả hai luồng:

- **Nội dung gốc là nguồn dữ liệu chuẩn.** Chỉ mục chỉ là dữ liệu dẫn xuất, có thể xóa và dựng lại bất cứ lúc nào. Chỉ mục cũng không lưu trạng thái công khai; trạng thái này luôn được đọc từ nội dung gốc tại thời điểm tìm kiếm.
- **Đơn vị tìm kiếm khác đơn vị kết quả.** Bên trong, nhánh ngữ nghĩa so khớp từng đoạn văn (passage). Bên ngoài, người đọc chỉ nhận về bốn loại thực thể: Article, Module, Series, News. Topic không phải là kết quả tìm kiếm.

## 3. Xây dựng chỉ mục

### 3.1. Hàng đợi và worker

Khi một nội dung đổi revision, module `content` gọi `ProjectionRequestPort` để ghi một job vào `retrieval_projection_job`, trong cùng transaction với thay đổi nội dung (propagation `MANDATORY`). Cách làm này đảm bảo thay đổi bị rollback thì không để lại job thừa, còn thay đổi đã commit thì luôn có job đi kèm. Interface nằm trong gói `contract` của `content`, phần cài đặt nằm trong `retrieval`, nên `content` không phụ thuộc vào `retrieval`.

`ProjectionWorker` chạy theo lịch `ajarline.projection.worker.delay` (mặc định 2 giây). Mỗi chu kỳ worker:

1. Thu hồi các job bị treo quá `running-timeout` (10 phút), chẳng hạn khi ứng dụng tắt giữa chừng.
2. Nhận một job đến hạn bằng `SELECT … FOR UPDATE SKIP LOCKED`, để nhiều tiến trình chạy song song không nhận trùng job.
3. Dựng và kích hoạt dữ liệu từ khóa trước, sau đó mới dựng passage và embedding.
4. Nếu gặp lỗi, thử lại tối đa 4 lần với khoảng chờ 5 giây, 30 giây, rồi 2 phút. Job đã kích hoạt được dữ liệu từ khóa nhưng không hoàn tất phần ngữ nghĩa sẽ kết thúc ở trạng thái `PARTIAL`.

Worker không giữ transaction hay kết nối cơ sở dữ liệu trong lúc phân tích Markdown và tính embedding; mỗi bước dùng một transaction riêng.

### 3.2. Quy tắc own-text

Chỉ mục của một thực thể chỉ chứa văn bản của chính thực thể đó. Article không mang tiêu đề của Module hay Series chứa nó; Module không mang văn bản của Series cha hay của các Article con. Quan hệ cha con được lưu riêng dưới dạng vị trí và chỉ dùng khi xếp hạng. Nhờ đó, văn bản của một thực thể đã bị gỡ không thể kéo một thực thể khác lên kết quả.

### 3.3. Chỉ mục từ khóa

Markdown được phân tích theo cấu trúc (heading, đoạn văn, danh sách, bảng, inline code, code block) thay vì làm phẳng thành một khối văn bản. Mỗi thực thể có một bản ghi trong `retrieval_entity`:

| Cột | Nội dung | Trọng số FTS |
| --- | --- | --- |
| `lexical_text_a` | Tiêu đề | A |
| `lexical_text_b` | Heading, tên Topic, tên kỹ thuật trong inline code | B |
| `lexical_text_c` | Tóm tắt, tên nguồn (News) | C |
| `lexical_text_d` | Thân bài: đoạn văn, danh sách, bảng | D |
| `lexical_text_code` | Tên định danh trích từ code block | Cột `code_vector` riêng |

- `search_vector = setweight(to_tsvector('simple', unaccent(a)), 'A') || … || setweight(…d…, 'D')`. Cấu hình `simple` không stemming theo một ngôn ngữ cụ thể nên phù hợp với văn bản trộn tiếng Việt và tiếng Anh. Văn bản gốc vẫn giữ nguyên dấu.
- Code block không được đưa nguyên khối vào văn bản tìm kiếm. Chỉ các tên định danh hợp lệ được trích vào `code_vector`, để phân biệt một từ khớp ở thân bài với một từ chỉ khớp trong code.
- Tên ghép như `Thread.sleep`, `java.util.concurrent`, `HTTP/2` được bổ sung thêm từng thành phần vào cùng cột, vì PostgreSQL coi cả tên ghép là một token. Giá trị không chứa chữ cái (`18.6`) thì không tách.
- `freshness_at` chỉ có ở News: ngày nguồn công bố, hoặc ngày xuất bản trên Ajarline nếu thiếu ngày nguồn.

Song song với đó, bảng `retrieval_technical_expression` lưu từng tên kỹ thuật (`CompletableFuture`, `@Transactional`, `C++`, `foo_bar`) cùng vị trí xuất hiện (`source_kind`): `TITLE`, `HEADING`, `TOPIC`, `INLINE_CODE`, `BODY`, `CODE_BLOCK`. Mỗi tên được lưu ở hai dạng: giữ hoa thường và chữ thường. Bộ trích dựa trên hình dạng cú pháp; comment, chuỗi ký tự trong code, từ khóa ngôn ngữ và tên một ký tự đều bị bỏ qua. Mỗi thực thể giữ tối đa 200 tên khác nhau, ưu tiên theo thứ tự `source_kind` ở trên.

### 3.4. Chỉ mục ngữ nghĩa

[`PassageBuilder`](../backend/src/main/java/vn/io/ajarline/retrieval/projection/PassageBuilder.java) chia mỗi thực thể thành các passage dựa trên cấu trúc heading, không cắt theo số ký tự:

- Passage đầu tiên gồm tiêu đề, tóm tắt và phần văn bản trước heading đầu tiên. Thực thể nào cũng có ít nhất một passage.
- Các passage tiếp theo bắt đầu bằng tiêu đề và đường dẫn heading (`Tiêu đề > H2 > H3`), để mỗi passage vẫn đủ ngữ cảnh khi đứng riêng. Hai section không dùng chung một passage.
- Mỗi passage tối đa 256 token theo tokenizer của model (giới hạn của model là 512). Khối dài hơn được tách theo câu, rồi theo từ.
- Bảng được trải thành dạng `Cột: giá trị / Cột: giá trị`. Code block không đưa vào passage; chỉ tối đa 8 tên định danh từ code block của cùng section được nối vào cuối.

Mỗi passage được nhúng bằng [`intfloat/multilingual-e5-small`](https://huggingface.co/intfloat/multilingual-e5-small) chạy bằng ONNX Runtime trong JVM: thêm tiền tố `passage: `, mean pooling, chuẩn hóa L2, cho ra vector 384 chiều lưu trong `retrieval_passage` (pgvector). Revision của model được cố định trong [`model/multilingual-e5-small.json`](../model/multilingual-e5-small.json) và được kiểm tra SHA-256 khi khởi động. Mỗi vector ghi lại tên và revision model, và chỉ các vector cùng revision mới được so với nhau.

Phiên bản của bộ quy tắc xây dựng chỉ mục là `LexicalDocumentBuilder.PROJECTION_VERSION = 3`. Khi quy tắc thay đổi, phiên bản này phải tăng và toàn bộ chỉ mục được dựng lại.

## 4. Luồng xử lý truy vấn

[`SearchService`](../backend/src/main/java/vn/io/ajarline/retrieval/application/SearchService.java) là điểm vào duy nhất của tìm kiếm. Các mục 4.2–4.9 đi theo thứ tự của sơ đồ ở [mục 2](#luồng-2-trả-lời-một-câu-tìm-kiếm), với chính sách mặc định S5.

### 4.1. API

```
GET /api/v1/search?q=<truy vấn>&types=article,news&page=0&size=10
```

| Tham số | Ràng buộc |
| --- | --- |
| `q` | 1–300 ký tự sau khi bỏ khoảng trắng hai đầu |
| `types` | Tùy chọn; một hoặc nhiều giá trị `article`, `module`, `series`, `news`, không lặp |
| `page`, `size` | `page` bắt đầu từ 0; `size` mặc định 10, tối đa 50 |

Phản hồi gồm `results` (loại, slug, tiêu đề, tóm tắt, Topic, ngữ cảnh Series/Module), `hasMore`, `noRelevantResult` và `degraded`. Phản hồi không có tổng số kết quả, và không để lộ điểm số, ngưỡng hay độ tương đồng.

### 4.2. Phân tích truy vấn

[`QueryAnalyzer`](../backend/src/main/java/vn/io/ajarline/retrieval/query/QueryAnalyzer.java) đọc truy vấn một lần và tạo ra kết quả phân tích dùng chung cho mọi bước sau:

1. Chuẩn hóa Unicode NFC và gộp khoảng trắng. Dấu câu được giữ nguyên.
2. Trích tên kỹ thuật trước khi tách từ, khi dấu câu còn nguyên, để giữ được `C++`, `C#`, `.NET`, `@Transactional`, `HTTP/2`, `Thread.sleep()`.
3. Tách phần còn lại thành từ. Các từ ít thông tin (`là`, `gì`, `của`, `có`, `the`, `how`…) không được tính là đơn vị của truy vấn; tên kỹ thuật thì luôn được tính.
4. Cụm trong ngoặc kép tạo thành bằng chứng cụm từ: được ưu tiên khi xếp hạng nhưng không phải điều kiện bắt buộc. Truy vấn không hỗ trợ toán tử `AND`, `OR`, `NOT`.
5. Nhận diện tín hiệu bằng danh sách cụm từ cố định, chọn cụm dài nhất và không chồng lấn:

| Tín hiệu | Điều kiện | Ví dụ |
| --- | --- | --- |
| `LEARNING` | Chứa `học`, `bắt đầu`, `từ đầu`, `nhập môn`, `người mới`, `beginner`, `getting started`… | `Học Maven từ đầu` |
| `TIME` | Chứa `mới nhất`, `cập nhật`, `phiên bản`, `release`, `latest`, `version`… | `Spring Boot phiên bản mới nhất` |
| `EXACT_LOOKUP` | Tối đa 3 đơn vị và có một tên kỹ thuật không thuộc danh sách tên phổ biến | `tryLock()`, `@Transactional` |

Truy vấn không còn từ nào (chỉ có dấu câu) trả về `noRelevantResult = true` mà không cần đọc dữ liệu.

### 4.3. Ràng buộc cứng

Mỗi nhánh mở một snapshot `REPEATABLE READ`, đọc danh sách id đang công khai thuộc các loại được chọn, rồi chỉ tìm trong danh sách đó (`content_id = ANY(:ids)`). Nhờ vậy, một thực thể không công khai không thể chiếm chỗ của một thực thể công khai khi danh sách ứng viên bị cắt. Tham số `types` là ràng buộc cứng: loại không được chọn không xuất hiện trong kết quả, kể cả khi có điểm cao.

### 4.4. Nhánh từ khóa

[`LexicalBranch`](../backend/src/main/java/vn/io/ajarline/retrieval/application/LexicalBranch.java) xử lý theo ba bước:

1. **Mở rộng alias.** Khi một cụm trong truy vấn trùng với một cách gọi của Concept, các cách gọi còn lại của Concept đó được thêm vào. Điều kiện là cụm chỉ thuộc đúng một Concept và cách gọi đó cho phép tự mở rộng. Việc mở rộng chỉ đi một bước, không lan dây chuyền. Nếu đọc từ vựng bị lỗi, nhánh vẫn tiếp tục với văn bản người dùng nhập.
2. **Tạo các lượt tra:**
   - Full-text: mỗi đơn vị, mỗi cụm ngoặc kép và mỗi alias tạo một `phraseto_tsquery('simple', unaccent(…))`. Văn bản người dùng không bao giờ được diễn giải thành cú pháp truy vấn.
   - Tên kỹ thuật: mỗi từ, mỗi cụm ngoặc kép, toàn bộ truy vấn và mỗi alias được so với dạng chữ thường trong `retrieval_technical_expression`.
   - Tên chứa ký hiệu (`C++`, `C#`, `.NET`) chỉ được tra qua bảng tên kỹ thuật, vì full-text của PostgreSQL chuẩn hóa cả ba thành `c`.
3. **Gộp rồi mới cắt.** Mọi lượt khớp của cùng một thực thể được gộp thành một bằng chứng, sau đó mới xếp hạng và giữ 50 ứng viên đầu. Nếu cắt kết quả full-text trước rồi mới tra tên kỹ thuật, các tên nhiều dấu câu sẽ bị mất.

**Chất lượng khớp** của một thực thể bằng số đơn vị truy vấn khớp ở ngoài code block chia cho tổng số đơn vị. Khớp qua alias được tính cho đơn vị gốc. Các ứng viên được sắp xếp theo các khóa sau, khóa sau chỉ dùng khi các khóa trước bằng nhau:

1. Chất lượng khớp
2. Số đơn vị khớp bằng chính văn bản người dùng nhập
3. Bậc của khớp tên kỹ thuật tốt nhất
4. Có khớp cụm ngoặc kép hay không
5. Cột khớp mạnh nhất (A > B > C > D > code)
6. `ts_rank_cd`
7. `content_id`

Ngày, loại nội dung và vị trí trong Series không tham gia xếp hạng ở nhánh này.

### 4.5. Nhánh ngữ nghĩa

[`SemanticBranch`](../backend/src/main/java/vn/io/ajarline/retrieval/application/SemanticBranch.java):

- Nhúng truy vấn đã chuẩn hóa với tiền tố `query: `. Alias và tín hiệu không được ghép vào, để model nhận đúng câu người dùng hỏi.
- So khớp bằng khoảng cách cosine (`<=>`) của pgvector, quét chính xác, không dùng index xấp xỉ: với quy mô nội dung hiện tại, quét toàn bộ vẫn đủ nhanh và không bỏ sót. Chỉ các passage cùng revision với thực thể, ở trạng thái `READY`, cùng model và revision model mới được xét.
- Mỗi thực thể lấy passage có độ tương đồng cao nhất (`DISTINCT ON (content_id)`), không cộng dồn nhiều passage. Giới hạn 50 ứng viên tính theo thực thể, không theo passage.
- Bước này không áp ngưỡng tương đồng; việc quyết định thuộc về Relevance Gate.

### 4.6. Gộp hai danh sách bằng Reciprocal Rank Fusion

[`ReciprocalRankFusion`](../backend/src/main/java/vn/io/ajarline/retrieval/fusion/ReciprocalRankFusion.java) hợp nhất hai danh sách theo `content_id`:

```
rrf = 1 / (60 + hạng_từ_khóa) + 1 / (60 + hạng_ngữ_nghĩa)
```

Phép gộp chỉ dùng thứ hạng, vì điểm của hai nhánh có thang đo khác nhau và không cộng trực tiếp được. Thực thể chỉ có trong một nhánh nhận đóng góp 0 từ nhánh còn lại, và không có điểm cộng riêng cho việc xuất hiện ở cả hai nhánh. Bằng chứng của cả hai nhánh được giữ lại để dùng ở các bước sau.

### 4.7. Tinh chỉnh thứ tự trong biên độ giới hạn

[`BoundedReranker`](../backend/src/main/java/vn/io/ajarline/retrieval/ranking/BoundedReranker.java):

```
base   = rrf / rrf_max
factor = clamp(1 + Σ điều_chỉnh, 0.75, 1.25)
final  = base × factor
```

Mỗi luật cho tối đa một điều chỉnh, và tất cả được cộng một lần. Hệ số bị giới hạn trong khoảng 0.75–1.25, nên bước này chỉ tinh chỉnh thứ tự: không thêm, không loại ứng viên, và không thể đưa một kết quả không liên quan lên đầu.

| Luật | Áp dụng | Điều chỉnh |
| --- | --- | --- |
| `ExactEvidenceRule` | S4, S5 | Lấy khớp tên kỹ thuật tốt nhất: cùng hoa thường ở tiêu đề `+0.10`; ở heading, Topic, inline code `+0.07`; khác hoa thường ở các vị trí trên, hoặc cùng hoa thường ở thân bài `+0.04`; qua alias `+0.02`; tên phổ biến (`java`, `sql`, `http`, `api`…) hoặc chỉ khớp trong code block `0` |
| `LearningRule` | S5, có tín hiệu `LEARNING` | Series `+0.10`; Module đầu tiên của Series `+0.08`; Article đầu tiên của Module `+0.05`. "Đầu tiên" tính theo thứ tự các thực thể đang công khai |
| `FreshnessRule` | S5, có tín hiệu `TIME` | `0.02 × 0.5^(tuổi / 30 ngày)`, chỉ áp dụng cho News có `freshness_at` |
| `ExactLookupRule` | S5, có tín hiệu `EXACT_LOOKUP` | Cộng thêm một lần giá trị của `ExactEvidenceRule` |

S5 chỉ đọc thêm dữ liệu (vị trí trong Series, `freshness_at`) khi truy vấn có tín hiệu cần đến. Nếu việc đọc này lỗi, danh sách được xếp theo S4 và phản hồi đánh dấu `degraded = true`.

### 4.8. Relevance Gate

[`RelevanceGate`](../backend/src/main/java/vn/io/ajarline/retrieval/gate/RelevanceGate.java) xét toàn bộ danh sách đã xếp hạng, trước khi chia trang, để quyết định ứng viên nào có đủ bằng chứng liên quan. Một ứng viên được giữ lại khi thỏa ít nhất một route:

| Route | Điều kiện | Ngưỡng |
| --- | --- | --- |
| `STRONG_EXACT` | Có một khớp tên kỹ thuật thỏa đồng thời bốn điều kiện: văn bản người dùng nhập (không qua alias), cùng hoa thường, `source_kind` thuộc `TITLE`, `HEADING`, `TOPIC`, `INLINE_CODE`, và không thuộc danh sách tên phổ biến | — |
| `LEXICAL` | Chất lượng khớp ≥ ngưỡng | 0.5 |
| `SEMANTIC` | Độ tương đồng của passage tốt nhất ≥ ngưỡng | 0.82 |
| `COMBINED` | Chất lượng khớp ≥ 0.3, độ tương đồng ≥ 0.80 và độ mạnh kết hợp ≥ ngưỡng | 0.5 |

Độ mạnh kết hợp là trung bình của hai giá trị, mỗi giá trị cho biết bằng chứng đã đi được bao xa từ mức sàn tới ngưỡng của route đơn tương ứng:

```
l = clamp((chất_lượng − 0.3)  / (0.5  − 0.3),  0, 1)
s = clamp((tương_đồng − 0.80) / (0.82 − 0.80), 0, 1)
độ_mạnh = (l + s) / 2
```

Như vậy hai bằng chứng ở mức vừa phải có thể bù cho nhau, nhưng mỗi bên vẫn phải vượt mức sàn của mình.

**Luật độ phẳng của nhánh ngữ nghĩa.** Độ tương đồng cosine của E5 tập trung trong một dải hẹp, và một câu hỏi ngoài chủ đề (đặc biệt là câu tiếng Việt) có thể đạt độ tương đồng cao hơn một câu đúng chủ đề. Vì vậy một ngưỡng cố định không đủ để phân biệt hai trường hợp. Dấu hiệu phân biệt được là hình dạng phân bố: với câu ngoài chủ đề, các passage đứng đầu có độ tương đồng gần như bằng nhau. Gate tính `spread = tương_đồng_cao_nhất − tương_đồng_thứ_10`; khi `spread < 0.016`, route `SEMANTIC` và `COMBINED` bị tắt cho toàn bộ truy vấn, còn `STRONG_EXACT` và `LEXICAL` vẫn hoạt động bình thường. Luật chỉ áp dụng khi có ít nhất 10 ứng viên mang bằng chứng ngữ nghĩa. Giá trị 0.016 nằm giữa spread lớn nhất của nhóm câu không có kết quả (0.0149) và spread nhỏ nhất của nhóm câu có kết quả (0.0184) trên tập tune; quá trình chọn được ghi trong [calibration-m1-2.md](../evaluation/reports/calibration-m1-2.md).

Một số yếu tố không bao giờ tự tạo ra route: loại nội dung, vị trí trong Series, điều chỉnh học tập, độ mới, điểm `final` và thứ hạng trong từng nhánh. Ứng viên không đạt bị loại; ứng viên đạt giữ nguyên thứ tự. Gate không tìm thêm để bù cho đủ trang. Mỗi quyết định ghi lại mọi route đã thỏa, hoặc lý do bị loại: `LOW_LEXICAL_QUALITY`, `LOW_SEMANTIC_SIMILARITY`, `LOW_COMBINED_EVIDENCE`, `LOW_SEMANTIC_SPREAD`, `NO_MEANINGFUL_UNIT`.

### 4.9. Ghép kết quả và chia trang

[`ResultAssemblyService`](../backend/src/main/java/vn/io/ajarline/retrieval/application/ResultAssemblyService.java) mở một snapshot mới sau Gate:

1. Đọc nội dung gốc của các id được giữ lại; kiểm tra lại trạng thái công khai, loại và ngữ cảnh Series/Module cha. Thực thể bị gỡ trong lúc truy vấn đang chạy sẽ bị loại ở bước này.
2. Tiêu đề, tóm tắt và Topic được lấy từ nội dung gốc hiện tại, không lấy từ chỉ mục.
3. Chia trang. `noRelevantResult = true` khi không còn thực thể nào sau bước 1. Trang vượt quá cuối danh sách trả `results = []`, `hasMore = false`, `noRelevantResult = false`.

Với cùng truy vấn, bộ lọc, chính sách, cấu hình và dữ liệu, thứ tự kết quả luôn như nhau, vì mọi phép sắp xếp đều dùng `content_id` làm khóa cuối.

## 5. Chính sách S0–S5

Sáu chính sách cho phép so sánh đóng góp của từng bước trong bộ đánh giá:

| Bước | S0 | S1 | S2 | S3 | S4 | S5 |
| --- | :-: | :-: | :-: | :-: | :-: | :-: |
| Khớp chuỗi con với mọi từ | ● | | | | | |
| Nhánh từ khóa | | ● | | ● | ● | ● |
| Nhánh ngữ nghĩa | | | ● | ● | ● | ● |
| Reciprocal Rank Fusion | | | | ● | ● | ● |
| `ExactEvidenceRule` | | | | | ● | ● |
| Luật theo tín hiệu của câu hỏi | | | | | | ● |
| Relevance Gate | | ● | ● | ● | ● | ● |

S0 chỉ là mốc so sánh; cấu hình không cho phép chọn S0 làm chính sách công khai. Chính sách công khai được đặt qua `ajarline.search.default-policy`, hiện là `S5`. Bộ đánh giá chạy cả sáu chính sách qua cùng `SearchService` mà API công khai sử dụng.

## 6. Xử lý lỗi và chế độ suy giảm

Đường lùi chỉ được kích hoạt khi một nhánh không chạy được. Một nhánh chạy thành công mà không tìm thấy gì vẫn là kết quả hợp lệ.

| Tình huống | Hành vi |
| --- | --- |
| Model embedding không khả dụng hoặc nhánh ngữ nghĩa lỗi (S2–S5) | Chạy S1, `degraded = true` |
| Nhánh từ khóa lỗi khi đọc dữ liệu | Chạy S2, `degraded = true` |
| Lỗi đọc dữ liệu cho các luật của S5 | Xếp hạng theo S4, `degraded = true` |
| Lỗi đọc từ vựng alias | Tiếp tục không có alias, ghi lại trong trace |
| Thực thể chưa có embedding | Vẫn tìm được qua nhánh từ khóa, không xuất hiện ở nhánh ngữ nghĩa |
| Cả hai nhánh lỗi, Gate lỗi, hoặc lỗi đọc dữ liệu khi ghép kết quả | `503 RETRIEVAL_UNAVAILABLE` (Problem Details) |
| Lỗi lập trình | `500`, không kích hoạt đường lùi |

Ở chế độ suy giảm, ngưỡng của Gate được giữ nguyên chứ không hạ xuống để bù: S1 chỉ còn `STRONG_EXACT` và `LEXICAL`, S2 chỉ còn `SEMANTIC`. Lỗi không bao giờ được trả về dưới dạng `noRelevantResult = true`. Trường hợp thiếu model chỉ được ghi log một lần khi khởi động, không lặp lại ở mỗi truy vấn.

## 7. Tham số

Toàn bộ tham số được khai báo trong [`RetrievalConfig`](../backend/src/main/java/vn/io/ajarline/retrieval/model/RetrievalConfig.java) và [`RankingConfig`](../backend/src/main/java/vn/io/ajarline/retrieval/model/RankingConfig.java), dưới một phiên bản chung (`m1-2`). Biến môi trường không ghi đè được các giá trị này, và giá trị không hợp lệ sẽ khiến ứng dụng không khởi động.

| Tham số | Giá trị | Trạng thái |
| --- | --- | --- |
| Số ứng viên mỗi nhánh | 50 | Chưa đo được, kho đánh giá còn quá nhỏ |
| Hằng số RRF `k`; trọng số hai nhánh | 60; 1 : 1 | Đã thử `k` = 30, 100 và trọng số 1.5 : 1, không chọn |
| Ngưỡng chất lượng từ khóa | 0.5 | Đã thử giá trị khác, giữ nguyên |
| Ngưỡng tương đồng ngữ nghĩa | 0.82 | Đã hiệu chỉnh; 0.84 làm giảm điểm nhóm `code-only` |
| Sàn `COMBINED` (từ khóa / ngữ nghĩa); ngưỡng kết hợp | 0.3 / 0.80; 0.5 | Sàn ngữ nghĩa đã hiệu chỉnh |
| `semanticMinSpread` | 0.016 | Đã hiệu chỉnh trên tập tune |
| Biên độ hệ số xếp hạng lại | 0.75–1.25 | Giá trị khởi tạo |
| Trọng số `ExactEvidenceRule` | 0.10 / 0.07 / 0.04 / 0.02 | Giá trị khởi tạo |
| Trọng số `LearningRule` | 0.10 / 0.08 / 0.05 | Giá trị khởi tạo |
| Trọng số và chu kỳ bán rã `FreshnessRule` | 0.02; 30 ngày | Trọng số đã hiệu chỉnh từ 0.15; chu kỳ 90 ngày không chọn |
| Từ ít thông tin; tên phổ biến | 44 từ tiếng Việt và tiếng Anh; `java sql http string list map api` | `api` và 11 từ tiếng Việt được bổ sung ở `m1-2` |

Một thay đổi tham số đi qua các bước:

1. Khai báo giá trị thử trong một file thuộc [`evaluation/candidates/`](../evaluation/candidates). File này chỉ được đọc khi chạy ở profile `evaluation`.
2. Chạy bộ đánh giá trên tập tune và so sánh báo cáo bằng `scripts/eval-compare.mjs`.
3. Chạy tập holdout một lần khi chốt giá trị.
4. Đưa giá trị vào mã nguồn cùng một phiên bản cấu hình mới.

Từ vựng Concept/alias không thuộc bộ tham số. Đây là dữ liệu biên tập, có số phiên bản riêng và tăng sau mỗi lần thay đổi.

## 8. Trace và kiểm thử

### Trace

Mỗi truy vấn tạo một `SearchTrace` gắn với `requestId`. Trace ghi lại chính sách được yêu cầu và chính sách thực sự đã chạy, phiên bản cấu hình, phiên bản từ vựng, model, kết quả phân tích truy vấn, các alias đã mở rộng, quyết định của Gate cho từng ứng viên (route và lý do), các thực thể bị loại khi ghép kết quả, cùng thời gian xử lý. Trace được ghi ra log ở mức `DEBUG` (mặc định tắt) và được bộ đánh giá dùng trực tiếp. Bật trace không làm thay đổi kết quả.

### Kiểm thử

Module `retrieval` có 78 lớp test. Integration test (`*IT`) chạy trên PostgreSQL và pgvector thật thông qua Testcontainers.

| Phạm vi | Test |
| --- | --- |
| Từng route của Gate ở hai phía ngưỡng; luật độ phẳng | `RelevanceGateTest` |
| Xếp hạng nhánh từ khóa, gộp bằng chứng, RRF, biên độ xếp hạng lại | `LexicalRankingPolicyTest`, `LexicalEvidenceAggregatorTest`, `ReciprocalRankFusionTest`, `BoundedRerankerTest` |
| Phân tích truy vấn, trích tên kỹ thuật, alias, tín hiệu | `QueryAnalyzerTest`, `TechnicalExpressionExtractorTest`, `AliasExpanderTest`, `QuerySignalDetectorTest` |
| Chia passage, xây dựng chỉ mục từ khóa | `PassageBuilderTest`, `LexicalDocumentBuilderTest` |
| Tìm kiếm đầu–cuối | `PublicSearchApiIT`, `HybridSearchIT`, `RankedSearchIT` |
| Chế độ suy giảm và lỗi 503 | `PublicSearchDegradedIT`, `PublicHybridSearchDegradedIT`, `SearchServiceTest` |
| Hàng đợi và worker khi chạy đồng thời | `ProjectionJobClaimConcurrencyIT`, `LexicalActivationConcurrencyIT`, `SemanticActivationConcurrencyIT` |
| Job được ghi cùng transaction với nội dung | `ProjectionRequestIT`, `ProjectionRequestRollbackIT` |

## 9. Giới hạn đã biết

- Kho đánh giá chỉ có 72 thực thể, quá nhỏ để đo ảnh hưởng của giới hạn 50 ứng viên mỗi nhánh. Luật độ phẳng cũng mới được kiểm chứng ở quy mô này và cần đo lại khi kho nội dung lớn hơn.
- Truy vấn `no-result-ansible-playbook` trong tập holdout vẫn trả về kết quả. Nguyên nhân nhiều khả năng là từ phổ biến "server" khớp ở nhánh từ khóa, nhưng chưa được chẩn đoán.
- Nhóm truy vấn rộng ở mức Series có điểm thấp nhất (nDCG@10 của S5 là 0.30).
- Nhánh ngữ nghĩa quét toàn bộ passage ở mỗi truy vấn. Index HNSW sẽ chỉ được thêm khi số đo độ trễ cho thấy cần thiết.
- Worker xử lý một job mỗi chu kỳ 2 giây, nên thời gian dựng lại toàn bộ chỉ mục tăng tuyến tính theo số thực thể.

## 10. Bản đồ mã nguồn

Gốc: `backend/src/main/java/vn/io/ajarline/retrieval/`.

| Gói | Trách nhiệm | Lớp chính |
| --- | --- | --- |
| `api` | Endpoint `/api/v1/search`, kiểm tra tham số, định dạng phản hồi | `PublicSearchController`, `SearchQuery`, `SearchResponse` |
| `application` | Điều phối truy vấn, hai nhánh, worker và hàng đợi, từ vựng | `SearchService`, `LexicalBranch`, `SemanticBranch`, `ResultAssemblyService`, `ProjectionWorker`, `ProjectionJobService`, `ConceptService` |
| `query` | Phân tích truy vấn, tên kỹ thuật, alias, tín hiệu | `QueryAnalyzer`, `TechnicalExpressionExtractor`, `AliasExpander`, `QuerySignalDetector`, `SearchProbes` |
| `projection` | Phân tích Markdown, xây dựng chỉ mục từ khóa và passage | `MarkdownStructureParser`, `LexicalDocumentBuilder`, `PassageBuilder` |
| `lexical` | Gộp bằng chứng và xếp hạng nhánh từ khóa | `LexicalEvidenceAggregator`, `LexicalRankingPolicy` |
| `fusion` | Hợp nhất hai nhánh | `ReciprocalRankFusion` |
| `ranking` | Xếp hạng lại và các luật điều chỉnh | `BoundedReranker`, `ExactEvidenceRule`, `LearningRule`, `FreshnessRule`, `ExactLookupRule` |
| `gate` | Quyết định giữ hay loại ứng viên | `RelevanceGate` |
| `model` | Tham số và kiểu dữ liệu bằng chứng | `RetrievalConfig`, `RankingConfig`, `RetrievalCandidate`, `GateDecision`, `SearchTrace` |
| `infrastructure/postgres` | SQL cho full-text, tên kỹ thuật, pgvector, hàng đợi | `LexicalSearchStore`, `SemanticSearchStore`, `ProjectionJobStore` |
| `infrastructure/embedding` | Chạy model ONNX, kiểm tra manifest và checksum | `OnnxEmbeddingAdapter`, `ModelManifestReader` |
| `contract` | Giao diện cho module khác sử dụng | `SearchPolicy`, `EvaluationSearch`, `CorpusProjection`, `ConceptReader` |

Lược đồ bảng: migration [`V7`](../backend/src/main/resources/db/migration/V7__create_retrieval_vocabulary.sql) đến [`V12`](../backend/src/main/resources/db/migration/V12__queue_semantic_reprojection.sql).
