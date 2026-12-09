package com.egadwys.hishoot.editor;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Cangkang WebView untuk editor template HiShoot (assets/index.html).
 * - Pemilih berkas: dibuka lewat Storage Access Framework (tanpa izin penyimpanan).
 * - Simpan berkas: JavaScript mengirim data per potongan, lalu pengguna memilih lokasi simpan.
 */
public class MainActivity extends Activity {

    private static final int REQ_PICK = 1001;
    private static final int REQ_SAVE = 1002;

    private WebView web;
    private ValueCallback<Uri[]> pickCallback;

    private File exportFile;
    private FileOutputStream exportOut;
    private String exportName = "template.htz";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setBuiltInZoomControls(false);
        s.setSupportZoom(false);
        s.setMediaPlaybackRequiresUserGesture(true);

        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (pickCallback != null) {
                    pickCallback.onReceiveValue(null);
                }
                pickCallback = callback;

                StringBuilder accept = new StringBuilder();
                String[] types = params.getAcceptTypes();
                if (types != null) {
                    for (String t : types) {
                        accept.append(t).append(',');
                    }
                }
                String a = accept.toString();
                boolean imageOnly = a.contains("image/") && !a.contains("zip")
                        && !a.contains("htz") && !a.contains("octet");

                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType(imageOnly ? "image/*" : "*/*");
                try {
                    startActivityForResult(Intent.createChooser(intent, null), REQ_PICK);
                } catch (Exception e) {
                    pickCallback = null;
                    callback.onReceiveValue(null);
                    return false;
                }
                return true;
            }
        });

        web.addJavascriptInterface(new Bridge(), "HiShootAndroid");
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_PICK) {
            ValueCallback<Uri[]> cb = pickCallback;
            pickCallback = null;
            if (cb == null) {
                return;
            }
            Uri uri = (resultCode == RESULT_OK && data != null) ? data.getData() : null;
            cb.onReceiveValue(uri != null ? new Uri[]{uri} : null);

        } else if (requestCode == REQ_SAVE) {
            File src = exportFile;
            Uri dest = (resultCode == RESULT_OK && data != null) ? data.getData() : null;
            if (src == null || dest == null) {
                if (src != null) {
                    src.delete();
                }
                notifyJs("cancelled");
                return;
            }
            try (InputStream in = new FileInputStream(src);
                 OutputStream out = getContentResolver().openOutputStream(dest)) {
                if (out == null) {
                    throw new IOException("Tujuan tidak bisa ditulis");
                }
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
                out.flush();
                Toast.makeText(this, "Tersimpan: " + exportName, Toast.LENGTH_SHORT).show();
                notifyJs("saved");
            } catch (Exception e) {
                Toast.makeText(this, "Gagal menyimpan: " + e.getMessage(), Toast.LENGTH_LONG).show();
                notifyJs("error");
            } finally {
                src.delete();
                exportFile = null;
            }
        }
    }

    private void notifyJs(final String status) {
        web.post(new Runnable() {
            @Override
            public void run() {
                web.evaluateJavascript(
                        "window.__androidSaveDone && window.__androidSaveDone('" + status + "')", null);
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (pickCallback != null) {
            pickCallback.onReceiveValue(null);
            pickCallback = null;
        }
        closeQuietly();
        if (web != null) {
            web.removeJavascriptInterface("HiShootAndroid");
            web.destroy();
        }
        super.onDestroy();
    }

    private void closeQuietly() {
        if (exportOut != null) {
            try {
                exportOut.close();
            } catch (IOException ignored) {
                // abaikan
            }
            exportOut = null;
        }
    }

    /** Jembatan JavaScript. Metode ini dipanggil dari thread latar belakang WebView. */
    private class Bridge {

        @JavascriptInterface
        public void begin(String filename) throws IOException {
            closeQuietly();
            exportName = (filename == null || filename.trim().isEmpty()) ? "template.htz" : filename;
            exportFile = new File(getCacheDir(), "export.tmp");
            exportOut = new FileOutputStream(exportFile, false);
        }

        @JavascriptInterface
        public void chunk(String base64) throws IOException {
            if (exportOut != null) {
                exportOut.write(Base64.decode(base64, Base64.DEFAULT));
            }
        }

        @JavascriptInterface
        public void finish() {
            closeQuietly();
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType(exportName.endsWith(".json") ? "application/json" : "application/octet-stream");
                    i.putExtra(Intent.EXTRA_TITLE, exportName);
                    try {
                        startActivityForResult(i, REQ_SAVE);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Tidak ada aplikasi pemilih lokasi simpan",
                                Toast.LENGTH_LONG).show();
                        notifyJs("error");
                    }
                }
            });
        }

        @JavascriptInterface
        public void copy(final String text) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("template.json", text));
                        Toast.makeText(MainActivity.this, "Disalin", Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }
    }
}
