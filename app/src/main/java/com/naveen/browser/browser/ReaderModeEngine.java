package com.naveen.browser.browser;

import android.content.Context;
import android.webkit.WebView;

import java.io.File;

/**
 * Distraction-free Reader Mode and Offline Page Archiver engine.
 * Supports customizable typography, Light/Sepia/Dark themes, and MHTML archiving.
 */
public final class ReaderModeEngine {

    public static final int THEME_LIGHT = 0;
    public static final int THEME_SEPIA = 1;
    public static final int THEME_DARK = 2;

    private ReaderModeEngine() {}

    /** Injects Reader Mode extraction & styling into the active WebView. */
    public static String buildReaderScript(int fontSizeSp, int themeMode) {
        String bg = "#FFFFFF";
        String fg = "#1F2937";
        String link = "#1A73E8";
        if (themeMode == THEME_SEPIA) {
            bg = "#F4ECD8";
            fg = "#433422";
            link = "#8B4513";
        } else if (themeMode == THEME_DARK) {
            bg = "#1A1C1E";
            fg = "#E2E8F0";
            link = "#8AB4F8";
        }

        return "(function(){" +
                "if(!window.__deerOneOriginalHtml){window.__deerOneOriginalHtml=document.documentElement.innerHTML;}" +
                "var title=document.title||'Article';" +
                "var article=document.querySelector('article');" +
                "if(!article){" +
                "  var c=document.querySelectorAll('main,section,div');" +
                "  var best=null,max=0;" +
                "  for(var i=0;i<c.length;i++){var p=c[i].querySelectorAll('p').length;if(p>max){max=p;best=c[i];}}" +
                "  article=best||document.body;" +
                "}" +
                "var clone=article.cloneNode(true);" +
                "var junk=clone.querySelectorAll('script,style,iframe,nav,footer,header,aside,noscript,.ads,.advertisement');" +
                "for(var j=0;j<junk.length;j++){junk[j].remove();}" +
                "document.body.innerHTML='<div id=\"deerone-reader-root\" style=\"max-width:720px;margin:0 auto;padding:24px 20px 64px;" +
                "font-family:Georgia,serif;line-height:1.75;font-size:" + fontSizeSp + "px;color:" + fg + ";background:" + bg + ";\">" +
                "<h1 style=\"font-family:-apple-system,sans-serif;line-height:1.25;margin-bottom:20px;\">' + title + '</h1>' + clone.innerHTML + '</div>';" +
                "document.body.style.backgroundColor='" + bg + "';" +
                "document.body.style.margin='0';" +
                "var links=document.querySelectorAll('#deerone-reader-root a');for(var k=0;k<links.length;k++){links[k].style.color='" + link + "';}" +
                "})();";
    }

    /** Saves the current WebView page as an offline MHTML archive in app internal storage. */
    public static void saveOfflineArchive(Context context, WebView webView, String title, ArchiveCallback callback) {
        if (webView == null) return;
        File dir = new File(context.getFilesDir(), "offline_pages");
        if (!dir.exists()) dir.mkdirs();
        String safeName = (title != null ? title : "page").replaceAll("[^a-zA-Z0-9._-]", "_");
        if (safeName.length() > 40) safeName = safeName.substring(0, 40);
        File target = new File(dir, safeName + "_" + System.currentTimeMillis() + ".mht");
        webView.saveWebArchive(target.getAbsolutePath(), false, value -> {
            if (callback != null) {
                callback.onSaved(value);
            }
        });
    }

    public interface ArchiveCallback {
        void onSaved(String archivePath);
    }
}
