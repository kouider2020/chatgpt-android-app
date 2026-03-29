package com.example.mynewapp;

import androidx.appcompat.app.AppCompatActivity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {
    private ArrayList<String> messages = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private WebView webView;
    private EditText messageInput;
    private Button sendButton;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean isWaitingForResponse = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        ListView listView = findViewById(R.id.chatListView);
        messageInput = findViewById(R.id.messageInput);
        sendButton = findViewById(R.id.sendButton);
        webView = findViewById(R.id.automationWebView);

        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, messages);
        listView.setAdapter(adapter);

        setupWebView();

        sendButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMessage();
            }
        });
    }

    private void setupWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setUserAgentString("Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");

        webView.addJavascriptInterface(new WebAppInterface(), "Android");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                Log.d("ChatGPT", "Page finished loading: " + url);
            }
        });

        webView.loadUrl("https://chatgpt.com");
    }

    private void sendMessage() {
        String userText = messageInput.getText().toString().trim();
        if (userText.isEmpty()) return;

        messages.add("You: " + userText);
        adapter.notifyDataSetChanged();
        messageInput.setText("");

        // Inject JS to type and press Enter
        String js = "(function() {" +
                "  const textarea = document.querySelector('#prompt-textarea');" +
                "  if (textarea) {" +
                "    textarea.value = '" + userText.replace("'", "\\'") + "';" +
                "    textarea.dispatchEvent(new Event('input', { bubbles: true }));" +
                "    const enterEvent = new KeyboardEvent('keydown', { " +
                "      bubbles: true, cancelable: true, key: 'Enter', code: 'Enter', keyCode: 13 " +
                "    });" +
                "    textarea.dispatchEvent(enterEvent);" +
                "    // Alternatively, try clicking the send button" +
                "    const sendBtn = document.querySelector('button[data-testid=\"send-button\"]');" +
                "    if (sendBtn) sendBtn.click();" +
                "  }" +
                "})();";
        webView.evaluateJavascript(js, null);

        isWaitingForResponse = true;
        pollForResponse();
    }

    private void pollForResponse() {
        if (!isWaitingForResponse) return;

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                String js = "(function() {" +
                        "  const messages = document.querySelectorAll('.markdown');" +
                        "  if (messages.length > 0) {" +
                        "    const lastMessage = messages[messages.length - 1].innerText;" +
                        "    Android.onResponse(lastMessage);" +
                        "  }" +
                        "})();";
                webView.evaluateJavascript(js, null);
                if (isWaitingForResponse) pollForResponse();
            }
        }, 3000);
    }

    public class WebAppInterface {
        @JavascriptInterface
        public void onResponse(final String response) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    // Simple logic: if response changed significantly, update UI
                    if (messages.isEmpty() || !messages.get(messages.size() - 1).equals("ChatGPT: " + response)) {
                        if (isWaitingForResponse) {
                            messages.add("ChatGPT: " + response);
                            isWaitingForResponse = false;
                        } else {
                            // Update last message if it's still being "typed"
                            messages.set(messages.size() - 1, "ChatGPT: " + response);
                        }
                        adapter.notifyDataSetChanged();
                    }
                }
            });
        }
    }
}
