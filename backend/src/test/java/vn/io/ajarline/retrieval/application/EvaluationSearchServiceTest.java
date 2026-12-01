package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.Test;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.retrieval.contract.EvaluationUnavailableException;
import vn.io.ajarline.retrieval.contract.SearchPolicy;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EvaluationSearchServiceTest {

    private final SearchService search = mock();
    private final EvaluationSearchService evaluation = new EvaluationSearchService(search);

    @Test
    void run_ShouldThrowEvaluationUnavailable_WhenSearchIsUnavailable() {
        RetrievalUnavailableException failure =
                new RetrievalUnavailableException(new IllegalStateException("no database"));
        when(search.search(any(), eq(SearchPolicy.S5))).thenThrow(failure);

        assertThatThrownBy(() ->
                evaluation.run("alpha", Set.of(ContentType.ARTICLE), SearchPolicy.S5))
                .isInstanceOf(EvaluationUnavailableException.class)
                .hasCause(failure);
    }
}
