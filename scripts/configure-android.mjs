import fs from 'node:fs';
import path from 'node:path';

const rootDir = process.cwd();
const androidDir = path.join(rootDir, 'android');
const manifestPath = path.join(androidDir, 'app', 'src', 'main', 'AndroidManifest.xml');
const mainActivityPath = path.join(
  androidDir,
  'app',
  'src',
  'main',
  'java',
  'com',
  'chatvid',
  'generator',
  'MainActivity.java'
);

if (!fs.existsSync(manifestPath)) {
  console.error(`AndroidManifest.xml not found at ${manifestPath}. Run "npx cap add android" first.`);
  process.exit(1);
}

// 1. Ensure permissions for media picker compatibility & Downloads saving on legacy Android
let manifest = fs.readFileSync(manifestPath, 'utf8');
const requiredPermissions = [
  '<uses-permission android:name="android.permission.INTERNET" />',
  '<uses-permission android:name="android.permission.READ_MEDIA_IMAGES" />',
  '<uses-permission android:name="android.permission.READ_MEDIA_VIDEO" />',
  '<uses-permission android:name="android.permission.READ_MEDIA_AUDIO" />',
  '<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />',
  '<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="29" />'
];

const missingPerms = requiredPermissions.filter((perm) => {
  const nameMatch = perm.match(/android:name="([^"]+)"/);
  return nameMatch && !manifest.includes(nameMatch[1]);
});

if (missingPerms.length > 0) {
  manifest = manifest.replace(
    '</manifest>',
    `    ${missingPerms.join('\n    ')}\n</manifest>`
  );
}

if (!manifest.includes('android:requestLegacyExternalStorage')) {
  manifest = manifest.replace(
    '<application',
    '<application\n        android:requestLegacyExternalStorage="true"'
  );
}

fs.writeFileSync(manifestPath, manifest, 'utf8');
console.log('Configured AndroidManifest.xml permissions.');

// 2. Configure MainActivity.java for WebView media autoplay & Blob download handling
const mainActivitySource = `package com.chatvid.generator;

import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Toast;

import com.getcapacitor.BridgeActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WebView webView = getBridge().getWebView();
        if (webView != null) {
            WebSettings settings = webView.getSettings();
            settings.setMediaPlaybackRequiresUserGesture(false);
            settings.setAllowFileAccess(true);
            settings.setAllowContentAccess(true);

            webView.addJavascriptInterface(new AndroidBlobBridge(), "AndroidBlobBridge");

            // Fallback listener if a standard <a href="blob:..."> download is triggered
            webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) -> {
                if (url != null && url.startsWith("blob:")) {
                    String fileName = "chatvid_overlay_" + System.currentTimeMillis() +
                        (mimeType != null && mimeType.contains("mp4") ? ".mp4" : ".webm");
                    String js =
                        "(function(){" +
                        "  fetch('" + url + "').then(r=>r.blob()).then(b=>{" +
                        "    const rd=new FileReader();" +
                        "    rd.onloadend=function(){" +
                        "      window.AndroidBlobBridge.saveBase64File(rd.result,'" + fileName + "','" + (mimeType != null ? mimeType : "video/webm") + "');" +
                        "    };" +
                        "    rd.readAsDataURL(b);" +
                        "  });" +
                        "})();";
                    webView.evaluateJavascript(js, null);
                }
            });
        }
    }

    public class AndroidBlobBridge {
        @JavascriptInterface
        public String saveBase64File(String dataUrl, String fileName, String mimeType) {
            try {
                int markerIdx = dataUrl.indexOf(";base64,");
                String rawBase64 = markerIdx >= 0
                    ? dataUrl.substring(markerIdx + 8)
                    : dataUrl.substring(dataUrl.lastIndexOf(',') + 1);
                String base64 = rawBase64.replaceAll("\\\\s+", "");
                byte[] bytes = Base64.decode(base64, Base64.DEFAULT);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                    values.put(MediaStore.Downloads.MIME_TYPE, mimeType);
                    values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ChatVid Studio");
                    values.put(MediaStore.Downloads.IS_PENDING, 1);

                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                    if (uri != null) {
                        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                            if (out != null) out.write(bytes);
                        }
                        values.clear();
                        values.put(MediaStore.Downloads.IS_PENDING, 0);
                        getContentResolver().update(uri, values, null, null);
                        runOnUiThread(() -> Toast.makeText(
                            MainActivity.this,
                            "Saved to Downloads/ChatVid Studio/" + fileName,
                            Toast.LENGTH_LONG
                        ).show());
                        return uri.toString();
                    }
                } else {
                    File downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    File appDir = new File(downloads, "ChatVid Studio");
                    if (!appDir.exists()) appDir.mkdirs();
                    File outFile = new File(appDir, fileName);
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        fos.write(bytes);
                    }
                    runOnUiThread(() -> Toast.makeText(
                        MainActivity.this,
                        "Saved: " + outFile.getAbsolutePath(),
                        Toast.LENGTH_LONG
                    ).show());
                    return outFile.getAbsolutePath();
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(
                    MainActivity.this,
                    "Save error: " + e.getMessage(),
                    Toast.LENGTH_LONG
                ).show());
            }
            return "";
        }
    }
}
`;

fs.mkdirSync(path.dirname(mainActivityPath), { recursive: true });
fs.writeFileSync(mainActivityPath, mainActivitySource, 'utf8');
console.log('Configured MainActivity.java with AndroidBlobBridge and WebView media support.');
