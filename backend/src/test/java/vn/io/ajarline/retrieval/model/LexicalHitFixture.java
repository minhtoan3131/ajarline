package vn.io.ajarline.retrieval.model;

import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.SearchProbes;
import vn.io.ajarline.retrieval.query.TechnicalExpression;

import java.util.Set;
import java.util.UUID;

public final class LexicalHitFixture {

    public static final UUID CONTENT_ID = new UUID(0, 1);

    private LexicalHitFixture() {
    }

    public static FtsHit ftsHit(
            UUID contentId,
            SearchProbes.FtsProbe.Type type,
            int unit,
            double rank,
            LexicalField... fields) {
        SearchProbes.FtsProbe probe =
                new SearchProbes.FtsProbe("word" + unit, Set.of(unit), type);
        return new FtsHit(contentId, probe, Set.of(fields), rank);
    }

    public static ExactHit typedExact(
            String typed, String stored, ExpressionSourceKind sourceKind, Integer... units) {
        return exactHit(CONTENT_ID, typed, stored, sourceKind, false, units);
    }

    public static ExactHit aliasExact(
            String alias, String stored, ExpressionSourceKind sourceKind, Integer... units) {
        return exactHit(CONTENT_ID, alias, stored, sourceKind, true, units);
    }

    public static ExactHit exactHit(
            UUID contentId,
            String lookupText,
            String stored,
            ExpressionSourceKind sourceKind,
            boolean fromAlias,
            Integer... units) {
        SearchProbes.ExactLookup lookup = new SearchProbes.ExactLookup(
                TechnicalExpression.of(lookupText), Set.of(units), fromAlias);
        TechnicalExpression expression = TechnicalExpression.of(stored);
        return new ExactHit(
                contentId,
                lookup,
                expression.normalized(),
                expression.caseFolded(),
                sourceKind);
    }
}
