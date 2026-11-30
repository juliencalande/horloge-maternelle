package eu.calande.horloge;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;

/**
 * L'horloge de la classe dans une application Android : plein écran, écran toujours allumé,
 * fonctionnement sans internet (les fichiers sont dans l'application).
 */
public class MainActivity extends Activity {

    private static final int CHOIX_FICHIER = 1;
    private WebView vue;
    private ValueCallback<Uri[]> rappelFichier;

    @Override
    protected void onCreate(Bundle etat) {
        super.onCreate(etat);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);

        vue = new WebView(this);
        setContentView(vue);

        WebSettings r = vue.getSettings();
        r.setJavaScriptEnabled(true);
        r.setDomStorageEnabled(true);          // sauvegarde des réglages (localStorage)
        r.setAllowFileAccess(true);
        r.setMediaPlaybackRequiresUserGesture(true);
        r.setTextZoom(100);                    // ignore la taille de police système
        r.setSupportZoom(false);
        r.setBuiltInZoomControls(false);

        vue.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return !url.startsWith("file:"); // reste dans l'horloge
            }
        });
        vue.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> rappel, FileChooserParams p) {
                if (rappelFichier != null) rappelFichier.onReceiveValue(null);
                rappelFichier = rappel;
                try {
                    startActivityForResult(p.createIntent(), CHOIX_FICHIER);
                } catch (Exception e) {
                    rappelFichier = null;
                    return false;
                }
                return true;
            }
        });
        vue.addJavascriptInterface(new Pont(), "AndroidHorloge");
        vue.loadUrl("file:///android_asset/www/index.html");
        pleinEcran();
    }

    @Override
    protected void onActivityResult(int code, int resultat, Intent donnees) {
        if (code == CHOIX_FICHIER && rappelFichier != null) {
            rappelFichier.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultat, donnees));
            rappelFichier = null;
        }
        super.onActivityResult(code, resultat, donnees);
    }

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus) pleinEcran();
    }

    private void pleinEcran() {
        vue.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onBackPressed() {
        // Bouton « retour » désactivé : les enfants ne quittent pas l'horloge par accident.
        vue.evaluateJavascript("document.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape'}))", null);
    }

    /** Fonctions appelées depuis l'horloge (JavaScript). */
    private class Pont {
        @JavascriptInterface
        public String enregistrer(String nom, String contenu) {
            try {
                byte[] octets = contenu.getBytes(Charset.forName("UTF-8"));
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.MediaColumns.DISPLAY_NAME, nom);
                    v.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
                    v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    OutputStream o = getContentResolver().openOutputStream(uri);
                    o.write(octets); o.close();
                } else {
                    File dossier = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                    dossier.mkdirs();
                    FileOutputStream o = new FileOutputStream(new File(dossier, nom));
                    o.write(octets); o.close();
                }
                return "Configuration enregistrée dans « Téléchargements » : " + nom;
            } catch (Exception e) {
                return "⚠ Enregistrement impossible : " + e.getMessage();
            }
        }

        @JavascriptInterface
        public void autoriserDemarrage() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    try {
                        if (Build.VERSION.SDK_INT >= 23) {
                            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:" + getPackageName())));
                        }
                    } catch (Exception e) {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName())));
                    }
                }
            });
        }
    }
}
