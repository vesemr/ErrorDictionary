package com.vesemr.errordictionary

import org.json.JSONArray
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ErrorDataIntegrityTest {

    private val allowedCategories = setOf(
        "Runtime",
        "Web / HTTP",
        "Database / SQL",
        "Network",
        "Syntax & Build",
        "Android & Git",
        "OS & Docker"
    )

    private fun resolveErrorsJsonFile(): File {
        val candidates = listOf(
            File("src/main/assets/errors.json"),
            File("app/src/main/assets/errors.json")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("errors.json bulunamadı. Kontrol edilen yollar: ${candidates.map { it.absolutePath }}")
    }

    @Test
    fun errorsJson_isValidNonEmptyAndHasNoMissingCoreFields() {
        val file = resolveErrorsJsonFile()
        val jsonArray = JSONArray(file.readText(Charsets.UTF_8))

        assertTrue("errors.json en az 1 kayıt içermelidir", jsonArray.length() > 0)

        val seenCodes = mutableSetOf<String>()
        val duplicateCodes = mutableListOf<String>()
        val invalidEntries = mutableListOf<String>()
        val unknownCategories = mutableSetOf<String>()

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            val code = obj.optString("code", "").trim()
            val category = obj.optString("category", "").trim()
            val enDef = obj.optString("en_definition", "").trim()
            val trCause = obj.optString("tr_root_cause", "").trim()
            val trSolution = obj.optString("tr_solution", "").trim()

            if (code.isEmpty() || category.isEmpty() || enDef.isEmpty() || trCause.isEmpty() || trSolution.isEmpty()) {
                invalidEntries.add("Index $i (code='$code')")
            }

            if (!seenCodes.add(code.lowercase())) {
                duplicateCodes.add(code)
            }

            if (category !in allowedCategories) {
                unknownCategories.add("$category (code='$code')")
            }
        }

        assertTrue(
            "Eksik zorunlu alana sahip kayıtlar var: $invalidEntries",
            invalidEntries.isEmpty()
        )
        assertTrue(
            "Tekrarlayan hata kodları tespit edildi: $duplicateCodes",
            duplicateCodes.isEmpty()
        )
        assertTrue(
            "Arayüz filtreleriyle eşleşmeyen kategori isimleri var: $unknownCategories",
            unknownCategories.isEmpty()
        )
        assertFalse("Kayıt listesi boş olamaz", seenCodes.isEmpty())
    }
}