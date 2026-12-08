package vn.io.ajarline.retrieval.infrastructure.embedding;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.core.io.ClassPathResource;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.semantic.Embedding;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class OnnxEmbeddingModelSmokeTest {

    private static final String TEXT = "Giao dịch trong Spring với @Transactional";

    private static OnnxEmbeddingAdapter adapter;

    // Passages have the same shape as the saved ones: title, heading, then content.
    private static final String FLYWAY_PASSAGE = """
            Quản lý schema bằng Flyway
            Migration là gì
            Mỗi thay đổi schema là một tệp SQL có số phiên bản. Flyway chạy các tệp chưa chạy, theo thứ tự.""";
    private static final String INDEX_PASSAGE = """
            Chỉ mục trong PostgreSQL hoạt động thế nào
            Ý tưởng
            Chỉ mục là cấu trúc phụ giúp tìm dòng theo giá trị mà không quét cả bảng.""";
    private static final String VALIDATION_PASSAGE = """
            Kiểm tra dữ liệu đầu vào của API
            Vì sao kiểm tra ở biên
            Dữ liệu từ bên ngoài không đáng tin. Kiểm tra ngay khi nhận giúp lỗi được báo gần nơi phát sinh.""";
    private static final String STUDY_PASSAGE = """
            Cách học lập trình hiệu quả
            Học bằng cách làm
            Đọc lý thuyết là chưa đủ. Hãy viết một chương trình nhỏ sau mỗi bài học.""";
    private static final String CONNECTION_PASSAGE = """
            Kết nối Spring Boot với PostgreSQL
            Cấu hình kết nối
            Ứng dụng cần địa chỉ, tên người dùng và mật khẩu của cơ sở dữ liệu. Mật khẩu không nên nằm trong mã nguồn.""";
    private static final String SPRING_BOOT_PASSAGE = """
            Spring Boot là gì và vì sao nên dùng
            Spring Boot giải quyết việc gì
            Spring Boot gom các thư viện của Spring và đưa ra cấu hình mặc định hợp lý.""";

    private static final List<QueryPassage> RELATED = List.of(
            new QueryPassage(
                    "mỗi lần đổi cấu trúc bảng thì lưu lại thành phiên bản thế nào",
                    FLYWAY_PASSAGE),
            new QueryPassage(
                    "làm sao để tìm dòng nhanh mà không phải đọc hết dữ liệu",
                    INDEX_PASSAGE),
            new QueryPassage(
                    "chặn thông tin sai ngay khi người dùng gửi lên",
                    VALIDATION_PASSAGE),
            new QueryPassage(
                    "người mới nên luyện code ra sao để lên tay",
                    STUDY_PASSAGE));

    // An English query for a Vietnamese passage. The model scores it near 0.79, below the
    // calibrated threshold, so the meaning branch alone does not let it pass the Gate.
    // The test only checks that the model still ranks it above off-topic queries.
    private static final QueryPassage CROSS_LANGUAGE = new QueryPassage(
            "should I keep the database password inside the code",
            CONNECTION_PASSAGE);

    private static final List<QueryPassage> OFF_TOPIC = List.of(
            new QueryPassage("công thức nấu phở bò ngon", INDEX_PASSAGE),
            new QueryPassage("lịch thi đấu bóng đá cuối tuần này", FLYWAY_PASSAGE),
            new QueryPassage("cách trồng hoa hồng trong chậu", STUDY_PASSAGE));

    @BeforeAll
    static void loadModel() {
        adapter = new OnnxEmbeddingAdapter(
                new ModelManifestReader(),
                new ClassPathResource("model/multilingual-e5-small.json"),
                Path.of("../model/downloads/multilingual-e5-small"));
    }

    @AfterAll
    static void closeModel() {
        adapter.close();
    }

    @Test
    void new_ShouldBeAvailable_WhenFilesMatchManifest() {
        assertThat(adapter.isAvailable()).isTrue();
        assertThat(adapter.model().modelId()).isEqualTo("intfloat/multilingual-e5-small");
        assertThat(adapter.model().revision())
                .isEqualTo("614241f622f53c4eeff9890bdc4f31cfecc418b3");
    }

    @Test
    void embedDocument_ShouldReturnSameVector_WhenTextIsRepeated() {
        Embedding first = adapter.embedDocument(TEXT);
        Embedding second = adapter.embedDocument(TEXT);

        assertThat(first.values())
                .hasSize(Embedding.DIMENSION)
                .containsExactly(second.values());
    }

    @Test
    void embedDocument_ShouldAddPassagePrefix_WhenTextIsGiven() {
        Embedding document = adapter.embedDocument(TEXT);

        assertThat(document.values())
                .containsExactly(adapter.embed("passage: " + TEXT).values())
                .isNotEqualTo(adapter.embed(TEXT).values());
    }

    @Test
    void embedDocument_ShouldReject_WhenInputIsOverTokenLimit() {
        String longText = "xin chào ".repeat(600);

        assertThatThrownBy(() -> adapter.embedDocument(longText))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("512");
        assertThat(adapter.count(longText)).isGreaterThan(512);
    }

    @Test
    void embedQuery_ShouldAddQueryPrefix_WhenTextIsGiven() {
        Embedding query = adapter.embedQuery(TEXT);

        assertThat(query.values())
                .containsExactly(adapter.embed("query: " + TEXT).values())
                .isNotEqualTo(adapter.embedDocument(TEXT).values());
    }

    @Test
    void embedQuery_ShouldReject_WhenInputIsOverTokenLimit() {
        String longText = "xin chào ".repeat(600);

        assertThatThrownBy(() -> adapter.embedQuery(longText))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("512");
    }

    /**
     * Searches and the projection worker use one model at the same time, without a lock.
     */
    @Test
    @Timeout(value = 60, unit = TimeUnit.SECONDS)
    void embed_ShouldReturnSameVectors_WhenCalledFromManyThreads() throws Exception {
        float[] query = adapter.embedQuery(TEXT).values();
        float[] document = adapter.embedDocument(TEXT).values();
        List<Callable<float[]>> calls = IntStream.range(0, 40)
                .<Callable<float[]>>mapToObj(index -> () -> index % 2 == 0
                        ? adapter.embedQuery(TEXT).values()
                        : adapter.embedDocument(TEXT).values())
                .toList();

        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            List<Future<float[]>> results = executor.invokeAll(calls);

            for (int index = 0; index < results.size(); index++) {
                assertThat(results.get(index).get())
                        .containsExactly(index % 2 == 0 ? query : document, within(1e-5f));
            }
        }
    }

    @Test
    void meanPoolAndNormalize_ShouldUseRealTokensOnly_WhenMaskHasZero() {
        float[][] tokens = {{3, 0}, {0, 4}, {100, 100}};
        long[] mask = {1, 1, 0};

        float[] result = OnnxEmbeddingAdapter.meanPoolAndNormalize(tokens, mask);

        assertThat(result).containsExactly(new float[]{0.6f, 0.8f}, within(1e-6f));
    }

    @Test
    void embedQuery_ShouldReachThreshold_WhenPassageAnswersTheQuery() {
        double threshold = RetrievalConfig.current().semanticSimilarityThreshold();

        assertThat(RELATED).allSatisfy(pair -> assertThat(similarityOf(pair))
                .as(pair.query())
                .isGreaterThanOrEqualTo(threshold));
    }

    @Test
    void embedQuery_ShouldScoreAboveOffTopicQueries_WhenQueryLanguageDiffersFromPassage() {
        double crossLanguage = similarityOf(CROSS_LANGUAGE);

        assertThat(OFF_TOPIC).allSatisfy(pair -> assertThat(crossLanguage)
                .as(pair.query())
                .isGreaterThan(similarityOf(
                        new QueryPassage(pair.query(), CROSS_LANGUAGE.passage()))));
    }

    @Test
    void embedQuery_ShouldStayBelowThreshold_WhenPassageIsOffTopic() {
        double threshold = RetrievalConfig.current().semanticSimilarityThreshold();

        assertThat(OFF_TOPIC).allSatisfy(pair -> assertThat(similarityOf(pair))
                .as(pair.query())
                .isLessThan(threshold));
    }

    @Test
    void embedQuery_ShouldStayBelowCombinedFloor_WhenPassageIsOffTopic() {
        double floor = RetrievalConfig.current().combinedSemanticFloor();

        assertThat(OFF_TOPIC).allSatisfy(pair -> assertThat(similarityOf(pair))
                .as(pair.query())
                .isLessThan(floor));
    }

    // Both vectors have length 1, so the dot product is the cosine similarity.
    private static double similarityOf(QueryPassage pair) {
        float[] query = adapter.embedQuery(pair.query()).values();
        float[] passage = adapter.embedDocument(pair.passage()).values();
        double sum = 0;
        for (int index = 0; index < query.length; index++) {
            sum += (double) query[index] * passage[index];
        }
        return sum;
    }

    private record QueryPassage(String query, String passage) {
    }
}
