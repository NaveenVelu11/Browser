package com.naveen.browser.ui.navigation;

import android.app.Activity;
import android.content.Intent;

import com.naveen.browser.BookmarksActivity;
import com.naveen.browser.DownloadsActivity;
import com.naveen.browser.HistoryActivity;
import com.naveen.browser.R;
import com.naveen.browser.SettingsActivity;
import com.naveen.browser.ui.autofill.AutofillActivity;
import com.naveen.browser.ui.devtools.FlagsActivity;
import com.naveen.browser.ui.passwords.PasswordManagerActivity;
import com.naveen.browser.ui.readinglist.ReadingListActivity;

/**
 * Centralized navigation router enforcing consistent slide transitions and request codes
 * across all browser screens.
 */
public final class BrowserNavigator {

    public static final int REQ_BOOKMARKS = 103;
    public static final int REQ_HISTORY = 104;
    public static final int REQ_READING_LIST = 112;

    private BrowserNavigator() {}

    public static void openBookmarks(Activity activity) {
        launchForResult(activity, new Intent(activity, BookmarksActivity.class), REQ_BOOKMARKS);
    }

    public static void openHistory(Activity activity) {
        launchForResult(activity, new Intent(activity, HistoryActivity.class), REQ_HISTORY);
    }

    public static void openDownloads(Activity activity) {
        launch(activity, new Intent(activity, DownloadsActivity.class));
    }

    public static void openSettings(Activity activity) {
        launch(activity, new Intent(activity, SettingsActivity.class));
    }

    public static void openPasswords(Activity activity) {
        launch(activity, new Intent(activity, PasswordManagerActivity.class));
    }

    public static void openAutofill(Activity activity) {
        launch(activity, new Intent(activity, AutofillActivity.class));
    }

    public static void openReadingList(Activity activity) {
        launchForResult(activity, new Intent(activity, ReadingListActivity.class), REQ_READING_LIST);
    }

    public static void openFlags(Activity activity) {
        launch(activity, new Intent(activity, FlagsActivity.class));
    }

    private static void launch(Activity activity, Intent intent) {
        activity.startActivity(intent);
        activity.overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
    }

    private static void launchForResult(Activity activity, Intent intent, int requestCode) {
        activity.startActivityForResult(intent, requestCode);
        activity.overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
    }
}
