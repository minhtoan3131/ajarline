package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicSearchPage;
import vn.io.ajarline.content.contract.PublicTextSearch;

import java.util.Set;

@Service
public class SearchService {

    private final PublicTextSearch textSearch;

    public SearchService(PublicTextSearch textSearch) {
        this.textSearch = textSearch;
    }

    /**
     * Returns one page of the public content that matches the query.
     *
     * @param query the checked query text
     * @param types the types to search, not empty
     * @param page zero-based page number
     * @param size number of items per page
     */
    @Transactional(readOnly = true)
    public PublicSearchPage search(String query, Set<ContentType> types, int page, int size) {
        return textSearch.search(query, types, page, size);
    }
}
