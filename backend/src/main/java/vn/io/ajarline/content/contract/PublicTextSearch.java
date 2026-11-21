package vn.io.ajarline.content.contract;

import java.util.Set;

/**
 * Finds public content by the words of a query, as a stand-in for a real search index.
 *
 * <p>It reads the stored text directly instead of a search index. The order is by how well
 * the words match, then by newest published, then by id.</p>
 */
public interface PublicTextSearch {

    /**
     * Returns one page of the public items that match the words of the query.
     *
     * <p>Only items whose type is in {@code types} are returned. Public items are kept before
     * the page is cut, so every page but the last is full. A page after the last one is empty.</p>
     *
     * @param query the query text, not blank
     * @param types the types to search, not empty
     * @param page zero-based page number, at least 0
     * @param size number of items per page, at least 1
     * @throws IllegalArgumentException when an argument is out of range
     */
    PublicSearchPage search(String query, Set<ContentType> types, int page, int size);
}
