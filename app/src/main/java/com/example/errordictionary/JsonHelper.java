package com.example.errordictionary;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class JsonHelper {

    public static List<ErrorItem> loadErrorsFromAssets(Context context) {
        List<ErrorItem> list = new ArrayList<>();
        try {
            InputStream is = context.getAssets().open("errors.json");
            ByteArrayOutputStream result = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int length;
            while ((length = is.read(buffer)) != -1) {
                result.write(buffer, 0, length);
            }
            is.close();

            String jsonString = result.toString(StandardCharsets.UTF_8.name());
            JSONArray jsonArray = new JSONArray(jsonString);

            for (int i = 0; i < jsonArray.length(); i++) {
                JSONObject obj = jsonArray.getJSONObject(i);
                list.add(new ErrorItem(
                        obj.optString("code", ""),
                        obj.optString("category", "General"),
                        obj.optString("en_definition", ""),
                        obj.optString("tr_root_cause", ""),
                        obj.optString("tr_solution", ""),
                        obj.optString("code_example", "")
                ));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }
}