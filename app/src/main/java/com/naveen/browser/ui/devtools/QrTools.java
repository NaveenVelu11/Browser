package com.naveen.browser.ui.devtools;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.widget.ImageView;

import androidx.appcompat.app.AlertDialog;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

/**
 * QR Code generation utility powered by ZXing Core.
 */
public final class QrTools {

    private QrTools() {}

    public static Bitmap generateQrBitmap(String content, int sizePx) {
        if (content == null || content.isEmpty()) return null;
        try {
            QRCodeWriter writer = new QRCodeWriter();
            BitMatrix matrix = writer.encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx);
            Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565);
            for (int x = 0; x < sizePx; x++) {
                for (int y = 0; y < sizePx; y++) {
                    bmp.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    public static void showQrShareDialog(Context context, String url) {
        Bitmap bmp = generateQrBitmap(url, 560);
        if (bmp == null) return;
        ImageView iv = new ImageView(context);
        iv.setImageBitmap(bmp);
        iv.setPadding(32, 32, 32, 32);
        new AlertDialog.Builder(context)
                .setTitle("Share QR Code")
                .setView(iv)
                .setPositiveButton("Close", null)
                .show();
    }
}
