package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.retrieval.contract.EvaluationResult;
import vn.io.ajarline.retrieval.contract.EvaluationSearch;
import vn.io.ajarline.retrieval.contract.EvaluationUnavailableException;
import vn.io.ajarline.retrieval.contract.SearchPolicy;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.model.SearchTrace;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;

import java.util.Set;

/**
 * Lets evaluation run any policy through the one search that public search uses.
 */
@Service
public class EvaluationSearchService implements EvaluationSearch {

    private static final String REQUEST_ID = "evaluation";
    private static final int FIRST_PAGE = 0;
    // Metrics read the first 10 results.
    private static final int PAGE_SIZE = 10;

    private final SearchService search;

    public EvaluationSearchService(SearchService search) {
        this.search = search;
    }

    @Override
    public EvaluationResult run(String query, Set<ContentType> types, SearchPolicy policy) {
        SearchRequest request = new SearchRequest(REQUEST_ID, query, types, FIRST_PAGE, PAGE_SIZE);
        SearchOutcome outcome;
        try {
            outcome = search.search(request, policy);
        } catch (RetrievalUnavailableException unavailable) {
            throw new EvaluationUnavailableException(unavailable);
        }
        SearchTrace trace = outcome.trace();
        EmbeddingModel model = trace.embeddingModel();
        return new EvaluationResult(
                trace.returnedIds(),
                SearchPolicy.valueOf(trace.policy()),
                outcome.degraded(),
                trace.configVersion(),
                trace.vocabularyVersion(),
                model == null ? null : model.revision());
    }
}
