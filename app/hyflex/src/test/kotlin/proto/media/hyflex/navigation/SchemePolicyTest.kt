package proto.media.hyflex.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchemePolicyTest {

    private val guessed = ResolvedAddress("https://a.com/", schemeGuessed = true, isSearch = false)
    private val typed = ResolvedAddress("https://a.com/", schemeGuessed = false, isSearch = false)
    private val guessedTransaction =
        NavigationTransaction(1, NavigationOrigin.APP, "a.com", "https://a.com/", schemeGuessed = true)

    @Test
    fun guessedAddressStartsOnHttpWhenHttpWasRemembered() {
        assertEquals("http://a.com/", SchemePolicy.initialUrl(guessed, Scheme.HTTP))
    }

    @Test
    fun typedSchemeIsKeptEvenWithHttpRemembered() {
        assertEquals("https://a.com/", SchemePolicy.initialUrl(typed, Scheme.HTTP))
    }

    @Test
    fun guessedAddressStaysHttpsWithoutMemory() {
        assertEquals("https://a.com/", SchemePolicy.initialUrl(guessed, null))
    }

    @Test
    fun connectionFailureOnGuessedHttpsFallsBackToHttp() {
        assertEquals("http://a.com/", SchemePolicy.fallbackUrl(guessedTransaction, NavigationFailure.ConnectionRefused, false))
    }

    @Test
    fun fallbackHappensOnlyOnce() {
        val fellBack = guessedTransaction.copy(fellBackToHttp = true)
        assertNull(SchemePolicy.fallbackUrl(fellBack, NavigationFailure.DnsFailure, false))
    }

    @Test
    fun noFallbackWhenPinnedTypedOrNotConnectionLevel() {
        assertNull(SchemePolicy.fallbackUrl(guessedTransaction, NavigationFailure.SslError, true))
        assertNull(SchemePolicy.fallbackUrl(guessedTransaction.copy(schemeGuessed = false), NavigationFailure.SslError, false))
        assertNull(SchemePolicy.fallbackUrl(guessedTransaction, NavigationFailure.Timeout, false))
    }

    @Test
    fun noFallbackWhenTheRequestWasAlreadyHttp() {
        val http = guessedTransaction.copy(requestedUrl = "http://a.com/")
        assertNull(SchemePolicy.fallbackUrl(http, NavigationFailure.ConnectionRefused, false))
    }

    @Test
    fun rememberedSchemeIsTheFinalOneOnlyWhenGuessed() {
        assertEquals(Scheme.HTTP, SchemePolicy.schemeToRemember(guessedTransaction, "http://a.com/"))
        assertNull(SchemePolicy.schemeToRemember(guessedTransaction.copy(schemeGuessed = false), "http://a.com/"))
    }

    @Test
    fun onlyHttpIsInsecure() {
        assertTrue(SchemePolicy.isInsecure("HTTP://a.com/"))
        assertFalse(SchemePolicy.isInsecure("https://a.com/"))
        assertFalse(SchemePolicy.isInsecure("about:blank"))
    }
}
