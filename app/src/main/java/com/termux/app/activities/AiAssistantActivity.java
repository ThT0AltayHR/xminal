package com.termux.app.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.termux.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class AiAssistantActivity extends AppCompatActivity {

    private EditText userInput;
    private TextView chatHistory;
    private ScrollView chatScrollView;
    private Button sendButton;
    private String groqApiKey;
    private final List<JSONObject> conversationHistory = new ArrayList<>();

    private static final String SYSTEM_PROMPT =
        "You are a professional terminal tool developer assistant for Xminal (a Linux terminal app on Android). " +
        "You help users create command-line tools and scripts. When a user describes what they want to build, " +
        "first ask clarifying questions about the programming language (Python, Go, Bash, etc.), " +
        "target functionality, and any specific requirements. Then provide complete, working code " +
        "with clear installation and usage instructions. Always explain what each part of the code does. " +
        "Respond in the same language the user writes in (Turkish or English). " +
        "Community: turkhackteam.org | thtakademi.com.tr | Developers: AltayHR";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_assistant);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Xminal AI Assistant");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        groqApiKey = getIntent().getStringExtra("groq_api_key");
        if (groqApiKey == null || groqApiKey.isEmpty()) {
            groqApiKey = XminalSettingsActivity.getSavedGroqApiKey(this);
        }

        userInput     = findViewById(R.id.ai_user_input);
        chatHistory   = findViewById(R.id.ai_chat_history);
        chatScrollView = findViewById(R.id.ai_chat_scroll);
        sendButton    = findViewById(R.id.ai_send_button);

        try {
            JSONObject systemMsg = new JSONObject();
            systemMsg.put("role", "system");
            systemMsg.put("content", SYSTEM_PROMPT);
            conversationHistory.add(systemMsg);
        } catch (Exception ignored) {}

        appendChat("🤖 Xminal AI",
            "Merhaba! Ben Xminal AI asistanıyım.\n\n" +
            "Size terminal araçları, ağ analiz araçları veya herhangi bir komut satırı uygulaması geliştirmenizde yardımcı olabilirim.\n\n" +
            "Hangi dilde (Python, Go, Bash, vb.) ne tür bir araç yazmak istiyorsunuz?");

        sendButton.setOnClickListener(v -> {
            String message = userInput.getText().toString().trim();
            if (message.isEmpty()) return;
            if (groqApiKey == null || groqApiKey.isEmpty()) {
                Toast.makeText(this, "Groq API key ayarlanmamış. Ayarlara gidin.", Toast.LENGTH_LONG).show();
                return;
            }
            userInput.setText("");
            appendChat("👤 Siz", message);
            sendButton.setEnabled(false);
            sendButton.setText("Düşünüyor...");
            new Thread(() -> sendToGroq(message)).start();
        });
    }

    private void appendChat(String sender, String message) {
        runOnUiThread(() -> {
            String current = chatHistory.getText().toString();
            String newText = (current.isEmpty() ? "" : current + "\n\n") +
                "── " + sender + " ──\n" + message;
            chatHistory.setText(newText);
            chatScrollView.post(() -> chatScrollView.fullScroll(View.FOCUS_DOWN));
        });
    }

    private void sendToGroq(String userMessage) {
        try {
            JSONObject userMsg = new JSONObject();
            userMsg.put("role", "user");
            userMsg.put("content", userMessage);
            conversationHistory.add(userMsg);

            JSONObject requestBody = new JSONObject();
            requestBody.put("model", "llama3-70b-8192");
            requestBody.put("max_tokens", 2048);
            requestBody.put("messages", new JSONArray(conversationHistory));

            URL url = new URL("https://api.groq.com/openai/v1/chat/completions");
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + groqApiKey);
            conn.setDoOutput(true);
            conn.setConnectTimeout(30000);
            conn.setReadTimeout(60000);

            byte[] bodyBytes = requestBody.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bodyBytes);
            }

            int code = conn.getResponseCode();
            if (code != 200) {
                BufferedReader errReader = new BufferedReader(
                    new InputStreamReader(conn.getErrorStream(), StandardCharsets.UTF_8));
                StringBuilder errSb = new StringBuilder();
                String errLine;
                while ((errLine = errReader.readLine()) != null) errSb.append(errLine);
                errReader.close();
                appendChat("🤖 Xminal AI", "API Hatası " + code + ": " + errSb.toString());
                return;
            }

            BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            reader.close();

            JSONObject response = new JSONObject(sb.toString());
            String aiReply = response.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content");

            JSONObject assistantMsg = new JSONObject();
            assistantMsg.put("role", "assistant");
            assistantMsg.put("content", aiReply);
            conversationHistory.add(assistantMsg);

            appendChat("🤖 Xminal AI", aiReply);

        } catch (Exception e) {
            appendChat("🤖 Xminal AI", "Hata: " + e.getMessage());
        } finally {
            runOnUiThread(() -> {
                sendButton.setEnabled(true);
                sendButton.setText("Gönder");
            });
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        onBackPressed();
        return true;
    }
}
