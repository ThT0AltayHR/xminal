package com.termux.app.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.RadioGroup;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.termux.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class XminalSettingsActivity extends AppCompatActivity {

    public static final String PREFS_NAME = "XminalSettings";
    public static final String KEY_FONT_SIZE = "font_size";
    public static final String KEY_BG_IMAGE_PATH = "bg_image_path";
    public static final String KEY_TEXT_COLOR = "text_color";
    public static final String KEY_GROQ_API_KEY = "groq_api_key";

    private static final int PICK_IMAGE_REQUEST = 101;

    private SeekBar fontSizeSeekBar;
    private TextView fontSizeLabel;
    private ImageView bgPreview;
    private RadioGroup colorGroup;
    private android.widget.EditText groqApiKeyInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_xminal_settings);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Xminal Settings");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        // Font size
        fontSizeSeekBar = findViewById(R.id.font_size_seekbar);
        fontSizeLabel   = findViewById(R.id.font_size_label);
        int savedFontSize = prefs.getInt(KEY_FONT_SIZE, 16);
        fontSizeSeekBar.setMax(26); // 10..36
        fontSizeSeekBar.setProgress(savedFontSize - 10);
        updateFontSizeLabel(savedFontSize);
        fontSizeSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) { updateFontSizeLabel(p + 10); }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });

        // Background image
        bgPreview = findViewById(R.id.bg_preview);
        String savedBg = prefs.getString(KEY_BG_IMAGE_PATH, null);
        if (savedBg != null) {
            File f = new File(savedBg);
            if (f.exists()) bgPreview.setImageBitmap(BitmapFactory.decodeFile(savedBg));
        }
        Button pickBgButton  = findViewById(R.id.pick_bg_button);
        Button clearBgButton = findViewById(R.id.clear_bg_button);
        pickBgButton.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            startActivityForResult(intent, PICK_IMAGE_REQUEST);
        });
        clearBgButton.setOnClickListener(v -> {
            prefs.edit().remove(KEY_BG_IMAGE_PATH).apply();
            bgPreview.setImageResource(0);
            Toast.makeText(this, "Background cleared. Restart terminal to apply.", Toast.LENGTH_SHORT).show();
        });

        // Text color
        colorGroup = findViewById(R.id.color_group);
        setColorRadioSelection(prefs.getString(KEY_TEXT_COLOR, "#00FF00"));

        // Groq API key
        groqApiKeyInput = findViewById(R.id.groq_api_key_input);
        groqApiKeyInput.setText(prefs.getString(KEY_GROQ_API_KEY, ""));

        // AI assistant launch
        Button aiButton = findViewById(R.id.ai_assistant_button);
        aiButton.setOnClickListener(v -> {
            String apiKey = groqApiKeyInput.getText().toString().trim();
            if (apiKey.isEmpty()) {
                Toast.makeText(this, "Please enter your Groq API key first", Toast.LENGTH_LONG).show();
                return;
            }
            prefs.edit().putString(KEY_GROQ_API_KEY, apiKey).apply();
            Intent intent = new Intent(this, AiAssistantActivity.class);
            intent.putExtra("groq_api_key", apiKey);
            startActivity(intent);
        });

        // Save
        Button saveButton = findViewById(R.id.save_settings_button);
        saveButton.setOnClickListener(v -> saveSettings());
    }

    private void updateFontSizeLabel(int size) {
        fontSizeLabel.setText("Font Size: " + size + "sp");
    }

    private void setColorRadioSelection(String hexColor) {
        String upper = hexColor.toUpperCase();
        int id;
        switch (upper) {
            case "#FFFFFF":                 id = R.id.color_white;  break;
            case "#FF3333": case "#FF0000": id = R.id.color_red;    break;
            case "#3399FF": case "#0000FF": id = R.id.color_blue;   break;
            case "#FFCC00": case "#FFFF00": id = R.id.color_yellow; break;
            case "#CC00FF": case "#FF00FF": id = R.id.color_purple; break;
            case "#FF8800": case "#FF6600": id = R.id.color_orange; break;
            case "#FF80C0": case "#FF69B4": id = R.id.color_pink;   break;
            case "#00CCFF": case "#00FFFF": id = R.id.color_cyan;   break;
            default:                        id = R.id.color_green;  break;
        }
        colorGroup.check(id);
    }

    private String getSelectedColor() {
        int checkedId = colorGroup.getCheckedRadioButtonId();
        if (checkedId == R.id.color_white)  return "#FFFFFF";
        if (checkedId == R.id.color_red)    return "#FF3333";
        if (checkedId == R.id.color_blue)   return "#3399FF";
        if (checkedId == R.id.color_yellow) return "#FFCC00";
        if (checkedId == R.id.color_purple) return "#CC00FF";
        if (checkedId == R.id.color_orange) return "#FF8800";
        if (checkedId == R.id.color_pink)   return "#FF80C0";
        if (checkedId == R.id.color_cyan)   return "#00CCFF";
        return "#00FF00";
    }

    private void saveSettings() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        int fontSize = fontSizeSeekBar.getProgress() + 10;
        String color = getSelectedColor();
        String apiKey = groqApiKeyInput.getText().toString().trim();
        prefs.edit()
            .putInt(KEY_FONT_SIZE, fontSize)
            .putString(KEY_TEXT_COLOR, color)
            .putString(KEY_GROQ_API_KEY, apiKey)
            .apply();

        // Write Termux color.properties so terminal picks up the foreground color
        try {
            File colorFile = com.termux.shared.termux.TermuxConstants.TERMUX_COLOR_PROPERTIES_FILE;
            if (colorFile.getParentFile() != null && !colorFile.getParentFile().exists())
                colorFile.getParentFile().mkdirs();
            String colorProps = "foreground=" + color + "\n";
            try (FileOutputStream fos = new FileOutputStream(colorFile)) {
                fos.write(colorProps.getBytes("UTF-8"));
            }
        } catch (Exception e) {
            // ignore color write failure
        }

        Toast.makeText(this, "Settings saved! Restart terminal to apply.", Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_IMAGE_REQUEST && resultCode == RESULT_OK && data != null) {
            Uri selectedImage = data.getData();
            try {
                InputStream in = getContentResolver().openInputStream(selectedImage);
                Bitmap bitmap = BitmapFactory.decodeStream(in);
                if (in != null) in.close();
                File outFile = new File(getFilesDir(), "xminal_bg.jpg");
                try (FileOutputStream out = new FileOutputStream(outFile)) {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
                }
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                    .putString(KEY_BG_IMAGE_PATH, outFile.getAbsolutePath()).apply();
                bgPreview.setImageBitmap(bitmap);
                Toast.makeText(this, "Background updated! Restart terminal to apply.", Toast.LENGTH_LONG).show();
            } catch (Exception e) {
                Toast.makeText(this, "Failed to load image: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }

    // Static helpers used by TermuxActivity
    public static int getSavedFontSize(android.content.Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getInt(KEY_FONT_SIZE, 16);
    }

    public static String getSavedBgImagePath(android.content.Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getString(KEY_BG_IMAGE_PATH, null);
    }

    public static String getSavedGroqApiKey(android.content.Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .getString(KEY_GROQ_API_KEY, "");
    }
}
