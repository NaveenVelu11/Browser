package com.naveen.browser.browser;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Environment;
import android.os.Message;
import android.provider.MediaStore;
import android.view.View;
import android.webkit.ConsoleMessage;
import android.webkit.GeolocationPermissions;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.naveen.browser.R;
import com.naveen.browser.model.WebTab;
import com.naveen.browser.utils.PreferenceManager;
import com.naveen.browser.utils.SitePermissionManager;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Production {@link WebChromeClient} handling progress, JS dialogs, multi-file uploads + camera,
 * Geolocation & WebRTC permissions, fullscreen video, popup windows, and JS console logs.
 */
public class BrowserWebChromeClient extends WebChromeClient {

    public interface Callbacks {
        void onProgressChanged(WebTab tab, int progress);
        void onTitleChanged(WebTab tab, String title);
        void onIconChanged(WebTab tab, Bitmap icon);
        boolean onCreatePopupWindow(WebTab parentTab, Message resultMsg);
        void onShowFullscreenView(View view, CustomViewCallback callback);
        void onHideFullscreenView();
        void onLaunchFileChooser(Intent chooserIntent, ValueCallback<Uri[]> callback, Uri cameraPhotoUri);
        void onConsoleLog(String level, String message, String source, int line);
    }

    private static final List<String> CONSOLE_LOGS = Collections.synchronizedList(new ArrayList<>());
    private static final int MAX_CONSOLE_LOGS = 200;

    private final Activity activity;
    private final WebTab tab;
    private final PreferenceManager prefManager;
    private final SitePermissionManager sitePermissionManager;
    private final Callbacks callbacks;

    public BrowserWebChromeClient(Activity activity, WebTab tab, PreferenceManager prefManager,
                                  SitePermissionManager sitePermissionManager, Callbacks callbacks) {
        this.activity = activity;
        this.tab = tab;
        this.prefManager = prefManager;
        this.sitePermissionManager = sitePermissionManager;
        this.callbacks = callbacks;
    }

    public static List<String> getConsoleLogsSnapshot() {
        synchronized (CONSOLE_LOGS) {
            return new ArrayList<>(CONSOLE_LOGS);
        }
    }

    public static void clearConsoleLogs() {
        CONSOLE_LOGS.clear();
    }

    @Override
    public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
        if (prefManager.isBlockPopups() && !isUserGesture) return false;
        return callbacks != null && callbacks.onCreatePopupWindow(tab, resultMsg);
    }

    @Override
    public void onProgressChanged(WebView view, int newProgress) {
        if (callbacks != null) callbacks.onProgressChanged(tab, newProgress);
    }

    @Override
    public void onReceivedTitle(WebView view, String title) {
        tab.setTitle(title);
        if (callbacks != null) callbacks.onTitleChanged(tab, title);
    }

    @Override
    public void onReceivedIcon(WebView view, Bitmap icon) {
        if (callbacks != null) callbacks.onIconChanged(tab, icon);
    }

    @Override
    public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            result.cancel();
            return true;
        }
        new AlertDialog.Builder(activity)
                .setTitle(url)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, (d, w) -> result.confirm())
                .setOnCancelListener(d -> result.cancel())
                .show();
        return true;
    }

    @Override
    public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            result.cancel();
            return true;
        }
        new AlertDialog.Builder(activity)
                .setTitle(url)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, (d, w) -> result.confirm())
                .setNegativeButton(android.R.string.cancel, (d, w) -> result.cancel())
                .setOnCancelListener(d -> result.cancel())
                .show();
        return true;
    }

    @Override
    public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            result.cancel();
            return true;
        }
        EditText input = new EditText(activity);
        input.setText(defaultValue);
        new AlertDialog.Builder(activity)
                .setTitle(url)
                .setMessage(message)
                .setView(input)
                .setPositiveButton(android.R.string.ok, (d, w) -> result.confirm(input.getText().toString()))
                .setNegativeButton(android.R.string.cancel, (d, w) -> result.cancel())
                .setOnCancelListener(d -> result.cancel())
                .show();
        return true;
    }

    @Override
    public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
        if (activity.isFinishing() || activity.isDestroyed() || !prefManager.isLocationEnabled()) {
            callback.invoke(origin, false, false);
            return;
        }
        int state = sitePermissionManager.getPermission(origin, "geolocation");
        if (state == 1) {
            callback.invoke(origin, true, false);
        } else if (state == 2) {
            callback.invoke(origin, false, false);
        } else {
            showPermissionBottomSheet(
                    "Location Access",
                    sitePermissionManager.getHost(origin) + " wants to use your location",
                    remember -> {
                        if (remember) sitePermissionManager.setPermission(origin, "geolocation", 1);
                        callback.invoke(origin, true, false);
                    },
                    remember -> {
                        if (remember) sitePermissionManager.setPermission(origin, "geolocation", 2);
                        callback.invoke(origin, false, false);
                    });
        }
    }

    @Override
    public void onPermissionRequest(PermissionRequest request) {
        if (request == null) return;
        if (activity.isFinishing() || activity.isDestroyed()) {
            request.deny();
            return;
        }
        String origin = request.getOrigin() != null ? request.getOrigin().toString() : "";
        String[] resources = request.getResources();

        boolean wantsCam = false;
        boolean wantsMic = false;
        for (String r : resources) {
            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) wantsCam = true;
            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) wantsMic = true;
        }
        if (!wantsCam && !wantsMic) {
            request.grant(resources);
            return;
        }

        int camState = wantsCam ? sitePermissionManager.getPermission(origin, "camera") : 1;
        int micState = wantsMic ? sitePermissionManager.getPermission(origin, "microphone") : 1;

        if (camState == 2 || micState == 2) {
            request.deny();
        } else if (camState == 1 && micState == 1) {
            request.grant(resources);
        } else {
            String target = wantsCam && wantsMic ? "camera and microphone" : wantsCam ? "camera" : "microphone";
            String msg = sitePermissionManager.getHost(origin) + " wants to use your " + target;
            boolean finalCam = wantsCam;
            boolean finalMic = wantsMic;
            showPermissionBottomSheet(
                    "Site Permission",
                    msg,
                    remember -> {
                        if (remember) {
                            if (finalCam) sitePermissionManager.setPermission(origin, "camera", 1);
                            if (finalMic) sitePermissionManager.setPermission(origin, "microphone", 1);
                        }
                        request.grant(resources);
                    },
                    remember -> {
                        if (remember) {
                            if (finalCam) sitePermissionManager.setPermission(origin, "camera", 2);
                            if (finalMic) sitePermissionManager.setPermission(origin, "microphone", 2);
                        }
                        request.deny();
                    });
        }
    }

    private interface PermDecisionCallback {
        void onDecision(boolean remember);
    }

    private void showPermissionBottomSheet(String title, String message,
                                           PermDecisionCallback onAllow, PermDecisionCallback onBlock) {
        BottomSheetDialog sheet = new BottomSheetDialog(activity);
        View view = activity.getLayoutInflater().inflate(R.layout.dialog_site_permission, null);
        sheet.setContentView(view);

        TextView tvTitle = view.findViewById(R.id.txt_perm_title);
        TextView tvMsg = view.findViewById(R.id.txt_perm_message);
        CheckBox chkRemember = view.findViewById(R.id.chk_perm_remember);
        View btnAllow = view.findViewById(R.id.btn_perm_allow);
        View btnBlock = view.findViewById(R.id.btn_perm_block);

        if (tvTitle != null) tvTitle.setText(title);
        if (tvMsg != null) tvMsg.setText(message);
        final boolean[] decided = {false};

        if (btnAllow != null) {
            btnAllow.setOnClickListener(v -> {
                decided[0] = true;
                boolean rem = chkRemember != null && chkRemember.isChecked();
                sheet.dismiss();
                onAllow.onDecision(rem);
            });
        }
        if (btnBlock != null) {
            btnBlock.setOnClickListener(v -> {
                decided[0] = true;
                boolean rem = chkRemember != null && chkRemember.isChecked();
                sheet.dismiss();
                onBlock.onDecision(rem);
            });
        }
        sheet.setOnDismissListener(d -> {
            if (!decided[0]) onBlock.onDecision(false);
        });
        sheet.show();
    }

    @Override
    public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
        try {
            Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            Uri cameraUri = null;
            try {
                String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                File storageDir = activity.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                if (storageDir != null) {
                    File photoFile = File.createTempFile("IMG_" + timeStamp + "_", ".jpg", storageDir);
                    cameraUri = FileProvider.getUriForFile(activity, "com.naveen.browser.fileprovider", photoFile);
                    takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, cameraUri);
                    takePictureIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                }
            } catch (IOException ignored) {}

            Intent contentIntent = new Intent(Intent.ACTION_GET_CONTENT);
            contentIntent.addCategory(Intent.CATEGORY_OPENABLE);
            String[] acceptTypes = fileChooserParams != null ? fileChooserParams.getAcceptTypes() : null;
            String mime = (acceptTypes != null && acceptTypes.length > 0 && !acceptTypes[0].isEmpty())
                    ? acceptTypes[0] : "*/*";
            contentIntent.setType(mime);
            if (fileChooserParams != null && fileChooserParams.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE) {
                contentIntent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            }

            Intent chooser = new Intent(Intent.ACTION_CHOOSER);
            chooser.putExtra(Intent.EXTRA_INTENT, contentIntent);
            chooser.putExtra(Intent.EXTRA_TITLE, "Select File");
            if (cameraUri != null) {
                chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS, new Intent[]{takePictureIntent});
            }

            if (callbacks != null) {
                callbacks.onLaunchFileChooser(chooser, filePathCallback, cameraUri);
                return true;
            }
        } catch (Exception e) {
            Toast.makeText(activity, "Unable to open file chooser", Toast.LENGTH_SHORT).show();
        }
        filePathCallback.onReceiveValue(null);
        return false;
    }

    @Override
    public void onShowCustomView(View view, CustomViewCallback callback) {
        if (callbacks != null) {
            activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            callbacks.onShowFullscreenView(view, callback);
        }
    }

    @Override
    public void onHideCustomView() {
        activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        if (callbacks != null) {
            callbacks.onHideFullscreenView();
        }
    }

    @Override
    public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
        if (consoleMessage != null) {
            String level = consoleMessage.messageLevel() != null ? consoleMessage.messageLevel().name() : "LOG";
            String entry = "[" + level + "] " + consoleMessage.message()
                    + " (" + consoleMessage.sourceId() + ":" + consoleMessage.lineNumber() + ")";
            synchronized (CONSOLE_LOGS) {
                if (CONSOLE_LOGS.size() >= MAX_CONSOLE_LOGS) CONSOLE_LOGS.remove(0);
                CONSOLE_LOGS.add(entry);
            }
            if (callbacks != null) {
                callbacks.onConsoleLog(level, consoleMessage.message(),
                        consoleMessage.sourceId(), consoleMessage.lineNumber());
            }
        }
        return super.onConsoleMessage(consoleMessage);
    }

    /** Extracts one or multiple URIs from file chooser {@link Intent} result. */
    public static Uri[] extractFileChooserResults(int resultCode, Intent data, Uri cameraPhotoUri) {
        if (resultCode != Activity.RESULT_OK) return null;
        if (data == null || (data.getData() == null && data.getClipData() == null)) {
            return cameraPhotoUri != null ? new Uri[]{cameraPhotoUri} : null;
        }
        ClipData clip = data.getClipData();
        if (clip != null && clip.getItemCount() > 0) {
            Uri[] uris = new Uri[clip.getItemCount()];
            for (int i = 0; i < clip.getItemCount(); i++) {
                uris[i] = clip.getItemAt(i).getUri();
            }
            return uris;
        }
        return data.getData() != null ? new Uri[]{data.getData()} : null;
    }
}
