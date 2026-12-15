package com.vesemr.errordictionary

import android.content.Context
import com.vesemr.errordictionary.data.local.ErrorEntity
import com.vesemr.errordictionary.data.repository.ErrorRepository
import org.json.JSONArray
import java.nio.charset.StandardCharsets

object JsonHelper {

    /**
     * Faz 1 uyumluluk metodu: Room veritabanını başlatır, eski favorileri aktarır
     * ve tüm hata kayıtlarını Room üzerinden döndürür.
     */
    @JvmStatic
    fun loadErrorsFromAssets(context: Context): List<ErrorItem> {
        return ErrorRepository.getInstance(context).syncAndGetAllErrorsBlocking()
    }

    fun parseErrorEntitiesFromAssets(context: Context): List<ErrorEntity> {
        val list = mutableListOf<ErrorEntity>()
        try {
            val jsonString = context.assets.open("errors.json").bufferedReader(StandardCharsets.UTF_8).use {
                it.readText()
            }
            val jsonArray = JSONArray(jsonString)

            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.optJSONObject(i) ?: continue
                val code = obj.optString("code", "").trim()
                if (code.isEmpty()) continue

                list.add(
                    ErrorEntity(
                        code = code,
                        category = obj.optString("category", "General").trim(),
                        enDefinition = obj.optString("en_definition", "").trim(),
                        trRootCause = obj.optString("tr_root_cause", "").trim(),
                        trSolution = obj.optString("tr_solution", "").trim(),
                        codeExample = obj.optString("code_example", "").trim()
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return list
    }
}
