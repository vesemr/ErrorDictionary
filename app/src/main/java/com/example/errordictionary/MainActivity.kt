package com.example.errordictionary;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.SearchView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private ErrorAdapter adapter;
    private RecyclerView recyclerView;
    private TextView tvResultCount;
    private TextView tvEmptyState;
    private String currentQuery = "";
    private String currentCategory = "ALL";
    private List<Button> categoryButtons;
    private Set<String> cachedFavorites;
    private AlertDialog activeDialog;

    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor();
    private TextToSpeech textToSpeech;
    private volatile boolean isTtsReady = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        SearchView searchView = findViewById(R.id.searchView);
        recyclerView = findViewById(R.id.recyclerViewErrors);
        tvResultCount = findViewById(R.id.tvResultCount);
        tvEmptyState = findViewById(R.id.tvEmptyState);

        cachedFavorites = FavoritesHelper.getFavorites(this);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ErrorAdapter(new ArrayList<>(), cachedFavorites, this::showErrorDetailDialog);
        recyclerView.setAdapter(adapter);

        setupCategoryFilters();
        loadDataInBackground();
        initTextToSpeech();

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                currentQuery = query;
                applyFilters();
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                currentQuery = newText;
                applyFilters();
                return true;
            }
        });
    }

    private void loadDataInBackground() {
        bgExecutor.execute(() -> {
            List<ErrorItem> loadedList = JsonHelper.loadErrorsFromAssets(getApplicationContext());
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    adapter = new ErrorAdapter(loadedList, cachedFavorites, this::showErrorDetailDialog);
                    recyclerView.setAdapter(adapter);
                    applyFilters();
                }
            });
        });
    }

    private void initTextToSpeech() {
        textToSpeech = new TextToSpeech(getApplicationContext(), status -> {
            if (status == TextToSpeech.SUCCESS) {
                bgExecutor.execute(() -> {
                    try {
                        if (textToSpeech != null) {
                            int result = textToSpeech.setLanguage(Locale.US);
                            isTtsReady = (result != TextToSpeech.LANG_MISSING_DATA
                                    && result != TextToSpeech.LANG_NOT_SUPPORTED);
                        }
                    } catch (Exception ignored) {
                        isTtsReady = false;
                    }
                });
            }
        });
    }

    private void speakEnglishText(String text) {
        if (!isTtsReady || textToSpeech == null) {
            Toast.makeText(this, "İngilizce ses motoru hazırlanıyor veya cihazda desteklenmiyor", Toast.LENGTH_SHORT).show();
            return;
        }
        bgExecutor.execute(() -> {
            try {
                if (textToSpeech != null) {
                    textToSpeech.stop();
                    textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ERROR_TTS_ID");
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void stopTtsAsync() {
        bgExecutor.execute(() -> {
            try {
                if (textToSpeech != null) {
                    textToSpeech.stop();
                }
            } catch (Exception ignored) {
            }
        });
    }

    private void setupCategoryFilters() {
        Button btnAll = findViewById(R.id.btnCatAll);
        Button btnFav = findViewById(R.id.btnCatFav);
        Button btnRuntime = findViewById(R.id.btnCatRuntime);
        Button btnWeb = findViewById(R.id.btnCatWeb);
        Button btnDb = findViewById(R.id.btnCatDb);
        Button btnNetwork = findViewById(R.id.btnCatNetwork);
        Button btnSyntax = findViewById(R.id.btnCatSyntax);
        Button btnAndroidGit = findViewById(R.id.btnCatAndroidGit);
        Button btnOsDocker = findViewById(R.id.btnCatOsDocker);

        categoryButtons = Arrays.asList(
                btnAll, btnFav, btnRuntime, btnWeb, btnDb, btnNetwork, btnSyntax, btnAndroidGit, btnOsDocker
        );

        btnAll.setOnClickListener(v -> selectCategory("ALL", btnAll));
        btnFav.setOnClickListener(v -> selectCategory("FAVORITES", btnFav));
        btnRuntime.setOnClickListener(v -> selectCategory("Runtime", btnRuntime));
        btnWeb.setOnClickListener(v -> selectCategory("Web / HTTP", btnWeb));
        btnDb.setOnClickListener(v -> selectCategory("Database / SQL", btnDb));
        btnNetwork.setOnClickListener(v -> selectCategory("Network", btnNetwork));
        btnSyntax.setOnClickListener(v -> selectCategory("Syntax & Build", btnSyntax));
        btnAndroidGit.setOnClickListener(v -> selectCategory("Android & Git", btnAndroidGit));
        btnOsDocker.setOnClickListener(v -> selectCategory("OS & Docker", btnOsDocker));

        highlightSelectedButton(btnAll);
    }

    private void selectCategory(String category, Button selectedBtn) {
        currentCategory = category;
        highlightSelectedButton(selectedBtn);
        applyFilters();
    }

    private void highlightSelectedButton(Button activeBtn) {
        for (Button btn : categoryButtons) {
            if (btn == activeBtn) {
                btn.setBackgroundColor(Color.parseColor("#0284C7"));
                btn.setTextColor(Color.WHITE);
            } else {
                btn.setBackgroundColor(Color.parseColor("#E2E8F0"));
                btn.setTextColor(Color.parseColor("#1E293B"));
            }
        }
    }

    private void applyFilters() {
        int count = adapter.filter(currentQuery, currentCategory, cachedFavorites);
        updateListState(count);
    }

    private void updateListState(int count) {
        tvResultCount.setText(count + " kayıt listeleniyor");
        if (count == 0) {
            tvEmptyState.setVisibility(View.VISIBLE);
            recyclerView.setVisibility(View.GONE);
        } else {
            tvEmptyState.setVisibility(View.GONE);
            recyclerView.setVisibility(View.VISIBLE);
        }
    }

    private void showErrorDetailDialog(ErrorItem item) {
        if (activeDialog != null && activeDialog.isShowing()) {
            activeDialog.dismiss();
        }

        View view = LayoutInflater.from(this).inflate(R.layout.dialog_error_detail, null);

        TextView tvCode = view.findViewById(R.id.tvDetailCode);
        TextView tvCat = view.findViewById(R.id.tvDetailCategory);
        TextView tvEnDef = view.findViewById(R.id.tvDetailEnDefinition);
        Button btnSpeakEn = view.findViewById(R.id.btnSpeakEn);
        TextView tvTrCause = view.findViewById(R.id.tvDetailTrCause);
        TextView tvTrSolution = view.findViewById(R.id.tvDetailTrSolution);
        TextView tvSnippet = view.findViewById(R.id.tvDetailCodeSnippet);
        Button btnToggleFav = view.findViewById(R.id.btnToggleFavorite);
        Button btnShare = view.findViewById(R.id.btnShareError);
        Button btnCopy = view.findViewById(R.id.btnCopyCode);
        Button btnClose = view.findViewById(R.id.btnCloseDialog);

        tvCode.setText(item.getCode());
        tvCat.setText(item.getCategory());
        tvEnDef.setText(item.getEnDefinition());
        tvTrCause.setText(item.getTrRootCause());
        tvTrSolution.setText(item.getTrSolution());
        tvSnippet.setText(item.getCodeExample());

        updateFavoriteButtonStyle(btnToggleFav, cachedFavorites.contains(item.getCode()));

        activeDialog = new AlertDialog.Builder(this)
                .setView(view)
                .create();

        btnSpeakEn.setOnClickListener(v ->
                speakEnglishText(item.getCode() + ". " + item.getEnDefinition())
        );

        btnToggleFav.setOnClickListener(v -> {
            boolean isNowFav = FavoritesHelper.toggleFavorite(this, item.getCode());
            if (isNowFav) {
                cachedFavorites.add(item.getCode());
            } else {
                cachedFavorites.remove(item.getCode());
            }
            updateFavoriteButtonStyle(btnToggleFav, isNowFav);
            applyFilters();
            Toast.makeText(this,
                    isNowFav ? "Favorilere eklendi" : "Favorilerden çıkarıldı",
                    Toast.LENGTH_SHORT).show();
        });

        btnShare.setOnClickListener(v -> {
            String shareText = "Hata: " + item.getCode() + " (" + item.getCategory() + ")\n\n"
                    + "EN Definition: " + item.getEnDefinition() + "\n\n"
                    + "Kök Neden: " + item.getTrRootCause() + "\n\n"
                    + "Çözüm:\n" + item.getTrSolution();
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, item.getCode());
            shareIntent.putExtra(Intent.EXTRA_TEXT, shareText);
            startActivity(Intent.createChooser(shareIntent, "Hata Çözümünü Paylaş"));
        });

        btnCopy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = ClipData.newPlainText("Error Log", item.getCode() + "\n" + item.getEnDefinition());
            if (clipboard != null) {
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this, "Hata tanımı panoya kopyalandı", Toast.LENGTH_SHORT).show();
            }
        });

        btnClose.setOnClickListener(v -> activeDialog.dismiss());
        activeDialog.setOnDismissListener(d -> stopTtsAsync());
        activeDialog.show();
    }

    private void updateFavoriteButtonStyle(Button btn, boolean isFavorite) {
        if (isFavorite) {
            btn.setText("★ Favoride");
            btn.setBackgroundColor(Color.parseColor("#FEF3C7"));
            btn.setTextColor(Color.parseColor("#B45309"));
        } else {
            btn.setText("☆ Favoriye Ekle");
            btn.setBackgroundColor(Color.parseColor("#E2E8F0"));
            btn.setTextColor(Color.parseColor("#0F172A"));
        }
    }

    @Override
    protected void onDestroy() {
        if (activeDialog != null && activeDialog.isShowing()) {
            activeDialog.dismiss();
        }
        if (textToSpeech != null) {
            try {
                textToSpeech.stop();
                textToSpeech.shutdown();
            } catch (Exception ignored) {
            }
        }
        bgExecutor.shutdownNow();
        super.onDestroy();
    }
}