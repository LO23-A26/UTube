package client.ihmmain;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

class SearchQueryTest {

    @Test void splitsTextTagsAndAuthor() {
        SearchQuery query = SearchQuery.parse("chat #Drôle #animaux author:LeZ31");
        assertEquals("chat", query.text());
        assertEquals(Set.of("drôle", "animaux"), query.tags());
        assertEquals("LeZ31", query.author());
        assertFalse(query.isEmpty());
    }

    @Test void blankOrNullInputIsAnEmptyQuery() {
        assertTrue(SearchQuery.parse(null).isEmpty());
        assertTrue(SearchQuery.parse("").isEmpty());
        assertTrue(SearchQuery.parse("   ").isEmpty());
    }

    @Test void freeTextKeepsItsWordsAndCollapsesSpaces() {
        SearchQuery query = SearchQuery.parse("  le   petit  chat ");
        assertEquals("le petit chat", query.text());
        assertTrue(query.tags().isEmpty());
        assertEquals("", query.author());
    }

    @Test void tagsAreLowercasedWithoutDuplicates() {
        assertEquals(Set.of("git"), SearchQuery.parse("#Git #git #GIT").tags());
    }

    @Test void authorPrefixIgnoresCaseAndTheLastOneWins() {
        assertEquals("bob", SearchQuery.parse("AUTHOR:alice Author:bob").author());
    }

    @Test void lonePrefixesAreSearchedAsText() {
        SearchQuery query = SearchQuery.parse("# author:");
        assertEquals("# author:", query.text());
        assertTrue(query.tags().isEmpty());
        assertEquals("", query.author());
    }
}
