package proto.media.hyflex.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class AddressResolverTest {

    private val search = { query: String -> "search:$query" }

    @Test
    fun textWithSpaceIsSearch() {
        assertEquals(ResolvedAddress("search:lofi beats", schemeGuessed = false, isSearch = true),
            AddressResolver.resolveDetailed("lofi beats", search))
    }

    @Test
    fun singleWordWithoutDotIsSearch() {
        assertEquals("search:youtube", AddressResolver.resolve("youtube", search))
    }

    @Test
    fun localhostIsAnAddress() {
        assertEquals(ResolvedAddress("https://localhost", schemeGuessed = true, isSearch = false),
            AddressResolver.resolveDetailed("localhost", search))
    }

    @Test
    fun domainGetsHttpsGuessed() {
        assertEquals(ResolvedAddress("https://a.com", schemeGuessed = true, isSearch = false),
            AddressResolver.resolveDetailed("a.com", search))
    }

    @Test
    fun fullUrlIsKeptAsTyped() {
        assertEquals(ResolvedAddress("http://a.com/x", schemeGuessed = false, isSearch = false),
            AddressResolver.resolveDetailed("http://a.com/x", search))
        assertEquals("about:blank", AddressResolver.resolve("about:blank", search))
    }
}
