package com.vesemr.errordictionary

import com.vesemr.errordictionary.data.repository.ErrorRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ErrorSearchRankingTest {

    private val sampleItems = listOf(
        ErrorItem(
            code = "NullPointerException",
            category = "Runtime",
            enDefinition = "Thrown when an application attempts to use null in a case where an object is required.",
            trRootCause = "Bellekte örneği oluşturulmamış nesneye erişilmeye çalışılması.",
            trSolution = "Nesneyi başlatın ve null kontrolü ekleyin.",
            codeExample = "val len = text?.length ?: 0",
            isFavorite = true
        ),
        ErrorItem(
            code = "ERR_CONNECTION_REFUSED",
            category = "Network",
            enDefinition = "The target machine actively refused the network connection.",
            trRootCause = "Hedef sunucu veya port bağlantıyı reddetti.",
            trSolution = "Sunucu servisinin çalıştığını ve güvenlik duvarı kurallarını doğrulayın.",
            codeExample = "curl -v http://localhost:8080",
            isFavorite = false
        ),
        ErrorItem(
            code = "HTTP 404 Not Found",
            category = "Web / HTTP",
            enDefinition = "The requested resource could not be found on the server.",
            trRootCause = "İstenen URL adresi sunucuda mevcut değil.",
            trSolution = "Endpoint yolunu ve yönlendirme tanımlarını kontrol edin.",
            codeExample = "GET /api/v1/users -> 404",
            isFavorite = false
        )
    )

    @Test
    fun exactAndPrefixCodeMatches_rankHigherThanDescriptionMatches() {
        val results = ErrorRepository.rankErrors(
            source = sampleItems,
            query = "NullPointer",
            category = "ALL"
        )
        assertEquals(1, results.size)
        assertEquals("NullPointerException", results.first().code)
    }

    @Test
    fun turkishCharacterNormalization_matchesAsciiAndTurkishQueries() {
        val results = ErrorRepository.rankErrors(
            source = sampleItems,
            query = "baglantiyi reddetti",
            category = "ALL"
        )
        assertEquals(1, results.size)
        assertEquals("ERR_CONNECTION_REFUSED", results.first().code)
    }

    @Test
    fun delimiterTolerance_matchesUnderscoreSeparatedErrorCodes() {
        val results = ErrorRepository.rankErrors(
            source = sampleItems,
            query = "err connection refused",
            category = "ALL"
        )
        assertEquals(1, results.size)
        assertEquals("ERR_CONNECTION_REFUSED", results.first().code)
    }

    @Test
    fun categoryAndFavoritesFiltering_returnsOnlyMatchingItems() {
        val favOnly = ErrorRepository.rankErrors(
            source = sampleItems,
            query = "",
            category = "FAVORITES"
        )
        assertEquals(1, favOnly.size)
        assertEquals("NullPointerException", favOnly.first().code)

        val networkOnly = ErrorRepository.rankErrors(
            source = sampleItems,
            query = "",
            category = "Network"
        )
        assertEquals(1, networkOnly.size)
        assertTrue(networkOnly.all { it.category == "Network" })
    }
}